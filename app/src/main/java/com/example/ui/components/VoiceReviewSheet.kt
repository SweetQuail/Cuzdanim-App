package com.example.ui.components

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.LedgerDefaults
import com.example.data.PaymentMethod
import com.example.data.TransactionType
import com.example.data.VoiceDraftTransaction
import com.example.ui.VoiceSheetUiState
import com.example.ui.theme.LedgerTheme
import com.example.util.CalculatorEvaluator
import com.example.util.VoiceAudioRecorder
import com.example.util.detectDeviceLabel
import com.example.util.formatDateTime
import com.example.util.formatSignedAmount
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceReviewSheet(
    uiState: VoiceSheetUiState,
    expenseCategories: List<CategoryOption>,
    incomeCategories: List<CategoryOption>,
    accounts: List<AccountRecord>,
    onStartRecording: () -> Unit,
    onRecordingCancelled: () -> Unit,
    onStopAndAnalyzeAudio: (ByteArray) -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onUpdateDraft: (VoiceDraftTransaction) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onConfirmSaveAll: (deviceLabel: String) -> Unit,
    onLaunchExternalIntent: () -> Unit,
    onConfirmDiscard: () -> Unit,
) {
    val context = LocalContext.current
    val extended = LedgerTheme.extended
    val recorder = remember(context) { VoiceAudioRecorder(context) }

    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var followUpText by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancelRecording()
        }
    }

    LaunchedEffect(uiState.isRecording) {
        if (uiState.isRecording) {
            elapsedSeconds = 0
            while (true) {
                delay(1_000L)
                elapsedSeconds += 1
            }
        }
    }

    LaunchedEffect(uiState.drafts.size) {
        if (uiState.drafts.isEmpty()) {
            selectedTabIndex = 0
        } else if (selectedTabIndex >= uiState.drafts.size) {
            selectedTabIndex = uiState.drafts.lastIndex
        }
    }

    val beginRecording = {
        recorder.startRecording().fold(
            onSuccess = { onStartRecording() },
            onFailure = { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Mikrofon başlatılamadı.",
                    Toast.LENGTH_LONG,
                ).show()
            },
        )
    }

    val finishRecording = {
        recorder.stopAndReadBytes().fold(
            onSuccess = { bytes ->
                onStopAndAnalyzeAudio(bytes)
            },
            onFailure = { err ->
                recorder.cancelRecording()
                onRecordingCancelled()
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Ses kaydı okunamadı.",
                    Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            beginRecording()
        } else {
            Toast.makeText(
                context,
                "Sesli kayıt için mikrofon izni gereklidir.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    val requestOrStartRecording: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            beginRecording()
        } else {
            onLaunchExternalIntent()
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(uiState.isOpen, uiState.startRecordingImmediately) {
        if (uiState.isOpen && uiState.startRecordingImmediately && !uiState.isRecording && !uiState.isAnalyzing) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                beginRecording()
            } else {
                onLaunchExternalIntent()
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val attemptExit: () -> Unit = {
        if (uiState.drafts.isNotEmpty() && !uiState.isSavingDrafts) {
            showExitConfirmDialog = true
        } else {
            recorder.cancelRecording()
            onConfirmDiscard()
        }
    }

    BackHandler(enabled = uiState.isOpen) {
        attemptExit()
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden && uiState.drafts.isNotEmpty() && !uiState.isSavingDrafts) {
                showExitConfirmDialog = true
                false
            } else {
                true
            }
        },
    )

    ModalBottomSheet(
        onDismissRequest = attemptExit,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.voice_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = attemptExit,
                    modifier = Modifier.testTag("voice_sheet_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            // Voice Capture & Follow-up Command Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (uiState.isRecording) extended.expense.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(20.dp),
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            onClick = {
                                if (!uiState.isAnalyzing && !uiState.isSavingDrafts) {
                                    if (uiState.isRecording) finishRecording()
                                    else requestOrStartRecording()
                                }
                            },
                            shape = CircleShape,
                            color = if (uiState.isRecording) extended.expense else MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("voice_record_toggle_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (uiState.isAnalyzing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (uiState.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                        contentDescription = if (uiState.isRecording) "Kaydı Durdur" else "Mikrofonla Söyle",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            val timerLabel = String.format(
                                Locale.US,
                                "%02d:%02d",
                                elapsedSeconds / 60,
                                elapsedSeconds % 60,
                            )
                            Text(
                                text = when {
                                    uiState.isRecording -> "Dinleniyor… ($timerLabel)"
                                    uiState.isAnalyzing -> "Yapay zeka kayıtları hazırlıyor…"
                                    uiState.drafts.isEmpty() -> "Mikrofona dokunup harcama veya gelirlerinizi söyleyin"
                                    else -> "Düzenleme yapmak veya yeni işlem eklemek için tekrar konuşun"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.isRecording) extended.expense else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.isRecording) {
                                    "Bitirdiğinizde durdurma tuşuna basın."
                                } else {
                                    "Birden fazla gelir, gider veya transferi tek seferde söyleyebilirsiniz."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Text command input so user can also type adjustments or answer AI questions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = followUpText,
                            onValueChange = { followUpText = it },
                            placeholder = {
                                Text(
                                    if (uiState.drafts.isEmpty()) "Veya yazarak anlatın…"
                                    else "Düzenleme talimatı veya eksik bilgi yazın…"
                                )
                            },
                            singleLine = true,
                            enabled = !uiState.isRecording && !uiState.isAnalyzing && !uiState.isSavingDrafts,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_text_command_input"),
                        )
                        Surface(
                            onClick = {
                                val cmd = followUpText.trim()
                                if (cmd.isNotEmpty() && !uiState.isRecording && !uiState.isAnalyzing) {
                                    followUpText = ""
                                    onSubmitTextCommand(cmd)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("voice_text_command_send"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Gönder",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.expenseContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = extended.expense,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onExpenseContainer,
                        )
                    }
                }
            }

            // Assistant summary & clarifying questions
            if (!uiState.assistantMessage.isNullOrBlank() || uiState.missingInfoQuestions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (uiState.missingInfoQuestions.isNotEmpty()) {
                        extended.goldContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!uiState.assistantMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.assistantMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (uiState.missingInfoQuestions.isNotEmpty()) {
                            Text(
                                text = "Eksik veya netleştirilmesi gereken detaylar:",
                                style = MaterialTheme.typography.labelLarge,
                                color = extended.onGoldContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            uiState.missingInfoQuestions.forEach { q ->
                                Text(
                                    text = "• $q",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.onGoldContainer,
                                )
                            }
                        }
                    }
                }
            }

            // Draft Tabs + Active Draft Detail Card
            if (uiState.drafts.isNotEmpty()) {
                val safeIndex = selectedTabIndex.coerceIn(0, uiState.drafts.lastIndex)
                val activeDraft = uiState.drafts[safeIndex]

                Text(
                    text = "Oluşturulan Kayıtlar (${uiState.drafts.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Separate tab for every parsed transaction (switching tabs NEVER prompts exit warning)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.drafts.forEachIndexed { idx, draft ->
                        val isSelected = idx == safeIndex
                        val pillColor = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            draft.needsClarification -> extended.goldContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val contentColor = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            draft.needsClarification -> extended.onGoldContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val title = draft.merchant.ifBlank { draft.category }.take(16)
                        val amountBadge = if (draft.amount > 0.0) {
                            formatSignedAmount(draft.amount, draft.parsedTypeForDisplay(), draft.currency)
                        } else {
                            "Tutar?"
                        }
                        Surface(
                            onClick = { selectedTabIndex = idx },
                            shape = RoundedCornerShape(14.dp),
                            color = pillColor,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("voice_draft_tab_$idx"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}. $title ($amountBadge)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (draft.needsClarification) {
                                    Text(
                                        text = "!",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color.White else extended.expense,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }
                }

                VoiceDraftDetailEditor(
                    draft = activeDraft,
                    index = safeIndex,
                    expenseCategories = expenseCategories,
                    incomeCategories = incomeCategories,
                    accounts = accounts,
                    onUpdate = onUpdateDraft,
                    onRemove = { onRemoveDraft(activeDraft.tempId) },
                )

                Button(
                    onClick = { onConfirmSaveAll(detectDeviceLabel(context)) },
                    enabled = !uiState.isRecording && !uiState.isAnalyzing && !uiState.isSavingDrafts,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("voice_confirm_save_button"),
                ) {
                    if (uiState.isSavingDrafts) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Onayla ve Tümünü Ekle (${uiState.drafts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text(stringResource(R.string.voice_exit_confirm_title)) },
            text = { Text(stringResource(R.string.voice_exit_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        recorder.cancelRecording()
                        onConfirmDiscard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.expense),
                    modifier = Modifier.testTag("voice_exit_confirm_discard"),
                ) {
                    Text("Çık ve Sil")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitConfirmDialog = false },
                    modifier = Modifier.testTag("voice_exit_confirm_stay"),
                ) {
                    Text("Geri Dön")
                }
            },
        )
    }
}

private fun VoiceDraftTransaction.parsedTypeForDisplay(): TransactionType = type

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceDraftDetailEditor(
    draft: VoiceDraftTransaction,
    index: Int,
    expenseCategories: List<CategoryOption>,
    incomeCategories: List<CategoryOption>,
    accounts: List<AccountRecord>,
    onUpdate: (VoiceDraftTransaction) -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val extended = LedgerTheme.extended
    var amountRaw by remember(draft.tempId, draft.amount) {
        mutableStateOf(if (draft.amount > 0.0) CalculatorEvaluator.formatResult(draft.amount) else "")
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${index + 1}. Kayıt Detayı",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.textButtonColors(contentColor = extended.expense),
                    modifier = Modifier.testTag("voice_draft_remove_$index"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Taslağı Sil")
                }
            }

            if (draft.needsClarification && !draft.clarificationNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.goldContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = draft.clarificationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.onGoldContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Type Switcher
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = draft.type == t,
                        onClick = {
                            val nextCat = when (t) {
                                TransactionType.EXPENSE -> expenseCategories.firstOrNull()?.name ?: "Diğer Gider"
                                TransactionType.INCOME -> incomeCategories.firstOrNull()?.name ?: "Diğer Gelir"
                                TransactionType.TRANSFER -> "Hesap Transferi"
                            }
                            onUpdate(
                                draft.copy(
                                    type = t,
                                    category = nextCat,
                                )
                            )
                        },
                        label = { Text(t.label) },
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }

            // Amount + Currency
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { raw ->
                        amountRaw = raw
                        val parsed = parseLocalizedAmount(raw) ?: 0.0
                        onUpdate(
                            draft.copy(
                                amount = parsed,
                                needsClarification = parsed <= 0.0,
                            )
                        )
                    },
                    label = { Text(stringResource(R.string.entry_amount_label)) },
                    prefix = if (draft.currency != CurrencyOption.TRY) ({ Text("${draft.currency.symbol} ") }) else null,
                    suffix = if (draft.currency == CurrencyOption.TRY) ({ Text(" ${draft.currency.symbol}") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CurrencyOption.entries.forEach { cur ->
                        FilterChip(
                            selected = draft.currency == cur,
                            onClick = { onUpdate(draft.copy(currency = cur)) },
                            label = { Text(cur.symbol) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
            }

            // Merchant / Source
            OutlinedTextField(
                value = draft.merchant,
                onValueChange = { onUpdate(draft.copy(merchant = it.take(100))) },
                label = {
                    Text(
                        when (draft.type) {
                            TransactionType.EXPENSE -> stringResource(R.string.entry_merchant_expense_label)
                            TransactionType.INCOME -> stringResource(R.string.entry_merchant_income_label)
                            TransactionType.TRANSFER -> "Transfer Açıklaması"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Categories (for Expense / Income)
            AnimatedVisibility(visible = draft.type != TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.entry_category_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val cats = if (draft.type == TransactionType.EXPENSE) expenseCategories else incomeCategories
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        cats.forEach { cat ->
                            FilterChip(
                                selected = draft.category.equals(cat.name, ignoreCase = true),
                                onClick = { onUpdate(draft.copy(category = cat.name)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LedgerDefaults.iconForKey(cat.iconKey),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                                label = { Text(cat.name) },
                                shape = RoundedCornerShape(10.dp),
                            )
                        }
                    }
                }
            }

            // Payment Method
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.entry_payment_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = draft.paymentMethod == method.label,
                            onClick = { onUpdate(draft.copy(paymentMethod = method.label)) },
                            label = { Text(method.label) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
            }

            // Accounts if user has created accounts
            if (accounts.isNotEmpty()) {
                val sourceGroup = accounts.firstOrNull { it.id == draft.accountId }?.parsedGroup
                    ?: AccountGroup.defaultForPaymentMethod(draft.paymentMethod)
                CompactAccountPickerSection(
                    title = if (draft.type == TransactionType.TRANSFER) {
                        stringResource(R.string.entry_from_account_label)
                    } else {
                        stringResource(R.string.entry_account_label)
                    },
                    accounts = accounts,
                    selectedAccountId = draft.accountId,
                    selectedGroup = sourceGroup,
                    onSelectGroup = { grp ->
                        val firstAcc = accounts.firstOrNull { it.parsedGroup == grp }
                        onUpdate(draft.copy(accountId = firstAcc?.id, accountName = firstAcc?.name))
                    },
                    onSelectAccount = { acc ->
                        onUpdate(draft.copy(accountId = acc?.id, accountName = acc?.name))
                    },
                    allowNone = draft.type != TransactionType.TRANSFER,
                    testTagPrefix = "voice_draft_acc_$index",
                )

                if (draft.type == TransactionType.TRANSFER) {
                    val targetGroup = accounts.firstOrNull { it.id == draft.toAccountId }?.parsedGroup
                        ?: AccountGroup.BANK
                    CompactAccountPickerSection(
                        title = stringResource(R.string.entry_to_account_label),
                        accounts = accounts,
                        selectedAccountId = draft.toAccountId,
                        selectedGroup = targetGroup,
                        onSelectGroup = { grp ->
                            val cand = accounts.firstOrNull { it.parsedGroup == grp && it.id != draft.accountId }
                                ?: accounts.firstOrNull { it.parsedGroup == grp }
                            onUpdate(draft.copy(toAccountId = cand?.id, toAccountName = cand?.name))
                        },
                        onSelectAccount = { acc ->
                            onUpdate(draft.copy(toAccountId = acc?.id, toAccountName = acc?.name))
                        },
                        allowNone = false,
                        testTagPrefix = "voice_draft_to_acc_$index",
                    )
                }
            }

            // Date & Time picker
            val displayTs = Timestamp(Date(draft.dateTimeMillis))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = draft.dateTimeMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(Calendar.YEAR, y)
                                cal.set(Calendar.MONTH, m)
                                cal.set(Calendar.DAY_OF_MONTH, d)
                                onUpdate(draft.copy(dateTimeMillis = cal.timeInMillis))
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateTime(displayTs).substringBefore(","))
                }
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = draft.dateTimeMillis }
                        TimePickerDialog(
                            context,
                            { _, h, min ->
                                cal.set(Calendar.HOUR_OF_DAY, h)
                                cal.set(Calendar.MINUTE, min)
                                onUpdate(draft.copy(dateTimeMillis = cal.timeInMillis))
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            true,
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatDateTime(displayTs).substringAfter(", "))
                }
            }

            // Note
            OutlinedTextField(
                value = draft.note.orEmpty(),
                onValueChange = { onUpdate(draft.copy(note = it.take(500).ifBlank { null })) },
                label = { Text(stringResource(R.string.entry_note_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
