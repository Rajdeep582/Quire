package com.rajdeepbiswas.quire.core.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.SchedulingSource
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.sync.DeviceIdProvider
import com.rajdeepbiswas.quire.core.sync.HlcSource
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.EventOverrideSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.EventSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.ReminderSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SettingsSyncedSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SubtaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TagSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskListSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskTagSyncAdapter
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.inMemoryDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class ReminderSchedulerTest {
    private class FakeGateway : AlarmGateway {
        val scheduled = mutableMapOf<Int, Fire>()
        var cancels = 0
        override fun schedule(fire: Fire, requestCode: Int) { scheduled[requestCode] = fire }
        override fun cancel(requestCode: Int) { cancels++; scheduled.remove(requestCode) }
        override fun canScheduleExact() = true
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FakeClock()
    private val db = inMemoryDatabase(context)
    private val writer = LocalWriter(db, HlcSource(object : DeviceIdProvider { override val value = "t" }, clock, db.syncMetaDao()), clock) {}
    private val tasks = TaskRepository(
        db.taskDao(), db.taskExtras(), db.syncRows(), db.reminder(), TaskSyncAdapter(db.taskDao()), SubtaskSyncAdapter(db),
        TaskListSyncAdapter(db), TagSyncAdapter(db), TaskTagSyncAdapter(db), ReminderSyncAdapter(db), writer, clock,
    )
    private val events = EventRepository(db.event(), db.syncRows(), db.reminder(), EventSyncAdapter(db), EventOverrideSyncAdapter(db), ReminderSyncAdapter(db), writer, clock)
    private val settings = SettingsRepository(db.settings(), db.syncRows(), SettingsSyncedSyncAdapter(db), writer, { "u" }, clock)
    private val source = SchedulingSource(db.taskDao(), db.taskExtras(), db.reminder(), db.event(), db.alarm(), db.settings(), db.scheduledAlarm(), events, settings)
    private val gateway = FakeGateway()
    private val scheduler = ReminderScheduler(source, gateway, DirectBootMirror(context), clock, CoroutineScope(Dispatchers.Unconfined))
    private val tomorrow = Instant.ofEpochMilli(clock.millis).atZone(clock.zoneId).toLocalDate().plusDays(1)

    @After fun tearDown() = db.close()

    @Test fun `reconcile is idempotent and follows data changes`() = runBlocking {
        val id = tasks.create(TaskDraft("Call mum", dueDate = tomorrow, dueTime = LocalTime.of(18, 0), reminderOffsetsMin = listOf(0, 15)))
        scheduler.reconcile("test")
        assertEquals(2, gateway.scheduled.size)
        assertEquals(2, db.scheduledAlarm().all().size)

        scheduler.reconcile("again")
        assertEquals(0, gateway.cancels)

        tasks.setDue(id, tomorrow, LocalTime.of(19, 0))
        scheduler.reconcile("moved")
        assertEquals(2, gateway.cancels)
        assertTrue(gateway.scheduled.values.all { Instant.ofEpochMilli(it.fireAt).atZone(clock.zoneId).hour == 18 || Instant.ofEpochMilli(it.fireAt).atZone(clock.zoneId).hour == 19 })

        tasks.setDone(id, true)
        scheduler.reconcile("done")
        assertTrue(gateway.scheduled.isEmpty())
        assertTrue(db.scheduledAlarm().all().isEmpty())
    }

    @Test fun `snooze survives reconcile until it fires`() = runBlocking {
        scheduler.snooze(Fire.Kind.TaskReminder, "x", "Title", "Body", com.rajdeepbiswas.quire.core.model.DeliveryMode.Notification, 10)
        scheduler.reconcile("test")
        assertEquals(1, gateway.scheduled.size)
        assertEquals(Fire.Kind.Snooze, gateway.scheduled.values.single().kind)
    }

    @Test fun `cancelAll clears ledger and alarms`() = runBlocking {
        tasks.create(TaskDraft("A", dueDate = tomorrow, dueTime = LocalTime.NOON, reminderOffsetsMin = listOf(0)))
        scheduler.reconcile("test")
        scheduler.cancelAll()
        assertTrue(gateway.scheduled.isEmpty())
        assertTrue(db.scheduledAlarm().all().isEmpty())
    }
}
