package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.verifyGoogleAccountForLockReset
import com.example.data.AppLockMode
import com.example.ui.theme.LedgerTheme
import com.example.util.AppLockPreferences
import com.example.util.findFragmentActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AppLockScreen(
    mode: AppLockMode,
    signedInEmail: String? = null,
    onSuppressAutoLock: () -> Unit = {},
    onLockUpdated: (AppLockMode) -> Unit = {},
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val hasPin = remember(mode) { AppLockPreferences.hasPin(context) }
    val hasPassword = remember(mode) { AppLockPreferences.hasPassword(context) }
    val pinLength = remember(mode) { AppLockPreferences.getPinLength(context) }
    val autoSubmitPin = remember(mode) { AppLockPreferences.isAutoSubmitPinEnabled(context) }
    val scope = rememberCoroutineScope()
    val shakeOffset = remember { Animatable(0f) }

    val showPinPad = (mode == AppLockMode.PIN || mode == AppLockMode.PIN_AND_BIOMETRIC) && hasPin
    val showPasswordInput = (mode == AppLockMode.PASSWORD || mode == AppLockMode.PASSWORD_AND_BIOMETRIC) && hasPassword
    val showBiometric = mode == AppLockMode.BIOMETRIC ||
        mode == AppLockMode.PIN_AND_BIOMETRIC ||
        mode == AppLockMode.PASSWORD_AND_BIOMETRIC

    var pinDigits by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutUntilMillis by remember {
        mutableLongStateOf(AppLockPreferences.getLockoutUntilMillis(context))
    }
    var remainingSeconds by remember {
        val rem = ((AppLockPreferences.getLockoutUntilMillis(context) - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        mutableLongStateOf(rem)
    }
    var showForgotDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutUntilMillis) {
        while (true) {
            val diffMs = lockoutUntilMillis - System.currentTimeMillis()
            if (diffMs <= 0L) {
                remainingSeconds = 0L
                break
            }
            remainingSeconds = ((diffMs + 999L) / 1000L).coerceAtLeast(1L)
            delay(500L)
        }
    }

    val isLockedOut = remainingSeconds > 0L

    val triggerBiometric: () -> Unit = {
        if (activity != null) {
            AppLockPreferences.launchBiometricPrompt(
                activity = activity,
                allowDeviceCredential = mode == AppLockMode.BIOMETRIC || (!hasPin && !hasPassword),
                negativeButtonLabel = if (showPasswordInput) "Parola Kullan" else "PIN Kullan",
                onSuccess = {
                    AppLockPreferences.resetLockoutState(context)
                    onUnlocked()
                },
                onError = { msg -> errorMessage = msg },
            )
        }
    }

    LaunchedEffect(mode, activity) {
        if (showBiometric && activity != null && AppLockPreferences.canAuthenticateBiometric(context)) {
            triggerBiometric()
        }
    }

    val handleFailedCredential: (isPassword: Boolean) -> Unit = { isPassword ->
        scope.launch {
            val offsets = listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)
            offsets.forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 42))
            }
        }
        val outcome = AppLockPreferences.recordFailedAttempt(context)
        if (outcome.lockoutUntilMillis > 0L) {
            lockoutUntilMillis = outcome.lockoutUntilMillis
            val label = if (outcome.lockoutDurationMillis >= AppLockPreferences.SECOND_LOCKOUT_MILLIS) {
                "5 dakika"
            } else {
                "30 saniye"
            }
            errorMessage = "5 kez hatalı deneme yaptınız. Kilit $label süreyle engellendi."
        } else {
            val typeLabel = if (isPassword) "Parola" else "PIN kodu"
            errorMessage = "$typeLabel hatalı. Kalan deneme: ${outcome.attemptsRemaining}"
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                }

                Text(
                    text = "Cüzdanım Kilitli",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = when {
                        showPasswordInput -> "Devam etmek için parolanızı girin"
                        showPinPad -> "Devam etmek için PIN kodunuzu girin"
                        else -> "Devam etmek için kimliğinizi doğrulayın"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (isLockedOut) {
                    val mins = remainingSeconds / 60L
                    val secs = remainingSeconds % 60L
                    val countdownText = String.format(java.util.Locale("tr", "TR"), "%02d:%02d", mins, secs)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LedgerTheme.extended.expenseContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("applock_lockout_banner"),
                    ) {
                        Text(
                            text = "Çok fazla hatalı deneme. Lütfen $countdownText sonra tekrar deneyin.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = LedgerTheme.extended.onExpenseContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }

                if (showPasswordInput) {
                    val verifyAndUnlockPassword = {
                        if (!isLockedOut) {
                            if (AppLockPreferences.verifyPassword(context, passwordInput)) {
                                errorMessage = null
                                AppLockPreferences.resetLockoutState(context)
                                onUnlocked()
                            } else {
                                passwordInput = ""
                                handleFailedCredential(true)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            if (!isLockedOut) {
                                passwordInput = it
                                errorMessage = null
                            }
                        },
                        enabled = !isLockedOut,
                        label = { Text("Parola") },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                enabled = !isLockedOut,
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "Parolayı gizle" else "Parolayı göster",
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { verifyAndUnlockPassword() }),
                        isError = errorMessage != null && !isLockedOut,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                            .testTag("applock_password_input"),
                    )

                    if (!errorMessage.isNullOrBlank() && !isLockedOut) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerTheme.extended.expense,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Button(
                        onClick = verifyAndUnlockPassword,
                        enabled = !isLockedOut && passwordInput.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("applock_password_confirm"),
                    ) {
                        Text("Kilidi Aç", fontWeight = FontWeight.Bold)
                    }
                } else if (showPinPad) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                            .padding(vertical = 8.dp)
                            .testTag("applock_pin_dots_$pinLength"),
                    ) {
                        repeat(pinLength) { idx ->
                            val filled = idx < pinDigits.length
                            val dotSize by animateDpAsState(
                                targetValue = if (filled) 17.dp else 13.dp,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                                label = "pin_dot_size_$idx",
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                animationSpec = tween(durationMillis = 150),
                                label = "pin_dot_color_$idx",
                            )
                            val dotBorder by animateColorAsState(
                                targetValue = if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                animationSpec = tween(durationMillis = 150),
                                label = "pin_dot_border_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(1.dp, dotBorder, CircleShape)
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank() && !isLockedOut) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerTheme.extended.expense,
                            textAlign = TextAlign.Center,
                        )
                    } else if (!autoSubmitPin && !isLockedOut && pinDigits.length == pinLength) {
                        Text(
                            text = "Giriş için onay (✓) tuşuna basın",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }

                    val onAppendDigit: (String) -> Unit = { digit ->
                        if (!isLockedOut && pinDigits.length < pinLength) {
                            val next = pinDigits + digit
                            pinDigits = next
                            errorMessage = null
                            if (autoSubmitPin && next.length == pinLength) {
                                if (AppLockPreferences.verifyPin(context, next)) {
                                    AppLockPreferences.resetLockoutState(context)
                                    onUnlocked()
                                } else {
                                    pinDigits = ""
                                    handleFailedCredential(false)
                                }
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                row.forEach { d ->
                                    PinPadButton(
                                        label = d,
                                        enabled = !isLockedOut,
                                        onClick = { onAppendDigit(d) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("applock_pin_$d"),
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                onClick = {
                                    if (!isLockedOut && pinDigits.isNotEmpty()) {
                                        pinDigits = pinDigits.dropLast(1)
                                        errorMessage = null
                                    }
                                },
                                enabled = !isLockedOut,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("applock_pin_backspace"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = "Sil",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            PinPadButton(
                                label = "0",
                                enabled = !isLockedOut,
                                onClick = { onAppendDigit("0") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("applock_pin_0"),
                            )
                            Surface(
                                onClick = {
                                    if (!isLockedOut) {
                                        if (pinDigits.length == pinLength && AppLockPreferences.verifyPin(context, pinDigits)) {
                                            AppLockPreferences.resetLockoutState(context)
                                            onUnlocked()
                                        } else {
                                            pinDigits = ""
                                            handleFailedCredential(false)
                                        }
                                    }
                                },
                                enabled = !isLockedOut,
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLockedOut) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("applock_pin_confirm"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Kilidi Aç",
                                        tint = if (isLockedOut) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                    )
                                }
                            }
                        }
                    }
                } else if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerTheme.extended.expense,
                        textAlign = TextAlign.Center,
                    )
                }

                if (showBiometric) {
                    if (showPinPad || showPasswordInput) {
                        OutlinedButton(
                            onClick = triggerBiometric,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("applock_biometric_button"),
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Biyometrik ile Aç")
                        }
                    } else {
                        Button(
                            onClick = triggerBiometric,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("applock_biometric_button"),
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Parmak İzi / Yüz ile Aç")
                        }
                    }
                }

                if (showPinPad || showPasswordInput) {
                    TextButton(
                        onClick = { showForgotDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("applock_forgot_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Şifremi Unuttum")
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        ForgotLockDialog(
            mode = mode,
            signedInEmail = signedInEmail,
            onSuppressAutoLock = onSuppressAutoLock,
            onResetCompleted = { updatedMode ->
                showForgotDialog = false
                AppLockPreferences.resetLockoutState(context)
                onLockUpdated(updatedMode)
                onUnlocked()
            },
            onDismiss = { showForgotDialog = false },
        )
    }
}

private enum class RecoveryStep {
    CHOOSE_METHOD,
    ANSWER_QUESTION,
    SET_NEW_CREDENTIAL,
}

@Composable
private fun ForgotLockDialog(
    mode: AppLockMode,
    signedInEmail: String?,
    onSuppressAutoLock: () -> Unit,
    onResetCompleted: (AppLockMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val savedQuestion = remember { AppLockPreferences.getSecurityQuestion(context) }
    val hasQuestion = savedQuestion != null
    val hasGoogle = !signedInEmail.isNullOrBlank()
    val isPasswordMode = mode == AppLockMode.PASSWORD || mode == AppLockMode.PASSWORD_AND_BIOMETRIC

    var step by remember { mutableStateOf(RecoveryStep.CHOOSE_METHOD) }
    var isVerifyingGoogle by remember { mutableStateOf(false) }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    var answerInput by remember { mutableStateOf("") }

    var newCredential by remember { mutableStateOf("") }
    var confirmCredential by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (step) {
                    RecoveryStep.CHOOSE_METHOD -> "Şifre Sıfırlama"
                    RecoveryStep.ANSWER_QUESTION -> "Güvenlik Sorusu"
                    RecoveryStep.SET_NEW_CREDENTIAL -> if (isPasswordMode) "Yeni Parola Belirle" else "Yeni PIN Belirle"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (step) {
                    RecoveryStep.CHOOSE_METHOD -> {
                        Text(
                            text = "Kilidinizi sıfırlamak için aşağıdaki doğrulama yöntemlerinden birini seçin.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Button(
                            onClick = {
                                if (!isVerifyingGoogle) {
                                    isVerifyingGoogle = true
                                    recoveryError = null
                                    onSuppressAutoLock()
                                    verifyGoogleAccountForLockReset(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onVerified = {
                                            isVerifyingGoogle = false
                                            recoveryError = null
                                            step = RecoveryStep.SET_NEW_CREDENTIAL
                                        },
                                        onError = { msg ->
                                            isVerifyingGoogle = false
                                            recoveryError = msg
                                        },
                                        onCancelled = {
                                            isVerifyingGoogle = false
                                        },
                                    )
                                }
                            },
                            enabled = hasGoogle && !isVerifyingGoogle,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("forgot_google_verify_button"),
                        ) {
                            if (isVerifyingGoogle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Doğrulanıyor...")
                            } else {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (hasGoogle) "Google Hesabı ile Doğrula"
                                    else "Google Hesabı Bağlı Değil"
                                )
                            }
                        }

                        if (hasGoogle) {
                            Text(
                                text = "Bağlı hesap: $signedInEmail (Google kimlik/şifre doğrulaması sistem üzerinden açılır.)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                recoveryError = null
                                step = RecoveryStep.ANSWER_QUESTION
                            },
                            enabled = hasQuestion && !isVerifyingGoogle,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("forgot_security_question_button"),
                        ) {
                            Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (hasQuestion) "Güvenlik Sorusu ile Sıfırla"
                                else "Güvenlik Sorusu Ayarlanmamış"
                            )
                        }
                    }

                    RecoveryStep.ANSWER_QUESTION -> {
                        Text(
                            text = savedQuestion.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = {
                                answerInput = it.take(80)
                                recoveryError = null
                            },
                            label = { Text("Cevabınız") },
                            singleLine = true,
                            isError = recoveryError != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_security_answer_input"),
                        )
                    }

                    RecoveryStep.SET_NEW_CREDENTIAL -> {
                        Text(
                            text = if (isPasswordMode) {
                                "Doğrulama tamamlandı. Yeni parolanızı belirleyin."
                            } else {
                                "Doğrulama tamamlandı. 4-6 haneli yeni PIN kodunuzu belirleyin."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = newCredential,
                            onValueChange = { raw ->
                                newCredential = if (isPasswordMode) {
                                    raw
                                } else {
                                    raw.filter { it.isDigit() }.take(6)
                                }
                                recoveryError = null
                            },
                            label = { Text(if (isPasswordMode) "Yeni Parola" else "Yeni PIN Kodu") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (isPasswordMode) KeyboardType.Password else KeyboardType.NumberPassword,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_new_credential_input"),
                        )
                        OutlinedTextField(
                            value = confirmCredential,
                            onValueChange = { raw ->
                                confirmCredential = if (isPasswordMode) {
                                    raw
                                } else {
                                    raw.filter { it.isDigit() }.take(6)
                                }
                                recoveryError = null
                            },
                            label = { Text(if (isPasswordMode) "Yeni Parola Tekrar" else "Yeni PIN Tekrar") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (isPasswordMode) KeyboardType.Password else KeyboardType.NumberPassword,
                            ),
                            isError = recoveryError != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_confirm_credential_input"),
                        )
                        TextButton(
                            onClick = {
                                AppLockPreferences.saveMode(context, AppLockMode.NONE)
                                onResetCompleted(AppLockMode.NONE)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("forgot_disable_lock_button"),
                        ) {
                            Text(
                                text = "Uygulama Kilidini Kaldır",
                                color = LedgerTheme.extended.expense,
                            )
                        }
                    }
                }

                if (!recoveryError.isNullOrBlank()) {
                    Text(
                        text = recoveryError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerTheme.extended.expense,
                    )
                }
            }
        },
        confirmButton = {
            when (step) {
                RecoveryStep.CHOOSE_METHOD -> Unit
                RecoveryStep.ANSWER_QUESTION -> {
                    Button(
                        onClick = {
                            if (AppLockPreferences.verifySecurityAnswer(context, answerInput)) {
                                recoveryError = null
                                step = RecoveryStep.SET_NEW_CREDENTIAL
                            } else {
                                recoveryError = "Güvenlik sorusu cevabı hatalı."
                            }
                        },
                        enabled = answerInput.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forgot_verify_answer_button"),
                    ) {
                        Text("Doğrula")
                    }
                }
                RecoveryStep.SET_NEW_CREDENTIAL -> {
                    Button(
                        onClick = {
                            if (isPasswordMode) {
                                if (newCredential.length < 4) {
                                    recoveryError = "Parola en az 4 karakter olmalıdır."
                                    return@Button
                                }
                                if (newCredential != confirmCredential) {
                                    recoveryError = "Girilen parolalar eşleşmiyor."
                                    return@Button
                                }
                                AppLockPreferences.savePassword(context, newCredential)
                            } else {
                                if (newCredential.length !in 4..6 || !newCredential.all { it.isDigit() }) {
                                    recoveryError = "PIN 4 ile 6 haneli rakam olmalıdır."
                                    return@Button
                                }
                                if (newCredential != confirmCredential) {
                                    recoveryError = "Girilen PIN kodları eşleşmiyor."
                                    return@Button
                                }
                                AppLockPreferences.savePin(context, newCredential)
                            }
                            onResetCompleted(mode)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forgot_save_new_credential_button"),
                    ) {
                        Text("Kaydet ve Aç")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (step == RecoveryStep.ANSWER_QUESTION) {
                        recoveryError = null
                        step = RecoveryStep.CHOOSE_METHOD
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (step == RecoveryStep.ANSWER_QUESTION) "Geri" else "Kapat")
            }
        },
    )
}

@Composable
private fun PinPadButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .height(54.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
