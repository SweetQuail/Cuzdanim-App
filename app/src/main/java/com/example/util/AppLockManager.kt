package com.example.util

import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.AppLockMode
import com.example.data.AppLockTimeout
import java.security.MessageDigest
import java.security.SecureRandom

fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return current as? FragmentActivity
}

object AppLockPreferences {
    private const val PREFS_NAME = "cuzdanim_lock_prefs"
    private const val KEY_MODE = "lock_mode"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_LENGTH = "pin_length"
    private const val KEY_PASS_HASH = "pass_hash"
    private const val KEY_PASS_SALT = "pass_salt"
    private const val KEY_TIMEOUT = "lock_timeout"
    private const val KEY_LAST_BACKGROUND_MS = "last_background_ms"
    private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
    private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms"
    private const val KEY_LOCKOUT_STAGE = "lockout_stage"
    private const val KEY_SEC_QUESTION = "sec_question"
    private const val KEY_SEC_ANSWER_HASH = "sec_answer_hash"
    private const val KEY_SEC_ANSWER_SALT = "sec_answer_salt"
    private const val KEY_AUTO_SUBMIT_PIN = "auto_submit_pin"

    const val MAX_FAILED_ATTEMPTS = 5
    const val FIRST_LOCKOUT_MILLIS = 30_000L
    const val SECOND_LOCKOUT_MILLIS = 5 * 60_000L

    val securityQuestions = listOf(
        "İlkokul öğretmeninizin adı nedir?",
        "İlk evcil hayvanınızın adı nedir?",
        "Doğduğunuz şehir neresidir?",
        "En sevdiğiniz yemek nedir?",
        "Annenizin kızlık soyadı nedir?",
    )

    data class FailedAttemptOutcome(
        val failedAttempts: Int,
        val attemptsRemaining: Int,
        val lockoutDurationMillis: Long,
        val lockoutUntilMillis: Long,
        val lockoutStage: Int,
    )

    fun loadMode(context: Context): AppLockMode {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODE, AppLockMode.NONE.code)
        val parsed = AppLockMode.fromCode(raw)
        if ((parsed == AppLockMode.PIN || parsed == AppLockMode.PIN_AND_BIOMETRIC) && !hasPin(context)) {
            return if (parsed == AppLockMode.PIN_AND_BIOMETRIC && canAuthenticateBiometric(context)) {
                AppLockMode.BIOMETRIC
            } else {
                AppLockMode.NONE
            }
        }
        if ((parsed == AppLockMode.PASSWORD || parsed == AppLockMode.PASSWORD_AND_BIOMETRIC) && !hasPassword(context)) {
            return if (parsed == AppLockMode.PASSWORD_AND_BIOMETRIC && canAuthenticateBiometric(context)) {
                AppLockMode.BIOMETRIC
            } else {
                AppLockMode.NONE
            }
        }
        return parsed
    }

    fun saveMode(context: Context, mode: AppLockMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.code)
            .apply()
    }

    fun hasPin(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
    }

    fun getPinLength(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_PIN_LENGTH, 4).coerceIn(4, 6)
    }

    fun savePin(context: Context, pin: String) {
        require(pin.length in 4..6 && pin.all { it.isDigit() }) { "PIN 4-6 haneli rakam olmalıdır." }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = sha256("$salt:$pin")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putInt(KEY_PIN_LENGTH, pin.length)
            .apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expectedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return MessageDigest.isEqual(
            sha256("$salt:$pin").toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }

    fun hasPassword(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_PASS_HASH, null).isNullOrBlank()
    }

    fun savePassword(context: Context, password: String) {
        require(password.length >= 4) { "Parola en az 4 karakter olmalıdır." }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = sha256("$salt:$password")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PASS_SALT, salt)
            .putString(KEY_PASS_HASH, hash)
            .apply()
    }

    fun verifyPassword(context: Context, password: String): Boolean {
        if (password.isEmpty()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_PASS_SALT, null) ?: return false
        val expectedHash = prefs.getString(KEY_PASS_HASH, null) ?: return false
        return MessageDigest.isEqual(
            sha256("$salt:$password").toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }

    fun hasSecurityQuestion(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_SEC_QUESTION, null).isNullOrBlank() &&
            !prefs.getString(KEY_SEC_ANSWER_HASH, null).isNullOrBlank()
    }

    fun getSecurityQuestion(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SEC_QUESTION, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun saveSecurityQuestion(context: Context, question: String, answer: String) {
        val trimmedQ = question.trim()
        val normalizedA = normalizeAnswer(answer)
        require(trimmedQ.length >= 3) { "Güvenlik sorusu en az 3 karakter olmalıdır." }
        require(normalizedA.length >= 2) { "Güvenlik sorusu cevabı en az 2 karakter olmalıdır." }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = sha256("$salt:$normalizedA")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEC_QUESTION, trimmedQ)
            .putString(KEY_SEC_ANSWER_SALT, salt)
            .putString(KEY_SEC_ANSWER_HASH, hash)
            .apply()
    }

    fun verifySecurityAnswer(context: Context, answer: String): Boolean {
        val normalized = normalizeAnswer(answer)
        if (normalized.isEmpty()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_SEC_ANSWER_SALT, null) ?: return false
        val expectedHash = prefs.getString(KEY_SEC_ANSWER_HASH, null) ?: return false
        return MessageDigest.isEqual(
            sha256("$salt:$normalized").toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }

    private fun normalizeAnswer(raw: String): String =
        raw.trim().lowercase(java.util.Locale("tr", "TR"))

    fun getLockoutUntilMillis(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
    }

    fun getFailedAttempts(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_FAILED_ATTEMPTS, 0)
    }

    fun getLockoutStage(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_LOCKOUT_STAGE, 0)
    }

    fun recordFailedAttempt(context: Context, nowMillis: Long = System.currentTimeMillis()): FailedAttemptOutcome {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextCount = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        val currentStage = prefs.getInt(KEY_LOCKOUT_STAGE, 0)
        return if (nextCount >= MAX_FAILED_ATTEMPTS) {
            val nextStage = if (currentStage == 0) 1 else 2
            val duration = if (currentStage == 0) FIRST_LOCKOUT_MILLIS else SECOND_LOCKOUT_MILLIS
            val until = nowMillis + duration
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_STAGE, nextStage)
                .putLong(KEY_LOCKOUT_UNTIL_MS, until)
                .apply()
            FailedAttemptOutcome(
                failedAttempts = MAX_FAILED_ATTEMPTS,
                attemptsRemaining = 0,
                lockoutDurationMillis = duration,
                lockoutUntilMillis = until,
                lockoutStage = nextStage,
            )
        } else {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, nextCount)
                .apply()
            FailedAttemptOutcome(
                failedAttempts = nextCount,
                attemptsRemaining = MAX_FAILED_ATTEMPTS - nextCount,
                lockoutDurationMillis = 0L,
                lockoutUntilMillis = 0L,
                lockoutStage = currentStage,
            )
        }
    }

    fun resetLockoutState(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_FAILED_ATTEMPTS)
            .remove(KEY_LOCKOUT_UNTIL_MS)
            .remove(KEY_LOCKOUT_STAGE)
            .apply()
    }

    fun loadTimeout(context: Context): AppLockTimeout {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TIMEOUT, AppLockTimeout.IMMEDIATE.code)
        return AppLockTimeout.fromCode(raw)
    }

    fun saveTimeout(context: Context, timeout: AppLockTimeout) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TIMEOUT, timeout.code)
            .apply()
    }

    fun isAutoSubmitPinEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_SUBMIT_PIN, true)
    }

    fun saveAutoSubmitPin(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_SUBMIT_PIN, enabled)
            .apply()
    }

    fun saveLastBackgroundMillis(context: Context, millis: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKGROUND_MS, millis)
            .apply()
    }

    fun getLastBackgroundMillis(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_BACKGROUND_MS, 0L)
    }

    fun clearLastBackgroundMillis(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_BACKGROUND_MS)
            .apply()
    }

    /**
     * Evaluates whether the app should lock when returning to foreground after ON_STOP.
     * - ON_APP_LAUNCH locks only on cold start, never when resuming from background.
     * - IMMEDIATE locks immediately.
     * - Timed options lock only if elapsed time in background >= configured duration.
     */
    fun shouldLockOnResume(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (loadMode(context) == AppLockMode.NONE) return false
        val timeout = loadTimeout(context)
        return when (timeout) {
            AppLockTimeout.ON_APP_LAUNCH -> false
            AppLockTimeout.IMMEDIATE -> true
            else -> {
                val bgAt = getLastBackgroundMillis(context)
                bgAt > 0L && (nowMillis - bgAt) >= timeout.durationMillis
            }
        }
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun canAuthenticateBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun canAuthenticateDeviceOrBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Cüzdanım Kilidi",
        subtitle: String = "Devam etmek için kimliğinizi doğrulayın",
        allowDeviceCredential: Boolean,
        negativeButtonLabel: String = "PIN Kullan",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            },
        )
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (allowDeviceCredential) {
            infoBuilder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            infoBuilder
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
                .setNegativeButtonText(negativeButtonLabel)
        }

        prompt.authenticate(infoBuilder.build())
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
