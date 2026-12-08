package com.rajdeepbiswas.quire.core.database.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.database.dao.OutboxDao
import com.rajdeepbiswas.quire.core.database.dao.SyncMetaDao
import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): QuireDatabase =
        Room.databaseBuilder(context, QuireDatabase::class.java, QuireDatabase.NAME)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    @Provides fun taskDao(db: QuireDatabase): TaskDao = db.taskDao()
    @Provides fun outboxDao(db: QuireDatabase): OutboxDao = db.outboxDao()
    @Provides fun syncMetaDao(db: QuireDatabase): SyncMetaDao = db.syncMetaDao()
    @Provides fun taskExtrasDao(db: QuireDatabase) = db.taskExtras()
    @Provides fun eventDao(db: QuireDatabase) = db.event()
    @Provides fun reminderDao(db: QuireDatabase) = db.reminder()
    @Provides fun alarmDao(db: QuireDatabase) = db.alarm()
    @Provides fun noteDao(db: QuireDatabase) = db.note()
    @Provides fun diaryDao(db: QuireDatabase) = db.diary()
    @Provides fun settingsDao(db: QuireDatabase) = db.settings()
    @Provides fun scheduledAlarmDao(db: QuireDatabase) = db.scheduledAlarm()
    @Provides fun syncRowsDao(db: QuireDatabase) = db.syncRows()
}
