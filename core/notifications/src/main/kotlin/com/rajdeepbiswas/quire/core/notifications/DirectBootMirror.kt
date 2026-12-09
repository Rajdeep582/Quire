package com.rajdeepbiswas.quire.core.notifications

import androidx.core.content.edit
import android.content.Context
import com.rajdeepbiswas.quire.core.database.entity.ScheduledAlarmEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tiny device-protected copy of alarm-mode entries so alarms ring after a reboot before the first
 * unlock, when the credential-encrypted database is unavailable (docs/04-reminders.md §1).
 */
@Singleton
class DirectBootMirror @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("quire_alarm_mirror", Context.MODE_PRIVATE)

    data class Entry(val key: String, val requestCode: Int, val ownerId: String, val fireAt: Long, val title: String, val body: String)

    fun write(rows: List<ScheduledAlarmEntity>) {
        val value = rows.joinToString("\n") { r ->
            listOf(r.key, r.requestCode, r.ownerId, r.fireAt, r.title, r.body).joinToString("\t") { it.toString().replace("\t", " ").replace("\n", " ") }
        }
        prefs.edit { putString(KEY, value) }
    }

    fun read(): List<Entry> = prefs.getString(KEY, "").orEmpty().lines().filter { it.isNotBlank() }.mapNotNull { line ->
        val p = line.split("\t")
        if (p.size < 6) null else Entry(p[0], p[1].toInt(), p[2], p[3].toLong(), p[4], p[5])
    }

    private companion object { const val KEY = "entries" }
}
