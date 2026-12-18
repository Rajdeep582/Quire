package com.rajdeepbiswas.quire.core.model

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Stored event (series master when [recurrence] is set). */
data class Event(
    val id: String,
    val title: String,
    val description: String?,
    val location: String?,
    val allDay: Boolean,
    /** Timed: start/end in [zone]. All-day: dates only (end exclusive). */
    val start: ZonedDateTime?,
    val end: ZonedDateTime?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val zone: ZoneId,
    val recurrence: String?,
    val color: String?,
    val deliveryMode: DeliveryMode?,
)

/** One concrete occurrence on the calendar (series expanded, overrides applied). */
data class EventOccurrence(
    val eventId: String,
    /** Key of the original occurrence: epoch millis (timed) or epoch day (all-day). */
    val originalStart: Long,
    val title: String,
    val location: String?,
    val allDay: Boolean,
    val start: ZonedDateTime?,
    val end: ZonedDateTime?,
    val date: LocalDate,
    val endDateExclusive: LocalDate,
    val color: String?,
    val recurring: Boolean,
    val description: String? = null,
)

enum class EditScope { This, ThisAndFollowing, All }

/** Exception to one occurrence of a recurring event. Null fields mean "unchanged". */
data class EventOverride(
    val id: String,
    val eventId: String,
    val originalStart: Long,
    val cancelled: Boolean,
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val start: ZonedDateTime? = null,
    val end: ZonedDateTime? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val allDay: Boolean? = null,
)
