package com.rajdeepbiswas.quire

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.rajdeepbiswas.quire.core.common.QLog
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.notifications.NotificationChannels
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class QuireApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var auth: AuthRepository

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
        auth.bindSyncToSession()
    }

    private fun QLog.Level.toPriority() = when (this) {
        QLog.Level.Debug -> Log.DEBUG
        QLog.Level.Info -> Log.INFO
        QLog.Level.Warn -> Log.WARN
        QLog.Level.Error -> Log.ERROR
    }
}
