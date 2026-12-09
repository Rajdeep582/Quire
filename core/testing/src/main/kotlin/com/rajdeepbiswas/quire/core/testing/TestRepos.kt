package com.rajdeepbiswas.quire.core.testing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.AiRepository
import com.rajdeepbiswas.quire.core.data.repository.DiaryEscrow
import com.rajdeepbiswas.quire.core.data.repository.DiaryRepository
import com.rajdeepbiswas.quire.core.data.repository.DiarySession
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.network.AuthDataSource
import com.rajdeepbiswas.quire.core.security.DeviceKeyStore
import com.rajdeepbiswas.quire.core.security.SecureStore
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.SyncRegistry
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryEntrySyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryKeyringSyncAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.rajdeepbiswas.quire.core.data.repository.SearchRepository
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

import com.rajdeepbiswas.quire.core.network.RemoteFunctions
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions

/** Real repositories over an in-memory database (no network, no Hilt). Shared by data and feature tests. */
class TestRepos(val clock: FakeClock = FakeClock()) {
    val db: QuireDatabase = inMemoryDatabase(ApplicationProvider.getApplicationContext<Context>())
    val hlc = HlcSource(object : DeviceIdProvider { override val value = "test" }, clock, db.syncMetaDao())
    val writer = LocalWriter(db, hlc, clock) {}
    val tasks = TaskRepository(
        db.taskDao(), db.taskExtras(), db.syncRows(), db.reminder(), TaskSyncAdapter(db.taskDao()), SubtaskSyncAdapter(db),
        TaskListSyncAdapter(db), TagSyncAdapter(db), TaskTagSyncAdapter(db), ReminderSyncAdapter(db), writer, clock,
    )
    val events = EventRepository(db.event(), db.syncRows(), db.reminder(), EventSyncAdapter(db), EventOverrideSyncAdapter(db), ReminderSyncAdapter(db), writer, clock)
    val notes = NoteRepository(db.note(), db.syncRows(), NoteSyncAdapter(db), NoteLinkSyncAdapter(db), writer, clock)
    val settings = SettingsRepository(db.settings(), db.syncRows(), SettingsSyncedSyncAdapter(db), writer, { "user-1" }, clock)
    val scheduling = SchedulingSource(db.taskDao(), db.taskExtras(), db.reminder(), db.event(), db.alarm(), db.settings(), db.scheduledAlarm(), events, settings)
    val search = SearchRepository(db.taskExtras(), db.event(), db.note())

    /** AI with no backend configured: every call degrades to "no suggestion", like offline. */
    val ai = AiRepository(RemoteFunctions(offlineSupabase), settings)

    /** Diary (security currently off: plain entries). Lazy: needs the Android keystore only if security paths run. */
    val diary by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val functions = RemoteFunctions(offlineSupabase)
        DiaryRepository(
            db.diary(), db.syncRows(), DiaryEntrySyncAdapter(db), DiaryKeyringSyncAdapter(db), writer, DiarySession(clock),
            DeviceKeyStore(context, SecureStore(context)), { "user-1" },
            SyncEngine(db, SyncRegistry(emptySet()), FakeSyncBackend(), hlc, clock), clock, Dispatchers.Default,
            DiaryEscrow(functions, context, CoroutineScope(Dispatchers.Default)), AuthDataSource(offlineSupabase),
        )
    }

    fun close() = db.close()

    companion object {
        /** A Supabase client pointed nowhere: every network call fails fast, like being offline. */
        val offlineSupabase by lazy {
            createSupabaseClient("https://test.invalid", "test-key") { install(Functions); install(io.github.jan.supabase.auth.Auth) {
                    sessionManager = io.github.jan.supabase.auth.MemorySessionManager()
                    codeVerifierCache = io.github.jan.supabase.auth.MemoryCodeVerifierCache()
                    autoLoadFromStorage = false
                    alwaysAutoRefresh = false
                }
            }
        }
    }
}
