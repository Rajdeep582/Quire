package com.rajdeepbiswas.quire.core.notifications

import android.annotation.SuppressLint
import android.os.Vibrator
import android.os.Build
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.VibratorManager
import android.os.UserManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.NotificationChannelIds
import com.rajdeepbiswas.quire.core.common.QLog
import com.rajdeepbiswas.quire.core.data.repository.AlarmRepository
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.domain.OccurrenceResolver
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that rings an alarm on the alarm stream with vibration, shows the full-screen
 * [AlarmRingActivity], and stops after 10 minutes with a missed-alarm notification
 * (docs/04-reminders.md §1, §7).
 */
@AndroidEntryPoint
class RingingService : Service() {
    @Inject lateinit var poster: dagger.Lazy<NotificationPoster>
    @Inject lateinit var scheduler: dagger.Lazy<ReminderScheduler>
    @Inject lateinit var alarms: dagger.Lazy<AlarmRepository>
    @Inject lateinit var gateway: AlarmGateway
    @Inject lateinit var clock: Clock
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var current: Fire? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> { finish(missed = false); return START_NOT_STICKY }
            ACTION_SNOOZE -> { snooze(); return START_NOT_STICKY }
        }
        val fire = intent?.toFire() ?: run { stopSelf(); return START_NOT_STICKY }
        current?.let { if (it.key != fire.key) stopRinging() }
        current = fire
        ringing.value = fire
        startForegroundCompat(fire)
        startRinging(fire)
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ finish(missed = true) }, AUTO_STOP_MS)
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(fire: Fire) {
        val full = PendingIntent.getActivity(
            this, 0, Intent(this, AlarmRingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(this, NotificationChannelIds.ALARMS)
            .setSmallIcon(R.drawable.ic_stat_quire)
            .setContentTitle(fire.title)
            .setContentText(fire.body)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(0, getString(R.string.action_snooze), service(ACTION_SNOOZE, 1))
            .addAction(0, getString(R.string.action_dismiss), service(ACTION_DISMISS, 2))
            .build()
        // systemExempted (API 34) first; older releases refuse it and fall back to mediaPlayback.
        @SuppressLint("InlinedApi")
        val types = listOf(ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        for (type in types) {
            val ok = runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type) }
                .onFailure { QLog.w(TAG, "startForeground type=$type refused", it) }.isSuccess
            if (ok) return
        }
        // Could not go foreground: fall back to a heads-up notification so the alarm is still visible.
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, n)
    }

    private fun startRinging(fire: Fire) {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "quire:ringing").apply { acquire(AUTO_STOP_MS + 5_000) }
        val unlocked = getSystemService(UserManager::class.java).isUserUnlocked
        scope.launch {
            val alarm = if (unlocked) fire.ownerId.substringAfter("alarm:").let { id -> runCatching { alarms.get().get(id) }.getOrNull() } else null
            val uri = alarm?.soundUri?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            handler.post {
                runCatching {
                    player = MediaPlayer().apply {
                        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        setDataSource(this@RingingService, uri)
                        isLooping = true
                        prepare()
                        start()
                    }
                }.onFailure { QLog.e(TAG, "ringtone failed", it) }
                if (alarm?.vibrate != false) {
                    vibrator().vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))
                }
            }
        }
    }

    /** VibratorManager is API 31+; minSdk is 30. */
    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)

    private fun stopRinging() {
        runCatching { player?.stop() }
        player?.release()
        player = null
        runCatching { vibrator().cancel() }
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun snooze() {
        val fire = current ?: return finish(missed = false)
        stopRinging()
        val unlocked = getSystemService(UserManager::class.java).isUserUnlocked
        val kind = when {
            fire.kind != Fire.Kind.Snooze -> fire.kind
            fire.ownerId.startsWith("task:") -> Fire.Kind.TaskReminder
            fire.ownerId.startsWith("event:") -> Fire.Kind.EventReminder
            else -> Fire.Kind.Alarm
        }
        val owner = fire.ownerId.substringAfter(':')
        if (!unlocked) {
            val at = clock.nowMillis() + 10 * 60_000L
            val targetOwner = when (kind) {
                Fire.Kind.TaskReminder -> "task:$owner"
                Fire.Kind.EventReminder -> "event:$owner"
                Fire.Kind.Alarm -> "alarm:$owner"
                else -> owner
            }
            val snoozeFire = Fire("s:${kind.stored}:$owner:$at", Fire.Kind.Snooze, targetOwner, at, DeliveryMode.Alarm, fire.title, fire.body)
            gateway.schedule(snoozeFire, OccurrenceResolver.requestCode(snoozeFire.key))
            finish(missed = false)
            return
        }
        scope.launch {
            try {
                val minutes = runCatching { alarms.get().get(owner)?.snoozeMin }.getOrNull() ?: 10
                scheduler.get().snooze(kind, owner, fire.title, fire.body, DeliveryMode.Alarm, minutes)
            } finally {
                handler.post { finish(missed = false) }
            }
        }
    }

    private fun finish(missed: Boolean) {
        handler.removeCallbacksAndMessages(null)
        val fire = current
        stopRinging()
        if (missed && fire != null && getSystemService(UserManager::class.java).isUserUnlocked) {
            poster.get().missedAlarm(fire)
        }
        current = null
        ringing.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        stopRinging()
        ringing.value = null
        super.onDestroy()
    }

    private fun service(action: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, RingingService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun Intent.toFire(): Fire? {
        val key = getStringExtra(FireReceiver.EXTRA_KEY) ?: return null
        return Fire(
            key, Fire.Kind.entries.firstOrNull { it.stored == getStringExtra(FireReceiver.EXTRA_KIND) } ?: Fire.Kind.Alarm,
            getStringExtra(FireReceiver.EXTRA_OWNER).orEmpty(), getLongExtra(FireReceiver.EXTRA_AT, 0), DeliveryMode.Alarm,
            getStringExtra(FireReceiver.EXTRA_TITLE).orEmpty(), getStringExtra(FireReceiver.EXTRA_BODY).orEmpty(),
        )
    }

    companion object {
        const val ACTION_DISMISS = "com.rajdeepbiswas.quire.action.ALARM_DISMISS"
        const val ACTION_SNOOZE = "com.rajdeepbiswas.quire.action.ALARM_SNOOZE"
        private const val NOTIFICATION_ID = 7100
        private const val AUTO_STOP_MS = 10 * 60_000L
        private const val TAG = "Ringing"

        private val ringing = MutableStateFlow<Fire?>(null)
        /** What is ringing now (observed by [AlarmRingActivity]). */
        val current: StateFlow<Fire?> = ringing

        fun start(context: Context, fire: Fire) {
            val i = FireReceiver.intent(context, fire).setClass(context, RingingService::class.java).setAction(null)
            context.startForegroundService(i)
        }

        fun command(context: Context, action: String) {
            context.startService(Intent(context, RingingService::class.java).setAction(action))
        }
    }
}
