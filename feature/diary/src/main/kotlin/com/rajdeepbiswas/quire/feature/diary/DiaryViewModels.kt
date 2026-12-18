package com.rajdeepbiswas.quire.feature.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.DiaryLockState
import com.rajdeepbiswas.quire.core.data.repository.DiaryRepository
import com.rajdeepbiswas.quire.core.data.repository.DiaryUnlockResult
import com.rajdeepbiswas.quire.core.data.repository.RecoverResult
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.model.DiaryEntry
import com.rajdeepbiswas.quire.core.model.DiaryPayload
import com.rajdeepbiswas.quire.core.model.UserPreferences
import com.rajdeepbiswas.quire.core.navigation.DiaryEntryKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import javax.crypto.Cipher
import javax.inject.Inject

/** Owner decision 2026-12-08: any passphrase of 6–25 characters; no complexity rules. */
val PASS_RANGE = 6..25

data class DiaryUiState(
    val lock: DiaryLockState? = null,
    val entries: List<DiaryEntry> = emptyList(),
    val month: YearMonth? = null,
    val today: LocalDate = LocalDate.ofEpochDay(0L),
    val busy: Boolean = false,
    val error: String? = null,
    val recoveryKey: String? = null,
    val deviceUnlockAvailable: Boolean = false,
    val deviceUnlockEnabled: Boolean = false,
    val prefs: UserPreferences = UserPreferences(),
    /** Right after setup: offer fingerprint unlock (the simple way back in). */
    val offerFingerprint: Boolean = false,
    /** Unlocked through account recovery: a new passphrase must be chosen. */
    val mustReset: Boolean = false,
    val zone: ZoneId = ZoneId.of("UTC"),
) {
    val months: List<YearMonth> get() = entries.map { YearMonth.from(it.date) }.distinct().sortedDescending()
    val visible: List<DiaryEntry> get() = month?.let { m -> entries.filter { YearMonth.from(it.date) == m } } ?: entries
    val hasToday: Boolean get() = entries.any { it.date == today }
}

@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val diary: DiaryRepository,
    private val prefs: PreferencesRepository,
    private val clock: Clock,
) : ViewModel() {
    private val ui = MutableStateFlow(DiaryUiState())

    val state: StateFlow<DiaryUiState> = combine(diary.lockState, diary.entries, ui, prefs.preferences) { lock, entries, u, p ->
        u.copy(lock = lock, entries = entries.sortedWith(compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.createdAt }), today = clock.today(), prefs = p, zone = clock.zone())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiaryUiState())

    init {
        viewModelScope.launch {
            ui.update { it.copy(deviceUnlockAvailable = diary.canUseDeviceUnlock(), deviceUnlockEnabled = diary.isDeviceUnlockEnabled()) }
            // Security off: no keyring to fetch.
            // if (diary.lockState.first() == DiaryLockState.NotSetUp) diary.refreshKeyring()
        }
    }

    fun setMonth(m: YearMonth?) = ui.update { it.copy(month = m) }
    fun clearError() = ui.update { it.copy(error = null) }

    fun setUp(pass: String, confirm: String) {
        when {
            pass != confirm -> { ui.update { it.copy(error = "Passphrases don't match") }; return }
            pass.length !in PASS_RANGE -> { ui.update { it.copy(error = "Use 6 to 25 characters") }; return }
        }
        busy {
            if (diary.refreshKeyring()) {
                ui.update { it.copy(error = "Your diary was already set up on another device. Unlock it with that passphrase.") }
            } else {
                @Suppress("UNUSED_VARIABLE")
                val key = diary.setUp(pass.toCharArray())
                // Owner decision 2026-12-09: no recovery key screen; forgotten passphrases are reset with the
                // account password instead (DiaryRepository.recoverWithAccount). Kept for reference:
                // ui.update { it.copy(recoveryKey = key) }
                ui.update { it.copy(offerFingerprint = it.deviceUnlockAvailable && !it.deviceUnlockEnabled) }
            }
        }
    }

    fun recoveryAcknowledged() = ui.update { it.copy(recoveryKey = null) }
    fun fingerprintOfferDone() = ui.update { it.copy(offerFingerprint = false) }

    /** Forgot passphrase: confirm the Quire account password → diary opens → choose a new passphrase. */
    fun recoverWithAccount(password: String) = busy {
        when (diary.recoverWithAccount(password.toCharArray())) {
            RecoverResult.Success -> ui.update { it.copy(mustReset = true) }
            RecoverResult.WrongPassword -> ui.update { it.copy(error = "That's not your Quire account password") }
            RecoverResult.NoBackup -> ui.update { it.copy(error = "No recovery backup yet for this diary. Unlock it once with your passphrase or fingerprint to create one.") }
            RecoverResult.Failed -> ui.update { it.copy(error = "Couldn't reach Quire. Check your internet and try again.") }
        }
    }

    fun resetPassphrase(pass: String, confirm: String) = changePassphrase(pass, confirm) { ui.update { it.copy(mustReset = false) } }

    fun unlock(pass: String) = busy {
        if (diary.unlockWithPassphrase(pass.toCharArray()) != DiaryUnlockResult.Success) ui.update { it.copy(error = "That passphrase didn't work") }
    }

    fun unlockWithRecovery(key: String) = busy {
        if (diary.unlockWithRecoveryKey(key) != DiaryUnlockResult.Success) ui.update { it.copy(error = "That recovery key didn't work") }
    }

    suspend fun unlockCipher(): Cipher? = diary.unlockCipher()
    fun completeDeviceUnlock(cipher: Cipher) = busy { diary.completeDeviceUnlock(cipher) }

    fun enableCipher(): Cipher? = diary.enableCipher()
    fun completeEnable(cipher: Cipher) = busy {
        diary.completeEnable(cipher)
        ui.update { it.copy(deviceUnlockEnabled = true) }
    }
    fun disableDeviceUnlock() = busy {
        diary.disableDeviceUnlock()
        ui.update { it.copy(deviceUnlockEnabled = false) }
    }

    fun changePassphrase(pass: String, confirm: String, onDone: () -> Unit) {
        if (pass != confirm) { ui.update { it.copy(error = "Passphrases don't match") }; return }
        if (pass.length !in PASS_RANGE) { ui.update { it.copy(error = "Use 6 to 25 characters") }; return }
        busy { diary.changePassphrase(pass.toCharArray()); onDone() }
    }

    fun regenerateRecovery() = busy { ui.update { it.copy(recoveryKey = null) }; val k = diary.regenerateRecoveryKey(); ui.update { it.copy(recoveryKey = k) } }
    fun setLockSeconds(s: Int) = viewModelScope.launch { prefs.setDiaryLockSeconds(s) }
    fun lock() = diary.lock()

    private fun busy(block: suspend () -> Unit) {
        ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                ui.update { it.copy(error = e.message ?: "Something went wrong") }
            } finally {
                ui.update { it.copy(busy = false) }
            }
        }
    }
}

data class DiaryEntryUiState(
    val loading: Boolean = true,
    val locked: Boolean = false,
    val id: String? = null,
    val date: LocalDate = LocalDate.ofEpochDay(0L),
    val payload: DiaryPayload = DiaryPayload(),
    val editing: Boolean = true,
    val conflict: Boolean = false,
    val prevId: String? = null,
    val nextId: String? = null,
    val saved: Boolean = true,
    val closed: Boolean = false,
    val today: LocalDate = LocalDate.ofEpochDay(0L),
    val nowTime: LocalTime = LocalTime.NOON,
)

@HiltViewModel(assistedFactory = DiaryEntryViewModel.Factory::class)
class DiaryEntryViewModel @AssistedInject constructor(
    @Assisted private val key: DiaryEntryKey,
    private val diary: DiaryRepository,
    private val prefs: PreferencesRepository,
    private val clock: Clock,
    @com.rajdeepbiswas.quire.core.common.ApplicationScope private val appScope: kotlinx.coroutines.CoroutineScope,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(key: DiaryEntryKey): DiaryEntryViewModel
    }

    private val _state = MutableStateFlow(DiaryEntryUiState())
    val state: StateFlow<DiaryEntryUiState> = _state.asStateFlow()
    private val saveMutex = Mutex()
    @Volatile private var deleted = false

    init {
        viewModelScope.launch {
            if (diary.lockState.first() != DiaryLockState.Unlocked) {
                _state.value = DiaryEntryUiState(loading = false, locked = true, today = clock.today(), nowTime = clock.localNow().toLocalTime())
                return@launch
            }
            load(key.id, key.edit)
        }
        viewModelScope.launch {
            diary.lockState.collect { if (it == DiaryLockState.Locked) _state.update { s -> s.copy(locked = true) } }
        }
    }

    private suspend fun load(id: String?, edit: Boolean) {
        val p = prefs.preferences.first()
        val entry = id?.let { diary.get(it) }
        val all = diary.entries.first().sortedWith(compareBy<DiaryEntry> { it.date }.thenBy { it.createdAt })
        val i = all.indexOfFirst { it.id == entry?.id }
        val today = clock.today()
        _state.value = DiaryEntryUiState(
            loading = false,
            id = entry?.id,
            date = entry?.date ?: key.epochDay?.let(LocalDate::ofEpochDay) ?: today,
            payload = entry?.let { DiaryPayload(1, it.title, it.body, it.font, it.fontSize, it.lineSpacing, it.mood, it.words) }
                ?: DiaryPayload(font = p.diaryFont, size = p.diaryFontSize, spacing = p.diaryLineSpacing),
            editing = edit || entry == null,
            conflict = entry?.conflictOf != null,
            prevId = all.getOrNull(i - 1)?.id?.takeIf { i > 0 },
            nextId = all.getOrNull(i + 1)?.id?.takeIf { i >= 0 },
            today = today,
            nowTime = clock.localNow().toLocalTime(),
        )
    }

    fun open(id: String) = viewModelScope.launch { flush(); load(id, false) }
    fun edit() = _state.update { it.copy(editing = true) }
    fun update(change: (DiaryPayload) -> DiaryPayload) = _state.update { it.copy(payload = change(it.payload), saved = false) }
    fun setDate(date: LocalDate) = _state.update { it.copy(date = date, saved = false) }
    fun setDefaultStyle() = viewModelScope.launch { _state.value.payload.let { prefs.setDiaryStyle(it.font, it.size, it.spacing) } }

    fun done() = viewModelScope.launch {
        flush()
        _state.update { it.copy(editing = false) }
        if (_state.value.id == null) _state.update { it.copy(closed = true) }
    }

    fun delete() {
        deleted = true
        val existingId = _state.value.id
        _state.update { it.copy(closed = true, saved = true) }
        if (existingId != null) {
            appScope.launch { diary.delete(existingId) }
        }
    }

    private suspend fun flush() = saveMutex.withLock {
        if (deleted) return@withLock
        val s = _state.value
        if (s.saved || s.locked) return@withLock
        if (s.id == null && s.payload.body.isBlank() && s.payload.title.isBlank()) return@withLock
        val id = diary.save(s.id, s.date, s.payload)
        _state.update { it.copy(id = id, saved = true) }
    }

    fun saveNow() {
        appScope.launch { runCatching { flush() } }
    }

    override fun onCleared() {
        if (deleted) return
        // Leaving the screen mid-edit still saves (while the diary is unlocked).
        appScope.launch { runCatching { flush() } }
    }
}
