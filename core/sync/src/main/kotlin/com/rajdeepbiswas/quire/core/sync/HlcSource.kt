package com.rajdeepbiswas.quire.core.sync

import androidx.core.content.edit
import android.content.Context
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.dao.SyncMetaDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Stable per-install device id (not a hardware id; reset on reinstall). */
interface DeviceIdProvider {
    val value: String
}

@Singleton
class PrefsDeviceId @Inject constructor(@ApplicationContext private val context: Context) : DeviceIdProvider {
    override val value: String by lazy {
        val prefs = context.getSharedPreferences("quire_device", Context.MODE_PRIVATE)
        prefs.getString(KEY, null) ?: Ids.newId().replace("-", "").takeLast(12).also {
            prefs.edit { putString(KEY, it) }
        }
    }

    private companion object {
        const val KEY = "device_id"
    }
}

/** Lazily restores the HLC from the last persisted value so clocks never go backwards across restarts. */
@Singleton
class HlcSource @Inject constructor(
    private val deviceId: DeviceIdProvider,
    private val clock: Clock,
    private val meta: SyncMetaDao,
) {
    private val mutex = Mutex()
    private var generator: HlcGenerator? = null

    suspend fun get(): HlcGenerator = mutex.withLock {
        generator ?: run {
            val saved = meta.get()
            val parsed = saved?.lastHlc?.let(Hlc::parse)
            val initial = if (parsed != null && saved.cursor == 0L && parsed.wallMillis > clock.nowMillis() + 300_000L) {
                null
            } else {
                parsed
            }
            HlcGenerator(
                node = deviceId.value,
                wallClock = clock::nowMillis,
                initial = initial,
            ).also { generator = it }
        }
    }

    suspend fun reset() = mutex.withLock {
        generator = null
    }

    suspend fun resetOnSkew() = mutex.withLock {
        val cur = meta.get() ?: return@withLock
        val existing = cur.lastHlc?.let(Hlc::parse)
        if (existing != null && existing.wallMillis > clock.nowMillis() + 300_000L) {
            meta.upsert(cur.copy(lastHlc = null))
            generator = null
        }
    }
}
