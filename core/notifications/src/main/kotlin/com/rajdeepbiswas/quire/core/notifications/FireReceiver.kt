package com.rajdeepbiswas.quire.core.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives every scheduled fire. All display data travels in the intent so alarms work in direct
 * boot (DB locked) and with the process dead.
 */
@AndroidEntryPoint
class FireReceiver : BroadcastReceiver() {
    @Inject lateinit var poster: dagger.Lazy<NotificationPoster>
    @Inject lateinit var scheduler: dagger.Lazy<ReminderScheduler>
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val kind = Fire.Kind.entries.firstOrNull { it.stored == intent.getStringExtra(EXTRA_KIND) } ?: return
        val fire = Fire(
            key = key, kind = kind, ownerId = intent.getStringExtra(EXTRA_OWNER).orEmpty(),
            fireAt = intent.getLongExtra(EXTRA_AT, 0), mode = DeliveryMode.fromStored(intent.getStringExtra(EXTRA_MODE)) ?: DeliveryMode.Notification,
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(), body = intent.getStringExtra(EXTRA_BODY).orEmpty(),
        )
        val unlocked = context.getSystemService(UserManager::class.java).isUserUnlocked
        if (fire.mode == DeliveryMode.Alarm) {
            RingingService.start(context, fire)
        } else if (unlocked && kind != Fire.Kind.Brief) {
            poster.get().post(fire)
        }
        if (!unlocked) return
        val pending = goAsync()
        scope.launch {
            try {
                if (kind == Fire.Kind.Brief) poster.get().postBrief()
                val sched = scheduler.get()
                sched.fired(key)
                sched.reconcile("fired")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.rajdeepbiswas.quire.action.FIRE"
        const val EXTRA_KEY = "key"
        const val EXTRA_KIND = "kind"
        const val EXTRA_OWNER = "owner"
        const val EXTRA_AT = "at"
        const val EXTRA_MODE = "mode"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"

        fun intent(context: Context, fire: Fire): Intent = Intent(context, FireReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(EXTRA_KEY, fire.key)
            .putExtra(EXTRA_KIND, fire.kind.stored)
            .putExtra(EXTRA_OWNER, fire.ownerId)
            .putExtra(EXTRA_AT, fire.fireAt)
            .putExtra(EXTRA_MODE, fire.mode.stored)
            .putExtra(EXTRA_TITLE, fire.title)
            .putExtra(EXTRA_BODY, fire.body)

        fun pendingIntent(context: Context, fire: Fire, requestCode: Int): PendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent(context, fire), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
