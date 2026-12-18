package com.rajdeepbiswas.quire

import android.app.Application
import android.os.UserManager
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.QLog
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.DiarySession
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.notifications.NotificationChannels
import com.rajdeepbiswas.quire.core.notifications.ReconcileWorker
import com.rajdeepbiswas.quire.core.notifications.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class QuireApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var auth: dagger.Lazy<AuthRepository>
    @Inject lateinit var scheduler: dagger.Lazy<ReminderScheduler>
    @Inject lateinit var diarySession: DiarySession
    @Inject lateinit var prefs: dagger.Lazy<PreferencesRepository>
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        QLog.install { level, tag, message, error ->
            // Release: warnings/errors only, never user content (docs/04-architecture.md §7).
            if (BuildConfig.DEBUG || level >= QLog.Level.Warn) {
                Log.println(level.toPriority(), "Quire/$tag", message + (error?.let { " — ${it::class.simpleName}" } ?: ""))
            }
        }
        NotificationChannels.ensure(this)
        // Direct boot (before first unlock): credential storage (DB, DataStore, WorkManager) is not
        // available. Only the alarm mirror runs then (SystemEventsReceiver / FireReceiver).
        if (!getSystemService(UserManager::class.java).isUserUnlocked) return
        com.rajdeepbiswas.quire.core.network.BackendConfig.init(this)
        auth.get().bindSyncToSession()
        scheduler.get().start()
        ReconcileWorker.schedule(this)
        scope.launch { prefs.get().preferences.collect { diarySession.autoLockMillis = it.diaryLockSeconds * 1000L } }
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    diarySession.onForeground()
                    auth.get().syncOnForeground()
                }
                override fun onStop(owner: LifecycleOwner) {
                    diarySession.onBackground()
                    if (diarySession.autoLockMillis == 0L) diarySession.lock()
                }
            },
        )
    }

    private fun QLog.Level.toPriority() = when (this) {
        QLog.Level.Debug -> Log.DEBUG
        QLog.Level.Info -> Log.INFO
        QLog.Level.Warn -> Log.WARN
        QLog.Level.Error -> Log.ERROR
    }
}
