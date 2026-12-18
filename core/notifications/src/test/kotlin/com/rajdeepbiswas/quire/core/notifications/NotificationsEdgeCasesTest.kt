package com.rajdeepbiswas.quire.core.notifications

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.common.NotificationChannelIds
import com.rajdeepbiswas.quire.core.data.repository.AlarmRepository
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.SchedulingSource
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.sync.DeviceIdProvider
import com.rajdeepbiswas.quire.core.sync.HlcSource
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.AlarmSyncAdapter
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
import org.robolectric.Shadows
import java.time.Instant
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class NotificationsEdgeCasesTest {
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
    private val alarms = AlarmRepository(db.alarm(), db.syncRows(), AlarmSyncAdapter(db), writer, clock)
    private val settings = SettingsRepository(db.settings(), db.syncRows(), SettingsSyncedSyncAdapter(db), writer, { "u" }, clock)
    private val source = SchedulingSource(db.taskDao(), db.taskExtras(), db.reminder(), db.event(), db.alarm(), db.settings(), db.scheduledAlarm(), events, settings)
    private val gateway = FakeGateway()
    private val mirror = DirectBootMirror(context)
    private val scheduler = ReminderScheduler(source, gateway, mirror, clock, CoroutineScope(Dispatchers.Unconfined))
    private val poster = NotificationPoster(context, tasks, events, clock)

    @After
    fun tearDown() = db.close()

    @Test
    fun `task reminder does not immediately re-schedule itself after firing within 1 minute`() = runBlocking {
        val nowZdt = Instant.ofEpochMilli(clock.millis).atZone(clock.zoneId)
        val dueAt = nowZdt.plusMinutes(5)
        tasks.create(TaskDraft("Pay rent", dueDate = dueAt.toLocalDate(), dueTime = dueAt.toLocalTime().withSecond(0), reminderOffsetsMin = listOf(0)))

        scheduler.reconcile("init")
        val fire = gateway.scheduled.values.single()

        // Advance clock to 5 seconds past fireAt, then simulate FireReceiver:
        // poster posts notification, scheduler.fired(key) removes it, scheduler.reconcile("fired") runs.
        clock.millis = fire.fireAt + 5_000L
        scheduler.fired(fire.key)
        scheduler.reconcile("fired")

        // Bug: OccurrenceResolver uses from = now.minusMinutes(1), so reconcile("fired") sees the reminder
        // as desired again and re-schedules the past fireAt with AlarmManager repeatedly for 60s.
        assertTrue("Already-fired reminder must not be re-scheduled at ${fire.fireAt}", gateway.scheduled.isEmpty())
    }

    @Test
    fun `one-shot alarm does not schedule next day recurrence after firing`() = runBlocking {
        val nowZdt = Instant.ofEpochMilli(clock.millis).atZone(clock.zoneId)
        val ringTime = nowZdt.plusHours(1).toLocalTime().withSecond(0)
        alarms.save(Alarm(id = "", time = ringTime, days = emptySet(), label = "Wake up", soundUri = null, vibrate = true, snoozeMin = 10, enabled = true, skipNextDate = null))

        scheduler.reconcile("init")
        val fire = gateway.scheduled.values.single()

        clock.millis = fire.fireAt + 2_000L
        scheduler.fired(fire.key)
        scheduler.reconcile("fired")

        assertTrue("Once-only alarm should not automatically reschedule for tomorrow", gateway.scheduled.isEmpty())
    }

    @Test
    fun `cancelAll followed by reconcile loses active snooze`() = runBlocking {
        scheduler.snooze(Fire.Kind.TaskReminder, "task-1", "Call", "Now", DeliveryMode.Notification, 15)
        assertEquals(1, db.scheduledAlarm().all().size)

        // Simulates SystemEventsReceiver non-DATE_CHANGED flow: cancelAll() then reconcile().
        scheduler.cancelAll()
        scheduler.reconcile(android.content.Intent.ACTION_TIMEZONE_CHANGED)

        assertEquals(1, gateway.scheduled.size)
        assertEquals(Fire.Kind.Snooze, gateway.scheduled.values.single().kind)
    }

    @Test
    fun `notification poster does not put Brief fire onto TASK_REMINDERS channel`() = runBlocking {
        val nm = context.getSystemService(NotificationManager::class.java)
        val shadowNm = Shadows.shadowOf(nm)

        // Simulate what FireReceiver does for Fire.Kind.Brief:
        val briefFire = Fire("b:2026-12-09", Fire.Kind.Brief, "brief", clock.nowMillis(), DeliveryMode.Notification, "Your day", "")
        poster.post(briefFire)
        poster.postBrief()

        val postedChannels = shadowNm.allNotifications.map { it.channelId }
        assertTrue("Brief should only post on DAILY_BRIEF, not TASK_REMINDERS: $postedChannels", NotificationChannelIds.TASK_REMINDERS !in postedChannels)
        assertEquals(1, shadowNm.allNotifications.size)
    }

    @Test
    fun `DirectBootMirror preserves Fire Kind so rebooted Alarm-mode TaskReminder keeps task deep-link kind`() = runBlocking {
        val tomorrow = Instant.ofEpochMilli(clock.millis).atZone(clock.zoneId).toLocalDate().plusDays(1)
        val taskId = tasks.create(TaskDraft("Meds", dueDate = tomorrow, dueTime = LocalTime.of(8, 0), reminderOffsetsMin = listOf(0)))
        settings.update { it.copy(defaultDeliveryMode = DeliveryMode.Alarm) }

        scheduler.reconcile("test")
        val row = db.scheduledAlarm().all().single()
        assertEquals(Fire.Kind.TaskReminder.stored, row.kind)

        val mirrored = mirror.read().single()
        assertEquals(taskId, mirrored.ownerId)
        // Entry lacks `kind`, forcing ACTION_LOCKED_BOOT_COMPLETED to hardcode Fire.Kind.Alarm.
        val hasKindField = DirectBootMirror.Entry::class.java.declaredFields.any { it.name == "kind" }
        assertTrue("DirectBootMirror.Entry must preserve kind to avoid hardcoding Alarm on direct boot", hasKindField)
    }

    @Test
    fun `Intents open preserves task target for Notification snooze deep link`() {
        val intent = Intents.open(context, Fire.Kind.Snooze, "task:abc")
        assertEquals("task:abc", intent.getStringExtra(Intents.EXTRA_OPEN))

        val alarmFallback = Intents.open(context, Fire.Kind.Snooze, "alarm:abc")
        assertEquals("alarm:abc", alarmFallback.getStringExtra(Intents.EXTRA_OPEN))
    }
}
