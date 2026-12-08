package com.rajdeepbiswas.quire.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.rajdeepbiswas.quire.core.database.entity.SyncMetaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncMetaDao {
    @Query("SELECT * FROM sync_meta WHERE id = 0")
    suspend fun get(): SyncMetaEntity?

    @Query("SELECT * FROM sync_meta WHERE id = 0")
    fun observe(): Flow<SyncMetaEntity?>

    @Upsert
    suspend fun upsert(meta: SyncMetaEntity)

    @Query("DELETE FROM sync_meta")
    suspend fun deleteAll()
}
