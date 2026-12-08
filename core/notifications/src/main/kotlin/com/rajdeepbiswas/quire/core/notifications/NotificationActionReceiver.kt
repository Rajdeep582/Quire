package com.rajdeepbiswas.quire.core.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Done / Snooze / Dismiss from notifications; works with the process dead (goAsync + Room + outbox). */
@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var tasks: TaskRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION, 0)
        context.getSystemService(NotificationManager::class.java).cancel(notificationId)
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_DONE -> tasks.setDone(intent.getStringExtra(EXTRA_OWNER) ?: return@launch, true)
                    ACTION_SNOOZE -> {
                        val kind = Fire.Kind.entries.firstOrNull { it.stored == intent.getStringExtra(EXTRA_KIND) } ?: Fire.Kind.TaskReminder
                        scheduler.snooze(
                            kind, intent.getStringExtra(EXTRA_OWNER).orEmpty(), intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                            intent.getStringExtra(EXTRA_BODY).orEmpty(),
                            DeliveryMode.fromStored(intent.getStringExtra(EXTRA_MODE)) ?: DeliveryMode.Notification,
                            intent.getIntExtra(EXTRA_MINUTES, 10),
                        )
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.rajdeepbiswas.quire.action.DONE"
        const val ACTION_SNOOZE = "com.rajdeepbiswas.quire.action.SNOOZE"
        private const val EXTRA_OWNER = "owner"
        private const val EXTRA_KIND = "kind"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_BODY = "body"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_MINUTES = "minutes"
        private const val EXTRA_NOTIFICATION = "nid"

        fun done(context: Context, taskId: String, notificationId: Int) = Intent(context, NotificationActionReceiver::class.java)
            .setAction(ACTION_DONE).putExtra(EXTRA_OWNER, taskId).putExtra(EXTRA_NOTIFICATION, notificationId)

        fun snooze(
            context: Context, kind: Fire.Kind, owner: String, title: String, body: String, minutes: Int, notificationId: Int,
            mode: DeliveryMode = DeliveryMode.Notification,
        ) = Intent(context, NotificationActionReceiver::class.java)
            .setAction(ACTION_SNOOZE).putExtra(EXTRA_KIND, kind.stored).putExtra(EXTRA_OWNER, owner).putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_BODY, body).putExtra(EXTRA_MINUTES, minutes).putExtra(EXTRA_MODE, mode.stored)
            .putExtra(EXTRA_NOTIFICATION, notificationId)
    }
}
