package com.rajdeepbiswas.quire.core.data

import com.rajdeepbiswas.quire.core.testing.TestRepos
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.model.EditScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class EventRepositoryTest {
    private val r = TestRepos()
    private val zone = ZoneId.of("Asia/Kolkata")
    private val start = ZonedDateTime.of(2026, 12, 7, 10, 0, 0, 0, zone) // Monday
    private val from = LocalDate.of(2026, 12, 1)
    private val to = LocalDate.of(2026, 12, 31)

    @After fun tearDown() = r.db.close()

    private suspend fun weekly() = r.events.create(EventDraft("Standup", start = start, end = start.plusMinutes(30), recurrence = "FREQ=WEEKLY;BYDAY=MO"))
    private suspend fun dates() = r.events.occurrences(from, to, zone).map { it.date.dayOfMonth }

    @Test fun `weekly series expands`() = runBlocking {
        weekly()
        assertEquals(listOf(7, 14, 21, 28), dates())
    }

    @Test fun `edit this occurrence creates an override`() = runBlocking {
        val id = weekly()
        val key = start.plusWeeks(1).toInstant().toEpochMilli()
        r.events.update(id, EventDraft("Moved standup", start = start.plusWeeks(1).plusDays(1), end = start.plusWeeks(1).plusDays(1).plusMinutes(30)), EditScope.This, key)
        val occ = r.events.occurrences(from, to, zone)
        assertEquals(listOf(7, 15, 21, 28), occ.map { it.date.dayOfMonth })
        assertEquals("Moved standup", occ[1].title)
    }

    @Test fun `this and following splits the series`() = runBlocking {
        val id = weekly()
        val third = start.plusWeeks(2)
        r.events.update(id, EventDraft("Standup v2", start = third.withHour(11), end = third.withHour(11).plusMinutes(30), recurrence = "FREQ=WEEKLY;BYDAY=MO"), EditScope.ThisAndFollowing, third.toInstant().toEpochMilli())
        val occ = r.events.occurrences(from, to, zone)
        assertEquals(listOf("Standup", "Standup", "Standup v2", "Standup v2"), occ.map { it.title })
        assertEquals(11, occ[2].start!!.hour)
    }

    @Test fun `delete this occurrence only`() = runBlocking {
        val id = weekly()
        r.events.delete(id, EditScope.This, start.plusWeeks(2).toInstant().toEpochMilli())
        assertEquals(listOf(7, 14, 28), dates())
    }

    @Test fun `edit all from a later occurrence shifts the whole series`() = runBlocking {
        val id = weekly()
        val second = start.plusWeeks(1)
        r.events.update(id, EventDraft("Standup", start = second.withHour(9), end = second.withHour(9).plusMinutes(30), recurrence = "FREQ=WEEKLY;BYDAY=MO"), EditScope.All, second.toInstant().toEpochMilli())
        val occ = r.events.occurrences(from, to, zone)
        assertEquals(listOf(7, 14, 21, 28), occ.map { it.date.dayOfMonth })
        assertEquals(listOf(9, 9, 9, 9), occ.map { it.start!!.hour })
    }

    @Test fun `all-day multi-day event`() = runBlocking {
        r.events.create(EventDraft("Trip", allDay = true, startDate = LocalDate.of(2026, 12, 10), endDateExclusive = LocalDate.of(2026, 12, 13)))
        val occ = r.events.occurrences(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 11), zone)
        assertEquals(1, occ.size)
        assertEquals(LocalDate.of(2026, 12, 13), occ.single().endDateExclusive)
    }
}
