package com.rajdeepbiswas.quire.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Calls Supabase Edge Functions with the user's JWT (`ai-proxy`, `delete-account`). The Gemini key
 * and other secrets live only in Edge Function secrets (docs/04-ai.md, docs/04-security.md).
 */
@Singleton
class RemoteFunctions @Inject constructor(private val client: SupabaseClient) {
    /** Returns the JSON response object, or null on any failure (callers degrade gracefully). */
    suspend fun invoke(name: String, body: JsonObject): JsonObject? = runCatching {
        if (!BackendConfig.isConfigured) return null
        val response = client.functions.invoke(name) {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        if (!response.status.isSuccess()) return null
        Json.parseToJsonElement(response.bodyAsText()).jsonObject
    }.getOrNull()

    /** Like [invoke] but keeps the HTTP status (0 = network/other failure) so callers can explain errors. */
    suspend fun call(name: String, body: JsonObject): Pair<Int, JsonObject?> {
        if (!BackendConfig.isConfigured) return 0 to null
        return try {
            val response = client.functions.invoke(name) {
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
            val json = runCatching { Json.parseToJsonElement(response.bodyAsText()).jsonObject }.getOrNull()
            response.status.value to json
        } catch (e: io.github.jan.supabase.exceptions.RestException) {
            e.statusCode to null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            0 to null
        }
    }
}
