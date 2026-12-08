package com.rajdeepbiswas.quire.core.testing

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import kotlinx.coroutines.Dispatchers

/** In-memory database for Robolectric tests (framework SQLite driver; the bundled native driver cannot load on a desktop JVM). */
fun inMemoryDatabase(context: Context): QuireDatabase =
    Room.inMemoryDatabaseBuilder(context, QuireDatabase::class.java)
        .setDriver(AndroidSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
