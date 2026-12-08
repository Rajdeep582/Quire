package com.rajdeepbiswas.quire.core.notifications

import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.QLog
import com.rajdeepbiswas.quire.core.data.repository.SchedulingSource
import com.rajdeepbiswas.quire.core.data.repository.SessionCleanup
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.domain.OccurrenceResolver
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point for everything that rings or notifies (docs/04-reminders.md §3). Computes the
 * desired set for a rolling 7-day window and diffs it against the `scheduled_alarm` ledger.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    private val source: SchedulingSource,
    private val gateway: AlarmGateway,
    private val mirror: DirectBootMirror,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val mutex = Mutex()

    /** Reconciles whenever scheduling inputs change (call once from Application). */
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            source.changes().debounce(750).collect { reconcile("data") }
        }
    }

    suspend fun reconcile(reason: String) = mutex.withLock {
        runCatching {
            val now = Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone())
            val desired = source.desired(now, now.plusDays(WINDOW_DAYS)).associateBy { it.key }
            val current = source.ledger()
            val keep = current.filter { it.kind == Fire.Kind.Snooze.stored && it.fireAt > clock.nowMillis() }.map { it.key }.toSet()
            for (c in current) {
                val d = desired[c.key]
                if (c.key in keep) continue
                if (d == null || d.fireAt != c.fireAt || d.mode.stored != c.mode || d.title != c.title || d.body != c.body) {
                    gateway.cancel(c.requestCode)
                    source.forget(c.key)
                }
            }
            val present = source.ledger().map { it.key }.toSet()
            for (d in desired.values) {
                if (d.key in present) continue
                val code = OccurrenceResolver.requestCode(d.key)
                gateway.schedule(d, code)
                source.record(d, code)
            }
            mirror.write(source.ledger().filter { it.mode == DeliveryMode.Alarm.stored })
            QLog.d(TAG, "reconcile($reason): ${desired.size} desired")
        }.onFailure { QLog.e(TAG, "reconcile failed", it) }
    }

    /** Device-local one-off snooze (never synced). */
    suspend fun snooze(kind: Fire.Kind, ownerId: String, title: String, body: String, mode: DeliveryMode, minutes: Int) = mutex.withLock {
        val at = clock.nowMillis() + minutes * 60_000L
        val fire = Fire("s:${kind.stored}:$ownerId:$at", Fire.Kind.Snooze, "${target(kind)}$ownerId", at, mode, title, body)
        val code = OccurrenceResolver.requestCode(fire.key)
        gateway.schedule(fire, code)
        source.record(fire, code)
    }

    suspend fun fired(key: String) = mutex.withLock { source.forget(key) }

    suspend fun cancelAll() = mutex.withLock {
        source.ledger().forEach { gateway.cancel(it.requestCode) }
        source.forgetAll()
        mirror.write(emptyList())
    }

    private fun target(kind: Fire.Kind) = when (kind) {
        Fire.Kind.TaskReminder -> "task:"
        Fire.Kind.EventReminder -> "event:"
        Fire.Kind.Alarm -> "alarm:"
        else -> ""
    }

    companion object {
        const val WINDOW_DAYS = 7L
        private const val TAG = "Reminders"
    }
}

class SchedulerCleanup @Inject constructor(private val scheduler: ReminderScheduler) : SessionCleanup {
    override suspend fun onSignOut() = scheduler.cancelAll()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationsModule {
    @Binds abstract fun gateway(impl: AndroidAlarmGateway): AlarmGateway
    @Binds @IntoSet abstract fun cleanup(impl: SchedulerCleanup): SessionCleanup
}
