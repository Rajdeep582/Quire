package com.rajdeepbiswas.quire.core.sync.adapter

import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.sync.SyncAdapter
import javax.inject.Inject

class TaskSyncAdapter @Inject constructor(private val dao: TaskDao) :
    SyncAdapter<TaskEntity>("task", TaskEntity.serializer()) {
    override suspend fun load(id: String) = dao.get(id)
    override suspend fun store(row: TaskEntity) = dao.upsert(row)
    override fun idOf(row: TaskEntity) = row.id
    override fun withMeta(row: TaskEntity, fieldClock: String, serverSeq: Long, syncState: String) =
        row.copy(fieldClock = fieldClock, serverSeq = serverSeq, syncState = syncState)
}
