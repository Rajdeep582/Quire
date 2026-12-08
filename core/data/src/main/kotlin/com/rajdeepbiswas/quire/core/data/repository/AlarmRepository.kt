package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.dao.AlarmDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.entity.AlarmEntity
import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.AlarmSyncAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmRepository @Inject constructor(
    private val dao: AlarmDao,
    private val rows: SyncRowsDao,
    private val adapter: AlarmSyncAdapter,
    private val writer: LocalWriter,
    private val clock: Clock,
) {
    fun observeAll(): Flow<List<Alarm>> = dao.observeAll().map { it.map { a -> a.toModel() } }
    suspend fun all(): List<Alarm> = dao.all().map { it.toModel() }
    suspend fun get(id: String): Alarm? = rows.getAlarm(id)?.takeIf { it.deletedAt == null }?.toModel()

    suspend fun save(alarm: Alarm): String {
        val now = clock.nowMillis()
        val before = rows.getAlarm(alarm.id)
        val id = before?.id ?: alarm.id.ifBlank { Ids.newId(now) }
        writer.save(
            adapter, before,
            AlarmEntity(
                id = id, timeMin = alarm.time.toStored(), daysMask = alarm.days.toMask(), label = alarm.label.trim(),
                soundUri = alarm.soundUri, vibrate = alarm.vibrate, snoozeMin = alarm.snoozeMin, enabled = alarm.enabled,
                skipNextDate = alarm.skipNextDate?.toStored(), createdAt = before?.createdAt ?: now, updatedAt = now,
                deletedAt = null,
            ),
        )
        return id
    }

    suspend fun setEnabled(id: String, enabled: Boolean) = update(id) { it.copy(enabled = enabled, skipNextDate = null) }
    suspend fun skipNext(id: String, date: LocalDate?) = update(id) { it.copy(skipNextDate = date?.toStored()) }
    suspend fun delete(id: String) = update(id) { it.copy(deletedAt = clock.nowMillis()) }
    suspend fun restore(id: String) = update(id) { it.copy(deletedAt = null) }

    private suspend fun update(id: String, change: (AlarmEntity) -> AlarmEntity) {
        val before = rows.getAlarm(id) ?: return
        writer.save(adapter, before, change(before).copy(updatedAt = clock.nowMillis()))
    }

    companion object {
        /** Next ring time strictly after [after], honouring repeat days and skip-next. One-shot when no days. */
        fun nextFire(alarm: Alarm, after: ZonedDateTime): ZonedDateTime? {
            if (!alarm.enabled) return null
            val zone = after.zone
            for (i in 0..8) {
                val date = after.toLocalDate().plusDays(i.toLong())
                if (alarm.days.isNotEmpty() && date.dayOfWeek !in alarm.days) continue
                if (alarm.skipNextDate == date) continue
                val at = LocalDateTime.of(date, alarm.time).atZone(zone)
                if (at.isAfter(after)) return at
            }
            return null
        }

        fun describeDays(days: Set<DayOfWeek>): String = when {
            days.isEmpty() -> "Once"
            days.size == 7 -> "Every day"
            days == setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY) -> "Weekdays"
            days == setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> "Weekends"
            else -> DayOfWeek.entries.filter { it in days }.joinToString(" ") { it.name.take(2).lowercase().replaceFirstChar(Char::titlecase) }
        }

        fun newAlarm(time: LocalTime = LocalTime.of(7, 0)) = Alarm("", time, emptySet(), "", null, true, 10, true, null)
    }
}
