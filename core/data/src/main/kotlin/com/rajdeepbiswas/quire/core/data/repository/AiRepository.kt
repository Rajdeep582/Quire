package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.domain.QuickCaptureParser
import com.rajdeepbiswas.quire.core.domain.RRule
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.network.RemoteFunctions
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/**
 * Optional AI helpers behind the `ai-proxy` Edge Function (docs/04-ai.md). Both features are OFF by
 * default; only the text the user typed (or the rule-based brief) is sent — never diary content,
 * ids or other personal data. Every call falls back to the local result on failure.
 */
class AiRepository @Inject constructor(
    private val functions: RemoteFunctions,
    private val settings: SettingsRepository,
) {
    /** Rewrites the rule-based brief in a warmer tone, or null (feature off / offline / quota). */
    suspend fun rewordBrief(brief: String): String? {
        if (!settings.current().aiBrief) return null
        val out = functions.invoke("ai-proxy", JsonObject(mapOf("task" to JsonPrimitive("brief"), "input" to JsonPrimitive(brief))))
        return out?.get("text")?.jsonPrimitive?.contentOrNull?.trim()?.take(400)?.takeIf { it.isNotBlank() }
    }

    /** NL capture fallback for phrasing the local parser is unsure about. */
    suspend fun parseCapture(text: String, today: LocalDate): QuickCaptureParser.Result? {
        if (!settings.current().aiCapture) return null
        val out = functions.invoke(
            "ai-proxy",
            JsonObject(mapOf("task" to JsonPrimitive("parse"), "input" to JsonPrimitive(text), "today" to JsonPrimitive(today.toString()))),
        )?.get("json") as? JsonObject ?: return null
        fun s(k: String) = out[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
        return runCatching {
            QuickCaptureParser.Result(
                kind = if (s("kind") == "event") QuickCaptureParser.Kind.Event else QuickCaptureParser.Kind.Task,
                title = s("title") ?: text,
                date = s("date")?.let(LocalDate::parse),
                time = s("time")?.let(LocalTime::parse),
                endTime = s("end_time")?.let(LocalTime::parse),
                rrule = s("rrule")?.let(RRule::parse),
                reminderOffsetsMin = runCatching { out["reminders"]!!.jsonArray.mapNotNull { it.jsonPrimitive.intOrNull } }.getOrDefault(emptyList()),
                // Models tend to invent a priority; keep it only when the user signalled one.
                priority = if (Regex("(?i)(!|urgent|important|asap|\\bp[1-3]\\b)").containsMatchIn(text)) {
                    out["priority"]?.jsonPrimitive?.intOrNull?.let(TaskPriority::fromStored) ?: TaskPriority.None
                } else {
                    TaskPriority.None
                },
                list = s("list"),
                confidence = 0.9,
            )
        }.getOrNull()
    }
}
