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
}
