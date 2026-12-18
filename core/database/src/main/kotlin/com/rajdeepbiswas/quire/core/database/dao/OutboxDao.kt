package com.rajdeepbiswas.quire.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import com.rajdeepbiswas.quire.core.database.entity.OutboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OutboxDao {
    @Insert
    suspend fun insert(op: OutboxEntity)

    @Query("SELECT * FROM outbox WHERE last_error IS NULL OR last_error NOT IN ('clock_skew', 'conflict') ORDER BY created_at, op_id LIMIT :limit")
    suspend fun oldest(limit: Int): List<OutboxEntity>

    @Query("DELETE FROM outbox WHERE op_id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("UPDATE outbox SET attempts = attempts + 1, last_error = :error WHERE op_id IN (:ids)")
    suspend fun markFailed(ids: List<String>, error: String)

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox WHERE entity = :entity AND entity_id = :entityId")
    suspend fun pendingFor(entity: String, entityId: String): Int

    @Query("SELECT * FROM outbox WHERE entity = :entity AND entity_id = :entityId ORDER BY created_at")
    suspend fun opsFor(entity: String, entityId: String): List<OutboxEntity>

    @Query("DELETE FROM outbox")
    suspend fun deleteAll()
}
