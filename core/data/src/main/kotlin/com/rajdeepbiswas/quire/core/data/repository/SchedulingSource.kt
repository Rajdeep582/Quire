package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.database.dao.AlarmDao
import com.rajdeepbiswas.quire.core.database.dao.EventDao
import com.rajdeepbiswas.quire.core.database.dao.ReminderDao
import com.rajdeepbiswas.quire.core.database.dao.ScheduledAlarmDao
import com.rajdeepbiswas.quire.core.database.dao.SettingsDao
import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import com.rajdeepbiswas.quire.core.database.dao.TaskExtrasDao
import com.rajdeepbiswas.quire.core.database.entity.ScheduledAlarmEntity
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.domain.OccurrenceResolver
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.Reminder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.ZonedDateTime
import javax.inject.Inject

/** Read side for the reminder scheduler + the device-local `scheduled_alarm` ledger. */
class SchedulingSource private constructor(
    private val taskDao: TaskDao,
    private val extras: TaskExtrasDao,
    private val reminderDao: ReminderDao,
    private val eventDao: EventDao,
    private val alarmDao: AlarmDao,
    private val settingsDao: SettingsDao,
    private val ledger: ScheduledAlarmDao,
    private val events: EventRepository,
    private val settings: SettingsRepository,
    private val alarms: AlarmRepository?,
    @Suppress("UNUSED_PARAMETER") marker: Unit,
) {
    @Inject
    constructor(
        taskDao: TaskDao,
        extras: TaskExtrasDao,
        reminderDao: ReminderDao,
        eventDao: EventDao,
        alarmDao: AlarmDao,
        settingsDao: SettingsDao,
        ledger: ScheduledAlarmDao,
        events: EventRepository,
        settings: SettingsRepository,
        alarms: AlarmRepository,
    ) : this(taskDao, extras, reminderDao, eventDao, alarmDao, settingsDao, ledger, events, settings, alarms, Unit)

    constructor(
        taskDao: TaskDao,
        extras: TaskExtrasDao,
        reminderDao: ReminderDao,
        eventDao: EventDao,
        alarmDao: AlarmDao,
        settingsDao: SettingsDao,
        ledger: ScheduledAlarmDao,
        events: EventRepository,
        settings: SettingsRepository,
    ) : this(taskDao, extras, reminderDao, eventDao, alarmDao, settingsDao, ledger, events, settings, null, Unit)
    /** Emits whenever anything that affects scheduling changes. */
    fun changes(): Flow<Unit> = combine(
        taskDao.observeAll(), reminderDao.observeOwnersWithReminders(), eventDao.observeAll(),
        eventDao.observeOverrides(), combine(alarmDao.observeAll(), settingsDao.observe()) { _, _ -> },
    ) { _, _, _, _, _ -> }

    suspend fun desired(now: ZonedDateTime, windowEnd: ZonedDateTime): List<Fire> {
        val reminders = reminderDao.all().map { it.toModel() }
        val (eventRems, taskRems) = reminders.partition { it.ownerType == Reminder.OwnerType.Event }
        val occ = events.occurrences(now.toLocalDate().minusDays(1), windowEnd.toLocalDate().plusDays(1), now.zone)
        val modes = eventDao.all().associate { it.id to DeliveryMode.fromStored(it.deliveryMode) }
        val s = settings.current()
        val fires = OccurrenceResolver.resolve(
            tasks = extras.allTasks().map { it.toModel() },
            taskReminders = taskRems.groupBy { it.ownerId },
            events = occ,
            eventReminders = eventRems.groupBy { it.ownerId },
            eventModes = modes,
            alarms = alarmDao.all().map { it.toModel() },
            defaultMode = s.defaultDeliveryMode,
            now = now,
            windowEnd = windowEnd,
        ).toMutableList()
        s.briefTime?.let { t ->
            var at = now.toLocalDate().atTime(t).atZone(now.zone)
            if (!at.isAfter(now)) at = at.plusDays(1)
            fires += Fire("b:${at.toLocalDate()}", Fire.Kind.Brief, "brief", at.toInstant().toEpochMilli(), DeliveryMode.Notification, "Your day", "")
        }
        return fires
    }

    suspend fun disableIfOneShot(alarmId: String, nowMillis: Long) {
        val repo = alarms
        if (repo != null) {
            val existing = repo.get(alarmId)
            if (existing != null && existing.days.isEmpty() && existing.enabled) repo.setEnabled(alarmId, false)
        } else {
            alarmDao.disableIfOneShot(alarmId, nowMillis)
        }
    }

    suspend fun ledger(): List<ScheduledAlarmEntity> = ledger.all()
    suspend fun record(f: Fire, requestCode: Int) = ledger.upsert(
        ScheduledAlarmEntity(f.key, requestCode, f.kind.stored, f.ownerId, f.fireAt, f.mode.stored, f.title, f.body),
    )
    suspend fun forget(key: String) = ledger.delete(key)
    suspend fun forgetAll() = ledger.deleteAll()
}
