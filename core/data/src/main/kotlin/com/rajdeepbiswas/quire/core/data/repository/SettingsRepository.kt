package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.database.dao.SettingsDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.entity.SettingsSyncedEntity
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.SyncedSettings
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.SettingsSyncedSyncAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Settings that follow the account across devices (one row per user, deterministic id). */
@Singleton
class SettingsRepository @Inject constructor(
    private val dao: SettingsDao,
    private val rows: SyncRowsDao,
    private val adapter: SettingsSyncedSyncAdapter,
    private val writer: LocalWriter,
    private val user: CurrentUser,
    private val clock: Clock,
) {
    val settings: Flow<SyncedSettings> = dao.observe().map { it.toModel() }
    val hasSettings: Flow<Boolean> = dao.observe().map { it != null }

    suspend fun current(): SyncedSettings = dao.get().toModel()

    suspend fun update(change: (SyncedSettings) -> SyncedSettings) {
        val userId = user.id() ?: return
        val id = UUID.nameUUIDFromBytes("quire-settings:$userId".toByteArray()).toString()
        val before = rows.getSettingsSynced(id)
        val next = change(before.toModel())
        val now = clock.nowMillis()
        writer.save(
            adapter, before,
            (before ?: SettingsSyncedEntity(id = id, createdAt = now)).copy(
                defaultReminderOffsets = next.defaultReminderOffsets.joinToString(","),
                defaultDeliveryMode = next.defaultDeliveryMode.stored,
                weekStart = next.weekStart.value,
                timeFormat = when (next.use24h) { true -> "24h"; false -> "12h"; null -> null },
                aiCapture = next.aiCapture,
                aiBrief = next.aiBrief,
                briefTimeMin = next.briefTime?.toStored(),
                updatedAt = now,
            ),
        )
    }

    private fun SettingsSyncedEntity?.toModel(): SyncedSettings {
        if (this == null) return SyncedSettings()
        return SyncedSettings(
            defaultReminderOffsets = defaultReminderOffsets?.split(",")?.mapNotNull { it.trim().toIntOrNull() } ?: listOf(0),
            defaultDeliveryMode = DeliveryMode.fromStored(defaultDeliveryMode) ?: DeliveryMode.Notification,
            weekStart = weekStart?.let { DayOfWeek.of(it.coerceIn(1, 7)) } ?: DayOfWeek.MONDAY,
            use24h = when (timeFormat) { "24h" -> true; "12h" -> false; else -> null },
            aiCapture = aiCapture ?: false,
            aiBrief = aiBrief ?: false,
            briefTime = briefTimeMin?.toTime(),
        )
    }
}
