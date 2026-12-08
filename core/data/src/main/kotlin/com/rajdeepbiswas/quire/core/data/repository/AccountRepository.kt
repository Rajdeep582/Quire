package com.rajdeepbiswas.quire.core.data.repository

import android.content.Context
import android.net.Uri
import com.rajdeepbiswas.quire.core.database.dao.AlarmDao
import com.rajdeepbiswas.quire.core.database.dao.EventDao
import com.rajdeepbiswas.quire.core.database.dao.NoteDao
import com.rajdeepbiswas.quire.core.database.dao.ReminderDao
import com.rajdeepbiswas.quire.core.database.dao.TaskExtrasDao
import com.rajdeepbiswas.quire.core.database.entity.AlarmEntity
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.database.entity.EventOverrideEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteEntity
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.database.entity.SubtaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TagEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskListEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskTagEntity
import com.rajdeepbiswas.quire.core.network.RemoteFunctions
import com.rajdeepbiswas.quire.core.sync.SyncJson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import javax.inject.Inject

/** Data export (JSON / Markdown) and in-app account deletion (docs/04-security.md §8). */
class AccountRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val extras: TaskExtrasDao,
    private val events: EventDao,
    private val reminders: ReminderDao,
    private val alarms: AlarmDao,
    private val notes: NoteDao,
    private val tasks: TaskRepository,
    private val diary: DiaryRepository,
    private val functions: RemoteFunctions,
    private val auth: AuthRepository,
) {
    enum class Format { Json, Markdown }

    /** Writes the export to [uri]. Diary is included (decrypted) only if [includeDiary] and unlocked. */
    suspend fun export(uri: Uri, format: Format, includeDiary: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val text = if (format == Format.Json) json(includeDiary) else markdown(includeDiary)
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
        }.isSuccess
    }

    private suspend fun json(includeDiary: Boolean): String {
        fun <T> arr(s: kotlinx.serialization.KSerializer<T>, rows: List<T>) = SyncJson.encodeToJsonElement(ListSerializer(s), rows)
        val subtasks = extras.allTasks().flatMap { extras.subtasks(it.id) }
        val obj = JsonObject(
            buildMap {
                put("app", JsonPrimitive("Quire"))
                put("format", JsonPrimitive(1))
                put("exported_at", JsonPrimitive(Instant.now().toString()))
                put("tasks", arr(TaskEntity.serializer(), extras.allTasks()))
                put("subtasks", arr(SubtaskEntity.serializer(), subtasks))
                put("lists", arr(TaskListEntity.serializer(), extras.observeLists().first()))
                put("tags", arr(TagEntity.serializer(), extras.observeTags().first()))
                put("task_tags", arr(TaskTagEntity.serializer(), extras.observeTaskTags().first()))
                put("events", arr(EventEntity.serializer(), events.all()))
                put("event_overrides", arr(EventOverrideEntity.serializer(), events.allOverrides()))
                put("reminders", arr(ReminderEntity.serializer(), reminders.all()))
                put("alarms", arr(AlarmEntity.serializer(), alarms.all()))
                put("notes", arr(NoteEntity.serializer(), notes.all()))
                if (includeDiary) {
                    put(
                        "diary",
                        JsonArray(
                            diary.entries.first().map { e ->
                                JsonObject(
                                    mapOf(
                                        "date" to JsonPrimitive(e.date.toString()), "title" to JsonPrimitive(e.title), "body" to JsonPrimitive(e.body),
                                        "mood" to JsonPrimitive(e.mood), "font" to JsonPrimitive(e.font), "words" to JsonPrimitive(e.words),
                                    ),
                                )
                            },
                        ),
                    )
                }
            },
        )
        return SyncJson.encodeToString(JsonObject.serializer(), obj)
    }

    private suspend fun markdown(includeDiary: Boolean): String = buildString {
        appendLine("# Quire export"); appendLine("_${Instant.now()}_"); appendLine()
        appendLine("## Tasks")
        tasks.observeTasks().first().forEach { t ->
            append("- [${if (t.isDone) "x" else " "}] ${t.title}")
            t.dueDate?.let { append(" — $it") }; t.dueTime?.let { append(" $it") }
            t.listName?.let { append(" #$it") }
            appendLine()
            t.notes?.lines()?.forEach { appendLine("    $it") }
        }
        appendLine(); appendLine("## Events")
        events.all().map { it.toModel() }.sortedBy { it.startDate ?: it.start?.toLocalDate() }.forEach { e ->
            appendLine("- **${e.title}** — ${e.startDate ?: e.start}" + (e.recurrence?.let { " (repeats: $it)" } ?: "") + (e.location?.let { " @ $it" } ?: ""))
        }
        appendLine(); appendLine("## Notes")
        notes.all().map { it.toModel() }.forEach { n ->
            appendLine(); appendLine("### ${n.title.ifBlank { "Untitled" }}")
            n.blocks.forEach { b ->
                appendLine(
                    when (b.type) {
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Heading1 -> "# ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Heading2 -> "## ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Heading3 -> "### ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Bullet -> "- ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Numbered -> "1. ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Checklist -> "- [${if (b.checked) "x" else " "}] ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Quote -> "> ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Divider -> "---"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Code -> "```\n${b.text}\n```"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Mention -> "→ ${b.text}"
                        com.rajdeepbiswas.quire.core.model.NoteBlock.Type.Paragraph -> b.text
                    },
                )
            }
        }
        if (includeDiary) {
            appendLine(); appendLine("## Diary")
            diary.entries.first().sortedBy { it.date }.forEach { e ->
                appendLine(); appendLine("### ${e.date}${e.mood?.let { " $it" } ?: ""}${if (e.title.isNotBlank()) " — ${e.title}" else ""}"); appendLine(e.body)
            }
        }
    }

    sealed interface DeleteResult {
        data object Deleted : DeleteResult
        data object Failed : DeleteResult
    }

    /** Deletes the cloud account and all its rows (Edge Function), then wipes this device. */
    suspend fun deleteAccount(): DeleteResult {
        val ok = functions.invoke("delete-account", JsonObject(emptyMap()))?.get("deleted")?.let { (it as? JsonPrimitive)?.content == "true" } == true
        if (!ok) return DeleteResult.Failed
        auth.signOut(force = true)
        return DeleteResult.Deleted
    }
}
