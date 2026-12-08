package com.rajdeepbiswas.quire.core.common

/** Unfinished features stay hidden behind flags — never shown disabled (brief §3.J, §10.7). */
interface FeatureFlags {
    val debugTools: Boolean
}

/** Notification channel IDs shared by modules that post notifications (docs/04-reminders.md §5). */
object NotificationChannelIds {
    const val TASK_REMINDERS = "task_reminders"
    const val EVENT_REMINDERS = "event_reminders"
    const val ALARMS = "alarms"
    const val DAILY_BRIEF = "daily_brief"
    const val SYNC_SYSTEM = "sync_system"
}
