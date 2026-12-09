package com.rajdeepbiswas.quire.core.data

import com.rajdeepbiswas.quire.core.data.repository.DiaryLockState
import com.rajdeepbiswas.quire.core.data.repository.DiaryRepository
import com.rajdeepbiswas.quire.core.model.DiaryPayload
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** Diary with security switched off (owner decision 2026-12-09): always open, entries stored as plain JSON. */
@RunWith(RobolectricTestRunner::class)
class DiaryRepositoryTest {
    private val repos = TestRepos()
    private val diary get() = repos.diary
    private val day = LocalDate.of(2026, 12, 9)

    @After fun tearDown() = repos.close()

    @Test
    fun `diary is open without any setup`() = runBlocking {
        assertEquals(DiaryLockState.Unlocked, diary.lockState.first())
    }

    @Test
    fun `entries save, list, open, edit and search`() = runBlocking {
        val id = diary.save(null, day, DiaryPayload(title = "Monsoon", body = "Rain all afternoon, tea on the balcony", mood = "calm"))
        val listed = diary.entries.first().single()
        assertEquals("Monsoon", listed.title)
        assertEquals(7, listed.words)
        assertEquals(day, listed.date)

        diary.save(id, day, DiaryPayload(title = "Monsoon", body = "Rain stopped"))
        assertEquals("Rain stopped", diary.get(id)!!.body)
        assertEquals(1, diary.entries.first().size)
        assertEquals(listOf(id), diary.search("stopped").map { it.id })
        assertTrue(diary.search("snow").isEmpty())
    }

    @Test
    fun `stored as plain JSON with key_version 0 and queued for sync`() = runBlocking {
        val id = diary.save(null, day, DiaryPayload(body = "Plain words"))
        val row = repos.db.syncRows().getDiaryEntry(id)!!
        assertEquals(DiaryRepository.PLAIN, row.keyVersion)
        assertTrue(row.ciphertext.contains("Plain words"))
        assertEquals(1, repos.db.outboxDao().observeCount().first())
    }

    @Test
    fun `deleted entries disappear and come back on restore`() = runBlocking {
        val id = diary.save(null, day, DiaryPayload(body = "Oops"))
        diary.delete(id)
        assertTrue(diary.entries.first().isEmpty())
        diary.restore(id)
        assertEquals(1, diary.entries.first().size)
    }

    @Test
    fun `older encrypted entries are left untouched and hidden`() = runBlocking {
        val id = diary.save(null, day, DiaryPayload(body = "x"))
        val row = repos.db.syncRows().getDiaryEntry(id)!!
        repos.db.syncRows().upsertDiaryEntry(row.copy(id = "legacy", keyVersion = 1, ciphertext = "AQID"))
        assertEquals(listOf(id), diary.entries.first().map { it.id })
    }
}
