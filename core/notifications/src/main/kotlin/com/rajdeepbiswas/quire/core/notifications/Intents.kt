package com.rajdeepbiswas.quire.core.notifications

import android.content.Context
import android.content.Intent
import com.rajdeepbiswas.quire.core.domain.Fire

/** Deep links into the app shell (handled by MainActivity → AppShell). */
object Intents {
    const val EXTRA_OPEN = "quire.open"

    fun open(context: Context, kind: Fire.Kind, ownerId: String): Intent {
        val target = when (kind) {
            Fire.Kind.TaskReminder -> "task:$ownerId"
            Fire.Kind.EventReminder -> "event:$ownerId"
            Fire.Kind.Alarm -> "alarms"
            Fire.Kind.Snooze -> ownerId
            Fire.Kind.Brief -> "home"
        }
        return open(context, target)
    }

    fun open(context: Context, target: String): Intent =
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN, target)
}
