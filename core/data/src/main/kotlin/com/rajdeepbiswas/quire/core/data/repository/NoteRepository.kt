package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.dao.NoteDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.entity.NoteEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteLinkEntity
import com.rajdeepbiswas.quire.core.model.Note
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.model.NoteDocument
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.NoteLinkSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.NoteSyncAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepository @Inject constructor(
    private val dao: NoteDao,
    private val rows: SyncRowsDao,
    private val adapter: NoteSyncAdapter,
    private val linkAdapter: NoteLinkSyncAdapter,
    private val writer: LocalWriter,
    private val clock: Clock,
) {
    fun observeAll(): Flow<List<Note>> = dao.observeAll().map { it.map { n -> n.toModel() } }
    fun observe(id: String): Flow<Note?> = dao.observe(id).map { it?.takeIf { n -> n.deletedAt == null }?.toModel() }

    /** Notes that mention [targetId] (a task or event) — shown as backlinks. */
    fun observeBacklinks(targetId: String): Flow<List<String>> =
        dao.observeLinks(targetId).map { links -> links.filter { it.targetId == targetId }.map { it.noteId } }

    suspend fun create(title: String = "", blocks: List<NoteBlock> = emptyList()): String {
        val now = clock.nowMillis()
        val id = Ids.newId(now)
        writer.save(adapter, null, NoteEntity(id = id, title = title.trim(), body = encode(blocks), sortOrder = "", createdAt = now, updatedAt = now))
        syncLinks(id, blocks)
        return id
    }

    suspend fun save(id: String, title: String, blocks: List<NoteBlock>) {
        val before = rows.getNote(id) ?: return
        writer.save(adapter, before, before.copy(title = title.trim(), body = encode(blocks), updatedAt = clock.nowMillis()))
        syncLinks(id, blocks)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = update(id) { it.copy(pinned = pinned) }
    suspend fun delete(id: String) = update(id) { it.copy(deletedAt = clock.nowMillis()) }
    suspend fun restore(id: String) = update(id) { it.copy(deletedAt = null) }

    private suspend fun update(id: String, change: (NoteEntity) -> NoteEntity) {
        val before = rows.getNote(id) ?: return
        writer.save(adapter, before, change(before).copy(updatedAt = clock.nowMillis()))
    }

    private suspend fun syncLinks(noteId: String, blocks: List<NoteBlock>) {
        val now = clock.nowMillis()
        val refs = blocks.mapNotNull { b -> b.ref?.split(":", limit = 2)?.takeIf { it.size == 2 } }.associate { it[1] to it[0] }
        val existing = dao.observeLinks(noteId).first().filter { it.noteId == noteId }
        existing.filter { it.targetId !in refs }.forEach { writer.save(linkAdapter, it, it.copy(deletedAt = now, updatedAt = now)) }
        refs.filter { (target, _) -> existing.none { it.targetId == target } }.forEach { (target, type) ->
            val prior = dao.findLink(noteId, target)
            writer.save(linkAdapter, prior, (prior ?: NoteLinkEntity(Ids.newId(now), noteId, type, target, createdAt = now)).copy(deletedAt = null, updatedAt = now))
        }
    }

    private fun encode(blocks: List<NoteBlock>) = ModelJson.encodeToString(NoteDocument.serializer(), NoteDocument(blocks = blocks))
}
