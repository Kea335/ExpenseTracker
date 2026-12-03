package com.example.expensetracker.data.security

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class RelockAfter(val title: String, val millis: Long) {
    IMMEDIATELY("Dərhal", 0L),
    ONE_MINUTE("1 dəqiqə", 60_000L),
    FIVE_MINUTES("5 dəqiqə", 5 * 60_000L)
}

data class LockState(
    val enabled: Boolean = false,
    val locked: Boolean = false,
    val biometricEnabled: Boolean = false,
    val relockAfter: RelockAfter = RelockAfter.ONE_MINUTE,
    val failedAttempts: Int = 0,
    /** Wall-clock time until which PIN entry is blocked; 0 = not blocked. */
    val lockoutUntil: Long = 0L
)

sealed interface PinCheck {
    data object Correct : PinCheck
    data class Wrong(val attemptsLeft: Int) : PinCheck
    data class LockedOut(val untilMillis: Long) : PinCheck
}

/**
 * App-wide lock state. A singleton, so rotating the screen does not lock the app again
 * (the old lock lived in the activity's composition and asked for the PIN after every
 * rotation), while leaving the app for longer than [RelockAfter] does.
 */
@Singleton
class AppLock @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences("zenith_security", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var backgroundedAt: Long? = null

    private val _state = MutableStateFlow(load())
    val state: StateFlow<LockState> = _state.asStateFlow()

    private fun load(): LockState {
        val enabled = prefs.contains(KEY_HASH) && prefs.contains(KEY_SALT)
        return LockState(
            enabled = enabled,
            locked = enabled,
            biometricEnabled = enabled && prefs.getBoolean(KEY_BIOMETRIC, false),
            relockAfter = runCatching { RelockAfter.valueOf(prefs.getString(KEY_RELOCK, null)!!) }
                .getOrDefault(RelockAfter.ONE_MINUTE),
            failedAttempts = prefs.getInt(KEY_FAILURES, 0),
            lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        )
    }

    // ---------- Lifecycle ----------

    fun onAppBackgrounded(now: Long = SystemClock.elapsedRealtime()) {
        if (_state.value.enabled) backgroundedAt = now
    }

    fun onAppForegrounded(now: Long = SystemClock.elapsedRealtime()) {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        val current = _state.value
        if (current.enabled && now - since >= current.relockAfter.millis) {
            _state.update { it.copy(locked = true) }
        }
    }

    // ---------- Unlocking ----------

    /** Checks a PIN without changing the locked flag (also used to confirm changes in settings). */
    suspend fun checkPin(pin: String): PinCheck = mutex.withLock {
        withContext(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val current = _state.value
            val until = effectiveLockout(current.lockoutUntil, current.failedAttempts, now)
            val salt = prefs.getString(KEY_SALT, null)?.let(::decode)
            val hash = prefs.getString(KEY_HASH, null)?.let(::decode)
            val iterations = prefs.getInt(KEY_ITERATIONS, PinHasher.ITERATIONS)
            when {
                until > now -> PinCheck.LockedOut(until)
                salt == null || hash == null -> PinCheck.Correct // no PIN configured
                PinHasher.matches(pin, salt, iterations, hash) -> {
                    saveFailures(0, 0L)
                    PinCheck.Correct
                }
                else -> {
                    val failures = current.failedAttempts + 1
                    val lockout = PinRules.lockoutMillis(failures)
                    val newUntil = if (lockout > 0) now + lockout else 0L
                    saveFailures(failures, newUntil)
                    if (newUntil > 0) PinCheck.LockedOut(newUntil) else PinCheck.Wrong(PinRules.FREE_ATTEMPTS - failures)
                }
            }
        }
    }

    suspend fun unlockWithPin(pin: String): PinCheck {
        val result = checkPin(pin)
        if (result == PinCheck.Correct) _state.update { it.copy(locked = false) }
        return result
    }

    fun unlockWithBiometric() {
        saveFailures(0, 0L)
        _state.update { it.copy(locked = false) }
    }

    // ---------- Configuration ----------

    suspend fun setPin(pin: String) {
        require(PinRules.isWellFormed(pin))
        val salt = PinHasher.newSalt()
        val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin, salt) }
        prefs.edit()
            .putString(KEY_SALT, encode(salt))
            .putString(KEY_HASH, encode(hash))
            .putInt(KEY_ITERATIONS, PinHasher.ITERATIONS)
            .putInt(KEY_FAILURES, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        _state.update { it.copy(enabled = true, locked = false, failedAttempts = 0, lockoutUntil = 0L) }
    }

    fun disable() {
        prefs.edit()
            .remove(KEY_SALT).remove(KEY_HASH).remove(KEY_ITERATIONS)
            .remove(KEY_BIOMETRIC).remove(KEY_FAILURES).remove(KEY_LOCKOUT_UNTIL)
            .apply()
        backgroundedAt = null
        _state.update { LockState(relockAfter = it.relockAfter) }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
        _state.update { it.copy(biometricEnabled = enabled && it.enabled) }
    }

    fun setRelockAfter(value: RelockAfter) {
        prefs.edit().putString(KEY_RELOCK, value.name).apply()
        _state.update { it.copy(relockAfter = value) }
    }

    private fun saveFailures(failures: Int, lockoutUntil: Long) {
        prefs.edit().putInt(KEY_FAILURES, failures).putLong(KEY_LOCKOUT_UNTIL, lockoutUntil).apply()
        _state.update { it.copy(failedAttempts = failures, lockoutUntil = lockoutUntil) }
    }

    /** A lockout further away than the policy allows means the clock was moved back: cap it. */
    private fun effectiveLockout(until: Long, failures: Int, now: Long): Long {
        if (until <= now) return 0L
        val longest = PinRules.lockoutMillis(maxOf(failures, PinRules.FREE_ATTEMPTS))
        return minOf(until, now + longest)
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    private companion object {
        const val KEY_SALT = "pin_salt"
        const val KEY_HASH = "pin_hash"
        const val KEY_ITERATIONS = "pin_iterations"
        const val KEY_BIOMETRIC = "biometric_enabled"
        const val KEY_RELOCK = "relock_after"
        const val KEY_FAILURES = "failed_attempts"
        const val KEY_LOCKOUT_UNTIL = "lockout_until"
    }
}
