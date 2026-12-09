package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Dispatcher
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.common.QuireDispatcher
import com.rajdeepbiswas.quire.core.database.dao.DiaryDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.entity.DiaryEntryEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryKeyringEntity
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.model.DiaryEntry
import com.rajdeepbiswas.quire.core.model.DiaryPayload
import com.rajdeepbiswas.quire.core.security.DeviceKeyStore
import com.rajdeepbiswas.quire.core.security.DiaryCrypto
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryEntrySyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryKeyringSyncAdapter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton

enum class DiaryLockState { NotSetUp, Locked, Unlocked }

enum class RecoverResult { Success, WrongPassword, NoBackup, Failed }

sealed interface DiaryUnlockResult {
    data object Success : DiaryUnlockResult
    data object WrongSecret : DiaryUnlockResult
    data object NotSetUp : DiaryUnlockResult
}

/** Holds the decrypted DEK in memory only while unlocked; zeroed on lock. */
@Singleton
class DiarySession @Inject constructor(private val clock: Clock) {
    private val dek = MutableStateFlow<ByteArray?>(null)
    val key: StateFlow<ByteArray?> = dek.asStateFlow()
    private var backgroundAt: Long? = null

    /** Auto-lock delay after the app goes to background (0 = immediately). */
    var autoLockMillis: Long = 60_000

    fun set(key: ByteArray) { dek.value = key }

    fun lock() {
        dek.value?.fill(0)
        dek.value = null
    }

    fun onBackground() { backgroundAt = clock.nowMillis() }

    fun onForeground() {
        val at = backgroundAt ?: return
        backgroundAt = null
        if (clock.nowMillis() - at >= autoLockMillis) lock()
    }
}

/**
 * Private, end-to-end encrypted diary (docs/04-security.md §5). The server only ever sees
 * ciphertext and wrapped keys.
 */
@Singleton
class DiaryRepository @Inject constructor(
    private val dao: DiaryDao,
    private val rows: SyncRowsDao,
    private val entryAdapter: DiaryEntrySyncAdapter,
    private val keyringAdapter: DiaryKeyringSyncAdapter,
    private val writer: LocalWriter,
    private val session: DiarySession,
    private val deviceKeys: DeviceKeyStore,
    private val user: CurrentUser,
    private val engine: SyncEngine,
    private val clock: Clock,
    @Dispatcher(QuireDispatcher.Default) private val cpu: CoroutineDispatcher,
    private val escrow: DiaryEscrow,
    private val auth: com.rajdeepbiswas.quire.core.network.AuthDataSource,
) {
    /** Puts the key in the session and makes sure the account-recovery backup exists. */
    private suspend fun open(dek: ByteArray) {
        session.set(dek)
        // Account-recovery backup off while diary security is off:
        // user.id()?.let { escrow.backUp(it, dek) }
    }

    // ------------------------------------------------------------------------------------------
    // DIARY SECURITY OFF (owner decision 2026-12-09): the diary is completely open — no passphrase,
    // no lock, no encryption, no account-recovery backup. Entries are stored as plain JSON with
    // key_version = 0. Every security path below is kept, commented out, to be switched back on later
    // (see docs/04-security.md §5 / §5a and ADR-0003). Older encrypted entries (key_version ≥ 1)
    // stay untouched in the database and are simply not shown while security is off.
    // ------------------------------------------------------------------------------------------

    // val lockState: Flow<DiaryLockState> = combine(dao.observeKeyring(), session.key) { ring, key ->
    //     when {
    //         ring == null || ring.wrappedDekPass == null -> DiaryLockState.NotSetUp
    //         key == null -> DiaryLockState.Locked
    //         else -> DiaryLockState.Unlocked
    //     }
    // }
    val lockState: Flow<DiaryLockState> = flowOf(DiaryLockState.Unlocked)

    // val entries: Flow<List<DiaryEntry>> = combine(dao.observeAll(), session.key) { rows, key ->
    //     if (key == null) emptyList() else rows.mapNotNull { it.decrypt(key) }
    // }
    val entries: Flow<List<DiaryEntry>> = dao.observeAll().map { rows -> rows.mapNotNull { it.readOpen() } }

    fun lock() = session.lock()

    /** Pull first so a keyring created on another device is never overwritten. */
    suspend fun refreshKeyring(): Boolean {
        engine.syncOnce()
        return dao.keyring() != null
    }

    /** Creates the keyring. Returns the recovery key (show once). */
    suspend fun setUp(passphrase: CharArray): String = withContext(cpu) {
        val userId = user.id() ?: error("Not signed in")
        val dek = DiaryCrypto.newDek()
        val salt = DiaryCrypto.newSalt()
        val params = DiaryCrypto.KdfParams()
        val recovery = DiaryCrypto.newRecoveryKey()
        val now = clock.nowMillis()
        val id = keyringId(userId)
        val before = rows.getDiaryKeyring(id)
        writer.save(
            keyringAdapter, before,
            DiaryKeyringEntity(
                id = id,
                wrappedDekPass = DiaryCrypto.wrap(DiaryCrypto.passKek(passphrase, salt, params), dek),
                passSalt = DiaryCrypto.b64(salt),
                kdfParams = params.encode(),
                wrappedDekRecovery = DiaryCrypto.wrap(DiaryCrypto.recoveryKek(recovery), dek),
                keyVersion = 1,
                revision = before?.revision ?: 1,
                createdAt = before?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        passphrase.fill(' ')
        open(dek)
        DiaryCrypto.formatRecoveryKey(recovery)
    }

    suspend fun unlockWithPassphrase(passphrase: CharArray): DiaryUnlockResult = withContext(cpu) {
        val ring = dao.keyring() ?: return@withContext DiaryUnlockResult.NotSetUp
        val wrapped = ring.wrappedDekPass ?: return@withContext DiaryUnlockResult.NotSetUp
        val kek = DiaryCrypto.passKek(passphrase, DiaryCrypto.unb64(ring.passSalt ?: ""), DiaryCrypto.KdfParams.decode(ring.kdfParams))
        passphrase.fill(' ')
        runCatching { DiaryCrypto.unwrap(kek, wrapped) }
            .map { open(it); DiaryUnlockResult.Success }
            .getOrElse { DiaryUnlockResult.WrongSecret }
    }

    suspend fun unlockWithRecoveryKey(text: String): DiaryUnlockResult = withContext(cpu) {
        val ring = dao.keyring() ?: return@withContext DiaryUnlockResult.NotSetUp
        val key = DiaryCrypto.parseRecoveryKey(text) ?: return@withContext DiaryUnlockResult.WrongSecret
        runCatching { DiaryCrypto.unwrap(DiaryCrypto.recoveryKek(key), ring.wrappedDekRecovery ?: "") }
            .map { open(it); DiaryUnlockResult.Success }
            .getOrElse { DiaryUnlockResult.WrongSecret }
    }

    /** Requires unlocked. Same DEK, new PassKEK. */
    suspend fun changePassphrase(newPassphrase: CharArray) = withContext(cpu) {
        val dek = session.key.value ?: error("Locked")
        val ring = dao.keyring() ?: error("Not set up")
        val salt = DiaryCrypto.newSalt()
        val params = DiaryCrypto.KdfParams()
        writer.save(
            keyringAdapter, ring,
            ring.copy(
                wrappedDekPass = DiaryCrypto.wrap(DiaryCrypto.passKek(newPassphrase, salt, params), dek),
                passSalt = DiaryCrypto.b64(salt), kdfParams = params.encode(), updatedAt = clock.nowMillis(),
            ),
        )
        newPassphrase.fill(' ')
    }

    /** Requires unlocked. Returns the new recovery key (old one stops working). */
    suspend fun regenerateRecoveryKey(): String = withContext(cpu) {
        val dek = session.key.value ?: error("Locked")
        val ring = dao.keyring() ?: error("Not set up")
        val recovery = DiaryCrypto.newRecoveryKey()
        writer.save(keyringAdapter, ring, ring.copy(wrappedDekRecovery = DiaryCrypto.wrap(DiaryCrypto.recoveryKek(recovery), dek), updatedAt = clock.nowMillis()))
        DiaryCrypto.formatRecoveryKey(recovery)
    }

    // Biometric / device-credential unlock
    fun canUseDeviceUnlock(): Boolean = deviceKeys.isDeviceSecure()
    suspend fun isDeviceUnlockEnabled(): Boolean = deviceKeys.hasWrappedDek()
    fun enableCipher(): Cipher? = deviceKeys.encryptCipher()
    suspend fun completeEnable(authorized: Cipher) {
        val dek = session.key.value ?: return
        deviceKeys.storeDek(authorized, dek)
    }
    suspend fun unlockCipher(): Cipher? = deviceKeys.decryptCipher()
    suspend fun completeDeviceUnlock(authorized: Cipher): DiaryUnlockResult {
        val dek = deviceKeys.readDek(authorized) ?: return DiaryUnlockResult.WrongSecret
        open(dek)
        return DiaryUnlockResult.Success
    }

    /**
     * Forgot passphrase: confirm the account password, fetch the backed-up key, check it really opens
     * this diary, then unlock. The caller then asks for a new passphrase ([changePassphrase]).
     */
    suspend fun recoverWithAccount(password: CharArray): RecoverResult {
        val email = auth.currentEmail() ?: return RecoverResult.Failed
        val signIn = auth.signIn(email, String(password))
        password.fill(' ')
        if (signIn !is com.rajdeepbiswas.quire.core.model.AuthResult.Success) {
            return if ((signIn as? com.rajdeepbiswas.quire.core.model.AuthResult.Failure)?.reason == com.rajdeepbiswas.quire.core.model.AuthFailure.InvalidCredentials) RecoverResult.WrongPassword else RecoverResult.Failed
        }
        return when (val r = escrow.recover()) {
            is EscrowRecovery.Key -> withContext(cpu) {
                val sample = dao.observeAll().first().firstOrNull()
                if (sample != null && sample.decrypt(r.dek) == null) return@withContext RecoverResult.Failed
                session.set(r.dek)
                RecoverResult.Success
            }
            EscrowRecovery.NeedsPassword -> RecoverResult.WrongPassword
            EscrowRecovery.NoBackup -> RecoverResult.NoBackup
            EscrowRecovery.Offline -> RecoverResult.Failed
        }
    }
    suspend fun disableDeviceUnlock() = deviceKeys.clear()

    // Entries
    suspend fun get(id: String): DiaryEntry? {
        // val key = session.key.value ?: return null
        // return rows.getDiaryEntry(id)?.takeIf { it.deletedAt == null }?.decrypt(key)
        return rows.getDiaryEntry(id)?.takeIf { it.deletedAt == null }?.readOpen()
    }

    suspend fun save(id: String?, date: LocalDate, payload: DiaryPayload): String = withContext(cpu) {
        // val key = session.key.value ?: error("Locked")
        val now = clock.nowMillis()
        val before = id?.let { rows.getDiaryEntry(it) }
        val rowId = before?.id ?: Ids.newId(now)
        // val keyVersion = before?.keyVersion ?: (dao.keyring()?.keyVersion ?: 1)
        val keyVersion = PLAIN // security off: plain JSON
        val json = ModelJson.encodeToString(DiaryPayload.serializer(), payload.copy(words = countWords(payload.body)))
        writer.save(
            entryAdapter, before,
            DiaryEntryEntity(
                // id = rowId, entryDate = date.toStored(), ciphertext = DiaryCrypto.encryptEntry(key, rowId, keyVersion, json),
                id = rowId, entryDate = date.toStored(), ciphertext = json,
                keyVersion = keyVersion, revision = before?.revision ?: 1, conflictOf = before?.conflictOf,
                createdAt = before?.createdAt ?: now, updatedAt = now,
            ),
        )
        rowId
    }

    suspend fun delete(id: String) {
        val before = rows.getDiaryEntry(id) ?: return
        val now = clock.nowMillis()
        writer.save(entryAdapter, before, before.copy(deletedAt = now, updatedAt = now))
    }

    suspend fun restore(id: String) {
        val before = rows.getDiaryEntry(id) ?: return
        writer.save(entryAdapter, before, before.copy(deletedAt = null, updatedAt = clock.nowMillis()))
    }

    suspend fun search(query: String): List<DiaryEntry> {
        // if (session.key.value == null || query.isBlank()) return emptyList()
        if (query.isBlank()) return emptyList()
        return entries.first().filter { it.title.contains(query, true) || it.body.contains(query, true) }
    }

    private fun DiaryEntryEntity.decrypt(key: ByteArray): DiaryEntry? = runCatching {
        // Server-made conflict copies keep the original row's ciphertext (AAD = original id).
        val plain = runCatching { DiaryCrypto.decryptEntry(key, id, keyVersion, ciphertext) }
            .getOrElse { DiaryCrypto.decryptEntry(key, conflictOf ?: throw it, keyVersion, ciphertext) }
        val p = ModelJson.decodeFromString(DiaryPayload.serializer(), plain)
        DiaryEntry(
            id = id, date = entryDate.toDate(), createdAt = Instant.ofEpochMilli(createdAt), updatedAt = Instant.ofEpochMilli(updatedAt),
            title = p.title, body = p.body, font = p.font, fontSize = p.size, lineSpacing = p.spacing, mood = p.mood,
            words = p.words, conflictOf = conflictOf,
        )
    }.getOrNull()

    /** Security-off reader: plain entries only (key_version = 0). */
    private fun DiaryEntryEntity.readOpen(): DiaryEntry? = runCatching {
        if (keyVersion != PLAIN) return null
        val p = ModelJson.decodeFromString(DiaryPayload.serializer(), ciphertext)
        DiaryEntry(
            id = id, date = entryDate.toDate(), createdAt = Instant.ofEpochMilli(createdAt), updatedAt = Instant.ofEpochMilli(updatedAt),
            title = p.title, body = p.body, font = p.font, fontSize = p.size, lineSpacing = p.spacing, mood = p.mood,
            words = p.words, conflictOf = conflictOf,
        )
    }.getOrNull()

    private fun keyringId(userId: String) = UUID.nameUUIDFromBytes("quire-diary-keyring:$userId".toByteArray()).toString()

    companion object {
        /** key_version marking an unencrypted entry (diary security off). */
        const val PLAIN = 0
        fun countWords(text: String) = text.split(Regex("\\s+")).count { it.isNotBlank() }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DiaryCleanupModule {
    @Binds @IntoSet abstract fun cleanup(impl: DiaryCleanup): SessionCleanup
}

class DiaryCleanup @Inject constructor(private val session: DiarySession, private val keys: DeviceKeyStore, private val escrow: DiaryEscrow) : SessionCleanup {
    override suspend fun onSignOut() {
        session.lock()
        keys.clear()
        escrow.clear()
    }
}
