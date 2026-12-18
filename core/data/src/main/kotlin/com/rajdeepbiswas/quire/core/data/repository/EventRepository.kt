package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.dao.EventDao
import com.rajdeepbiswas.quire.core.database.dao.ReminderDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.database.entity.EventOverrideEntity
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.domain.EventExpander
import com.rajdeepbiswas.quire.core.domain.RRule
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.EditScope
import com.rajdeepbiswas.quire.core.model.Event
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.Reminder
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.EventOverrideSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.EventSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.ReminderSyncAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Form state of an event. All-day uses dates (end exclusive); timed uses zoned start/end. */
data class EventDraft(
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val allDay: Boolean = false,
    val start: ZonedDateTime? = null,
    val end: ZonedDateTime? = null,
    val startDate: LocalDate? = null,
    val endDateExclusive: LocalDate? = null,
    val recurrence: String? = null,
    val color: String? = null,
    val deliveryMode: DeliveryMode? = null,
    val reminderOffsetsMin: List<Int> = emptyList(),
)

@Singleton
class EventRepository @Inject constructor(
    private val dao: EventDao,
    private val rows: SyncRowsDao,
    private val reminderDao: ReminderDao,
    private val adapter: EventSyncAdapter,
    private val overrideAdapter: EventOverrideSyncAdapter,
    private val reminderAdapter: ReminderSyncAdapter,
    private val writer: LocalWriter,
    private val clock: Clock,
) {
    fun observeOccurrences(from: LocalDate, to: LocalDate, zone: ZoneId = clock.zone()): Flow<List<EventOccurrence>> =
        combine(dao.observeAll(), dao.observeOverrides()) { events, overrides ->
            val models = events.map { it.toModel() }
            val zones = models.associate { it.id to it.zone }
            EventExpander.expand(models, overrides.map { it.toModel(zones[it.eventId] ?: zone) }, from, to, zone)
        }

    /** Current snapshot (used by reminders and the daily brief). */
    suspend fun occurrences(from: LocalDate, to: LocalDate, zone: ZoneId = clock.zone()): List<EventOccurrence> {
        val models = dao.all().map { it.toModel() }
        val zones = models.associate { it.id to it.zone }
        return EventExpander.expand(models, dao.allOverrides().map { it.toModel(zones[it.eventId] ?: zone) }, from, to, zone)
    }

    fun observeEvent(id: String): Flow<Event?> = dao.observe(id).map { it?.takeIf { e -> e.deletedAt == null }?.toModel() }
    fun observeOverrides(eventId: String): Flow<List<com.rajdeepbiswas.quire.core.model.EventOverride>> =
        dao.observeOverridesFor(eventId).map { list ->
            val zone = get(eventId)?.zone ?: clock.zone()
            list.map { it.toModel(zone) }
        }
    suspend fun getOverride(eventId: String, originalStart: Long): com.rajdeepbiswas.quire.core.model.EventOverride? {
        val zone = get(eventId)?.zone ?: clock.zone()
        return dao.findOverride(eventId, originalStart)?.takeIf { it.deletedAt == null }?.toModel(zone)
    }
    fun observeReminders(id: String): Flow<List<Reminder>> = reminderDao.observeFor(id).map { it.map { r -> r.toModel() } }
    suspend fun get(id: String): Event? = rows.getEvent(id)?.takeIf { it.deletedAt == null }?.toModel()

    suspend fun create(draft: EventDraft): String {
        val now = clock.nowMillis()
        val id = Ids.newId(now)
        writer.save(adapter, null, draft.toEntity(id, now))
        setReminders(id, draft.reminderOffsetsMin)
        return id
    }

    /**
     * Edits one occurrence ([occurrenceKey]), this-and-following, or the whole series. For
     * non-recurring events scope is ignored.
     */
    suspend fun update(id: String, draft: EventDraft, scope: EditScope, occurrenceKey: Long?) {
        val before = rows.getEvent(id) ?: return
        val now = clock.nowMillis()
        val master = before.toModel()
        if (master.recurrence == null || occurrenceKey == null || scope == EditScope.All) {
            val shifted = if (master.recurrence != null && occurrenceKey != null) shiftSeries(master, draft, occurrenceKey) else draft
            writer.save(adapter, before, shifted.toEntity(id, before.createdAt).copy(createdAt = before.createdAt, updatedAt = now))
            setReminders(id, draft.reminderOffsetsMin)
            return
        }
        when (scope) {
            EditScope.This -> {
                val existing = dao.findOverride(id, occurrenceKey)
                val ov = EventOverrideEntity(
                    id = existing?.id ?: Ids.deterministicId("event_override:$id:$occurrenceKey"), eventId = id, originalStart = occurrenceKey, cancelled = false,
                    title = draft.title.trim(), description = draft.description?.ifBlank { null }, location = draft.location?.ifBlank { null }, allDay = draft.allDay,
                    startUtc = draft.start?.toInstant()?.toEpochMilli(), endUtc = draft.end?.toInstant()?.toEpochMilli(),
                    startDate = draft.startDate?.toStored(), endDate = draft.endDateExclusive?.toStored(),
                    deletedAt = null,
                    createdAt = existing?.createdAt ?: now, updatedAt = now,
                )
                writer.save(overrideAdapter, existing, ov)
            }
            EditScope.ThisAndFollowing -> {
                endSeriesBefore(before, master, occurrenceKey)
                val splitId = Ids.deterministicId("event_split:$id:$occurrenceKey")
                val splitBefore = rows.getEvent(splitId)
                val splitDraft = draft.copy(recurrence = draft.recurrence?.let(RRule::parse)?.copy(count = null)?.toString())
                writer.save(adapter, splitBefore, splitDraft.toEntity(splitId, splitBefore?.createdAt ?: now).copy(updatedAt = now))
                setReminders(splitId, splitDraft.reminderOffsetsMin)
            }
            EditScope.All -> Unit
        }
    }

    suspend fun delete(id: String, scope: EditScope = EditScope.All, occurrenceKey: Long? = null) {
        val before = rows.getEvent(id) ?: return
        val now = clock.nowMillis()
        val master = before.toModel()
        if (master.recurrence == null || occurrenceKey == null || scope == EditScope.All) {
            writer.save(adapter, before, before.copy(deletedAt = now, updatedAt = now))
            return
        }
        when (scope) {
            EditScope.This -> {
                val existing = dao.findOverride(id, occurrenceKey)
                writer.save(
                    overrideAdapter, existing,
                    (existing ?: EventOverrideEntity(Ids.deterministicId("event_override:$id:$occurrenceKey"), id, occurrenceKey, createdAt = now))
                        .copy(cancelled = true, deletedAt = null, updatedAt = now),
                )
            }
            EditScope.ThisAndFollowing -> endSeriesBefore(before, master, occurrenceKey)
            EditScope.All -> Unit
        }
    }

    suspend fun restore(id: String) {
        val before = rows.getEvent(id) ?: return
        writer.save(adapter, before, before.copy(deletedAt = null, updatedAt = clock.nowMillis()))
    }

    private suspend fun endSeriesBefore(before: EventEntity, master: Event, occurrenceKey: Long) {
        val rule = RRule.parse(master.recurrence ?: return) ?: return
        val occDate = if (master.allDay) LocalDate.ofEpochDay(occurrenceKey) else
            java.time.Instant.ofEpochMilli(occurrenceKey).atZone(master.zone).toLocalDate()
        val seriesStart = master.startDate ?: master.start?.toLocalDate()
        val now = clock.nowMillis()
        if (seriesStart != null && occDate <= seriesStart) {
            writer.save(adapter, before, before.copy(deletedAt = now, updatedAt = now))
        } else {
            writer.save(adapter, before, before.copy(recurrence = rule.copy(count = null, until = occDate.minusDays(1)).toString(), updatedAt = now))
        }
    }

    /** "All occurrences" edit made from a later occurrence: apply the time delta to the series start. */
    private fun shiftSeries(master: Event, draft: EventDraft, occurrenceKey: Long): EventDraft {
        val origDate = if (master.allDay) {
            LocalDate.ofEpochDay(occurrenceKey)
        } else {
            java.time.Instant.ofEpochMilli(occurrenceKey).atZone(master.zone).toLocalDate()
        }
        return if (draft.allDay) {
            val targetDate = draft.startDate ?: draft.start?.toLocalDate() ?: origDate
            val deltaDays = targetDate.toEpochDay() - origDate.toEpochDay()
            val baseStart = master.startDate ?: master.start?.withZoneSameInstant(master.zone)?.toLocalDate() ?: targetDate
            val newStart = baseStart.plusDays(deltaDays)
            val span = draft.startDate?.let { s ->
                draft.endDateExclusive?.let { Duration.ofDays((it.toEpochDay() - s.toEpochDay()).coerceAtLeast(1)) }
            } ?: Duration.ofDays(1)
            draft.copy(startDate = newStart, endDateExclusive = newStart.plusDays(span.toDays()))
        } else {
            val origStart = if (master.allDay) {
                origDate.atTime(draft.start?.toLocalTime() ?: java.time.LocalTime.of(9, 0)).atZone(master.zone)
            } else {
                java.time.Instant.ofEpochMilli(occurrenceKey).atZone(master.zone)
            }
            val targetStart = draft.start ?: origStart
            val delta = Duration.between(origStart, targetStart)
            val len = if (draft.start != null && draft.end != null) Duration.between(draft.start, draft.end) else Duration.ofHours(1)
            val masterStart = master.start ?: master.startDate?.atTime(targetStart.toLocalTime())?.atZone(targetStart.zone) ?: targetStart
            val newStart = masterStart.plus(delta)
            draft.copy(start = newStart, end = newStart.plus(len))
        }
    }

    private suspend fun setReminders(eventId: String, offsets: List<Int>) {
        val now = clock.nowMillis()
        val current = reminderDao.forOwner(eventId)
        current.filter { it.offsetMin !in offsets }.forEach { writer.save(reminderAdapter, it, it.copy(deletedAt = now, updatedAt = now)) }
        val have = current.mapNotNull { it.offsetMin }.toSet()
        offsets.distinct().filter { it !in have }.forEach {
            writer.save(reminderAdapter, null, ReminderEntity(Ids.newId(now), "event", eventId, it, null, null, now, now))
        }
    }

    private fun EventDraft.toEntity(id: String, now: Long) = EventEntity(
        id = id,
        title = title.trim(),
        description = description?.ifBlank { null },
        location = location?.ifBlank { null },
        allDay = allDay,
        startUtc = if (allDay) null else start?.toInstant()?.toEpochMilli(),
        endUtc = if (allDay) null else (end ?: start?.plusHours(1))?.toInstant()?.toEpochMilli(),
        startDate = if (allDay) startDate?.toStored() else null,
        endDate = if (allDay) (endDateExclusive ?: startDate?.plusDays(1))?.toStored() else null,
        zone = (start?.zone ?: clock.zone()).id,
        recurrence = recurrence,
        color = color,
        deliveryMode = deliveryMode?.stored,
        createdAt = now,
        updatedAt = now,
    )
}
