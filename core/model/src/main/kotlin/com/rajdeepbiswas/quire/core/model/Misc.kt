package com.rajdeepbiswas.quire.core.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class Alarm(
    val id: String,
    val time: LocalTime,
    val days: Set<DayOfWeek>,
    val label: String,
    val soundUri: String?,
    val vibrate: Boolean,
    val snoozeMin: Int,
    val enabled: Boolean,
    val skipNextDate: LocalDate?,
)

data class Note(
    val id: String,
    val title: String,
    val blocks: List<NoteBlock>,
    val pinned: Boolean,
    val updatedAt: Instant,
)

/** Block document model shared by notes and task notes (ADR-0004). Serialized as JSON. */
@kotlinx.serialization.Serializable
data class NoteBlock(
    val id: String,
    val type: Type,
    val text: String = "",
    val checked: Boolean = false,
    /** For mentions: "task:<id>" / "event:<id>". */
    val ref: String? = null,
) {
    @kotlinx.serialization.Serializable
    enum class Type { Paragraph, Heading1, Heading2, Heading3, Bullet, Numbered, Checklist, Quote, Divider, Code, Mention }
}

@kotlinx.serialization.Serializable
data class NoteDocument(val v: Int = 1, val blocks: List<NoteBlock> = emptyList())

/** Decrypted diary entry — exists only in memory while the diary is unlocked. */
data class DiaryEntry(
    val id: String,
    val date: LocalDate,
    val createdAt: Instant,
    val updatedAt: Instant,
    val title: String,
    val body: String,
    val font: String,
    val fontSize: Float,
    val lineSpacing: Float,
    val mood: String?,
    val words: Int,
    val conflictOf: String?,
)

@kotlinx.serialization.Serializable
data class DiaryPayload(
    val v: Int = 1,
    val title: String = "",
    val body: String = "",
    val font: String = "ModernSerif",
    val size: Float = 18f,
    val spacing: Float = 1.6f,
    val mood: String? = null,
    val words: Int = 0,
)

/** Synced defaults (docs/04-data-model.md settings_synced). */
data class SyncedSettings(
    val defaultReminderOffsets: List<Int> = listOf(0),
    val defaultDeliveryMode: DeliveryMode = DeliveryMode.Notification,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val use24h: Boolean? = null,
    val aiCapture: Boolean = false,
    val aiBrief: Boolean = false,
    val briefTime: LocalTime? = null,
)

data class SearchResult(val kind: Kind, val id: String, val title: String, val subtitle: String?) {
    enum class Kind { Task, Event, Note, Diary }
}
