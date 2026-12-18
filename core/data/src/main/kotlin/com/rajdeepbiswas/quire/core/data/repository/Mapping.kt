package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.database.entity.AlarmEntity
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.database.entity.EventOverrideEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteEntity
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.database.entity.SubtaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TagEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskListEntity
import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.Event
import com.rajdeepbiswas.quire.core.model.EventOverride
import com.rajdeepbiswas.quire.core.model.Note
import com.rajdeepbiswas.quire.core.model.NoteDocument
import com.rajdeepbiswas.quire.core.model.Reminder
import com.rajdeepbiswas.quire.core.model.Subtask
import com.rajdeepbiswas.quire.core.model.Tag
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.model.TaskList
import com.rajdeepbiswas.quire.core.model.TaskPriority
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal val ModelJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal fun Int.toDate(): LocalDate = LocalDate.ofEpochDay(toLong())
internal fun LocalDate.toStored(): Int = toEpochDay().toInt()
internal fun Int.toTime(): LocalTime = LocalTime.ofSecondOfDay(this * 60L)
internal fun LocalTime.toStored(): Int = hour * 60 + minute
internal fun zoneOf(id: String?): ZoneId = id?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

internal fun TaskEntity.toModel(
    subtaskTotal: Int = 0,
    subtaskDone: Int = 0,
    hasReminder: Boolean = false,
    listName: String? = null,
) = Task(
    id = id,
    title = title,
    notes = notes,
    priority = TaskPriority.fromStored(priority),
    dueDate = dueDate?.toDate(),
    dueTime = dueTime?.toTime(),
    completedAt = completedAt?.let(Instant::ofEpochMilli),
    recurrence = recurrence,
    listId = listId,
    deliveryMode = DeliveryMode.fromStored(deliveryMode),
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    subtaskTotal = subtaskTotal,
    subtaskDone = subtaskDone,
    hasReminder = hasReminder,
    listName = listName,
)

internal fun SubtaskEntity.toModel() = Subtask(id, taskId, title, done, sortOrder)
internal fun TaskListEntity.toModel() = TaskList(id, name, color)
internal fun TagEntity.toModel() = Tag(id, name, color)
internal fun ReminderEntity.toModel() = Reminder(
    id = id,
    ownerType = if (ownerType == "event") Reminder.OwnerType.Event else Reminder.OwnerType.Task,
    ownerId = ownerId,
    offsetMin = offsetMin,
    absoluteUtcMillis = absoluteUtc,
    mode = DeliveryMode.fromStored(mode),
)

internal fun EventEntity.toModel(): Event {
    val z = zoneOf(zone)
    return Event(
        id = id,
        title = title,
        description = description,
        location = location,
        allDay = allDay,
        start = startUtc?.let { Instant.ofEpochMilli(it).atZone(z) },
        end = endUtc?.let { Instant.ofEpochMilli(it).atZone(z) },
        startDate = startDate?.toDate(),
        endDate = endDate?.toDate(),
        zone = z,
        recurrence = recurrence,
        color = color,
        deliveryMode = DeliveryMode.fromStored(deliveryMode),
    )
}

internal fun EventOverrideEntity.toModel(zone: ZoneId) = EventOverride(
    id = id,
    eventId = eventId,
    originalStart = originalStart,
    cancelled = cancelled,
    title = title,
    description = description,
    location = location,
    start = startUtc?.let { Instant.ofEpochMilli(it).atZone(zone) },
    end = endUtc?.let { Instant.ofEpochMilli(it).atZone(zone) },
    startDate = startDate?.toDate(),
    endDate = endDate?.toDate(),
    allDay = allDay,
)

internal fun AlarmEntity.toModel() = Alarm(
    id = id,
    time = timeMin.toTime(),
    days = DayOfWeek.entries.filter { daysMask and (1 shl (it.value - 1)) != 0 }.toSet(),
    label = label,
    soundUri = soundUri,
    vibrate = vibrate,
    snoozeMin = snoozeMin,
    enabled = enabled,
    skipNextDate = skipNextDate?.toDate(),
)

internal fun Set<DayOfWeek>.toMask(): Int = fold(0) { acc, d -> acc or (1 shl (d.value - 1)) }

internal fun NoteEntity.toModel() = Note(
    id = id,
    title = title,
    blocks = parseNoteBody(body).blocks,
    pinned = pinned,
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

internal fun parseNoteBody(body: String): NoteDocument =
    if (body.isBlank()) NoteDocument() else runCatching { ModelJson.decodeFromString(NoteDocument.serializer(), body) }
        .getOrElse { NoteDocument(blocks = body.lines().mapIndexed { i, l -> com.rajdeepbiswas.quire.core.model.NoteBlock("p$i", com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Paragraph, l) }) }

/** Lexicographic sort key placed after [last] (fractional-index lite: fixed-width counter). */
internal fun nextSortKey(last: String?): String {
    val n = last?.toLongOrNull(36) ?: 0L
    return (n + 1024).toString(36).padStart(8, '0')
}
