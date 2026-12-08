package com.rajdeepbiswas.quire.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.NoteRepository
import com.rajdeepbiswas.quire.core.data.repository.SchedulingSource
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.sync.DeviceIdProvider
import com.rajdeepbiswas.quire.core.sync.HlcSource
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.EventOverrideSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.EventSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.NoteLinkSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.NoteSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.ReminderSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SettingsSyncedSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SubtaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TagSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskListSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskTagSyncAdapter
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.inMemoryDatabase

/** Real repositories over an in-memory database (no network, no Hilt). */
class TestRepos(val clock: FakeClock = FakeClock()) {
    val db: QuireDatabase = inMemoryDatabase(ApplicationProvider.getApplicationContext<Context>())
    private val hlc = HlcSource(object : DeviceIdProvider { override val value = "test" }, clock, db.syncMetaDao())
    val writer = LocalWriter(db, hlc, clock) {}
    val tasks = TaskRepository(
        db.taskDao(), db.taskExtras(), db.syncRows(), db.reminder(), TaskSyncAdapter(db.taskDao()), SubtaskSyncAdapter(db),
        TaskListSyncAdapter(db), TagSyncAdapter(db), TaskTagSyncAdapter(db), ReminderSyncAdapter(db), writer, clock,
    )
    val events = EventRepository(db.event(), db.syncRows(), db.reminder(), EventSyncAdapter(db), EventOverrideSyncAdapter(db), ReminderSyncAdapter(db), writer, clock)
    val notes = NoteRepository(db.note(), db.syncRows(), NoteSyncAdapter(db), NoteLinkSyncAdapter(db), writer, clock)
    val settings = SettingsRepository(db.settings(), db.syncRows(), SettingsSyncedSyncAdapter(db), writer, { "user-1" }, clock)
    val scheduling = SchedulingSource(db.taskDao(), db.taskExtras(), db.reminder(), db.event(), db.alarm(), db.settings(), db.scheduledAlarm(), events, settings)

}
