package com.rajdeepbiswas.quire.core.notifications

import android.os.Build
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Thin AlarmManager wrapper (docs/04-reminders.md §2). Fake in tests. */
interface AlarmGateway {
    fun schedule(fire: Fire, requestCode: Int)
    fun cancel(requestCode: Int)
    fun canScheduleExact(): Boolean
}

@Singleton
class AndroidAlarmGateway @Inject constructor(@ApplicationContext private val context: Context) : AlarmGateway {
    private val am = context.getSystemService(AlarmManager::class.java)

    // Exact alarms need no permission before Android 12 (minSdk is 30).
    override fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

    override fun schedule(fire: Fire, requestCode: Int) {
        val op = FireReceiver.pendingIntent(context, fire, requestCode)
        when {
            fire.mode == DeliveryMode.Alarm && fire.kind != Fire.Kind.Brief && canScheduleExact() -> {
                val show = PendingIntent.getActivity(
                    context, requestCode, Intents.open(context, fire.kind, fire.ownerId),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(fire.fireAt, show), op)
            }
            fire.kind == Fire.Kind.Brief -> am.setWindow(AlarmManager.RTC_WAKEUP, fire.fireAt, 15 * 60_000L, op)
            canScheduleExact() -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fire.fireAt, op)
            else -> am.setWindow(AlarmManager.RTC_WAKEUP, fire.fireAt, 10 * 60_000L, op)
        }
    }

    override fun cancel(requestCode: Int) {
        val pi = PendingIntent.getBroadcast(
            context, requestCode, Intent(context, FireReceiver::class.java).setAction(FireReceiver.ACTION_FIRE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }
}
