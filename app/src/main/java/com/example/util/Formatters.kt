package com.example.util

import android.content.Context
import android.content.Intent
import com.example.data.CurrencyOption
import com.example.data.PaymentMethod
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val TurkishLocale = Locale("tr", "TR")

fun formatCurrency(amount: Double, currency: CurrencyOption): String {
    val normalized = if (kotlin.math.abs(amount) < 0.005) 0.0 else amount
    val formatter = NumberFormat.getNumberInstance(TurkishLocale).apply {
        minimumFractionDigits = if (normalized % 1.0 == 0.0) 0 else 2
        maximumFractionDigits = 2
    }
    val formatted = formatter.format(kotlin.math.abs(normalized))
    val sign = if (normalized < 0.0) "-" else ""
    return if (currency == CurrencyOption.TRY) {
        "$sign$formatted${currency.symbol}"
    } else {
        "$sign${currency.symbol}$formatted"
    }
}

fun formatSignedAmount(amount: Double, type: TransactionType, currency: CurrencyOption): String {
    val absVal = kotlin.math.abs(amount)
    if (absVal < 0.005) return formatCurrency(0.0, currency)
    val formatted = formatCurrency(absVal, currency)
    return when (type) {
        TransactionType.EXPENSE -> "-$formatted"
        TransactionType.INCOME -> "+$formatted"
        TransactionType.TRANSFER -> formatted
    }
}

fun formatCompactAmount(amount: Double, currency: CurrencyOption): String {
    val normalized = if (kotlin.math.abs(amount) < 0.005) 0.0 else amount
    val absVal = kotlin.math.abs(normalized)
    val sign = if (normalized < 0.0) "-" else ""
    val num = when {
        absVal >= 1_000_000 -> String.format(TurkishLocale, "%.1fM", absVal / 1_000_000)
        absVal >= 10_000 -> String.format(TurkishLocale, "%.0fB", absVal / 1_000)
        else -> return formatCurrency(normalized, currency)
    }
    return if (currency == CurrencyOption.TRY) {
        "$sign$num${currency.symbol}"
    } else {
        "$sign${currency.symbol}$num"
    }
}

fun formatTime(hour: Int, minute: Int): String =
    String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

fun formatDateTime(timestamp: Timestamp): String {
    val sdf = SimpleDateFormat("d MMM yyyy, HH:mm", TurkishLocale)
    return sdf.format(timestamp.toDate())
}

fun formatShortTime(timestamp: Timestamp): String {
    val sdf = SimpleDateFormat("HH:mm", TurkishLocale)
    return sdf.format(timestamp.toDate())
}

fun formatDayHeader(timestamp: Timestamp): String {
    val date = timestamp.toDate()
    val target = Calendar.getInstance().apply { time = date }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        isSameDay(target, today) -> "Bugün"
        isSameDay(target, yesterday) -> "Dün"
        target.get(Calendar.YEAR) == today.get(Calendar.YEAR) ->
            SimpleDateFormat("d MMMM, EEEE", TurkishLocale).format(date)
        else -> SimpleDateFormat("d MMMM yyyy", TurkishLocale).format(date)
    }
}

fun formatMonthLabel(year: Int, monthZeroBased: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMM", TurkishLocale).format(cal.time)
}

fun formatFullMonthLabel(year: Int, monthZeroBased: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val raw = SimpleDateFormat("LLLL yyyy", TurkishLocale).format(cal.time)
    return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(TurkishLocale) else it.toString() }
}

fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

fun isInMonth(timestamp: Timestamp, year: Int, monthZeroBased: Int): Boolean {
    val cal = Calendar.getInstance().apply { time = timestamp.toDate() }
    return cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == monthZeroBased
}

fun parseLocalizedAmount(raw: String): Double? {
    val cleaned = raw.trim()
        .replace("₺", "")
        .replace("$", "")
        .replace("€", "")
        .replace(" ", "")
    if (cleaned.isEmpty()) return null
    val normalized = if (cleaned.contains(",") && cleaned.contains(".")) {
        if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
            cleaned.replace(".", "").replace(",", ".")
        } else {
            cleaned.replace(",", "")
        }
    } else if (cleaned.contains(",")) {
        cleaned.replace(",", ".")
    } else {
        cleaned
    }
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun detectDeviceLabel(context: Context): String {
    val smallestWidthDp = context.resources.configuration.smallestScreenWidthDp
    return if (smallestWidthDp >= 600) "Tablet" else "Telefon"
}

data class CsvImportRow(
    val date: Timestamp,
    val type: TransactionType,
    val amount: Double,
    val category: String,
    val merchant: String,
    val paymentMethod: String,
    val deviceLabel: String,
    val note: String?,
    val currency: CurrencyOption,
    val accountName: String?,
    val toAccountName: String?,
    val commission: Double?,
)

fun buildTransactionsCsv(records: List<TransactionRecord>): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val sb = StringBuilder()
    sb.appendLine("Tarih,Tür,Tutar,Konu,Nereden/Kaynak,Ödeme Yöntemi,Cihaz,Not,Para Birimi,Hesap,Hedef Hesap,Komisyon")
    for (record in records) {
        val dateStr = sdf.format(record.effectiveDate.toDate())
        val typeStr = record.parsedType.label
        val amountStr = String.format(Locale.US, "%.2f", record.amount)
        val commissionStr = record.commission?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2f", it) } ?: ""
        sb.appendLine(
            listOf(
                dateStr,
                typeStr,
                amountStr,
                csvEscape(record.category),
                csvEscape(record.merchant),
                csvEscape(record.paymentMethod),
                csvEscape(record.deviceLabel ?: ""),
                csvEscape(record.note ?: ""),
                record.parsedCurrency.code,
                csvEscape(record.accountName ?: ""),
                csvEscape(record.toAccountName ?: ""),
                commissionStr,
            ).joinToString(",")
        )
    }
    return sb.toString()
}

fun parseTransactionsCsv(rawCsv: String, fallbackDevice: String = "İçe Aktarım"): List<CsvImportRow> {
    val cleaned = rawCsv.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
    val nonEmptyLines = cleaned.lines().filter { it.isNotBlank() }
    if (nonEmptyLines.isEmpty()) return emptyList()

    val delimiter = detectCsvDelimiter(nonEmptyLines.first())
    val rows = parseCsvRecords(cleaned, delimiter)
    if (rows.isEmpty()) return emptyList()

    val firstRow = rows.first()
    val hasHeader = firstRow.firstOrNull()?.trim()?.lowercase() in setOf("tarih", "date", "zaman")
    val dataRows = if (hasHeader) rows.drop(1) else rows

    val dateFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US),
        SimpleDateFormat("dd.MM.yyyy HH:mm", TurkishLocale),
        SimpleDateFormat("yyyy-MM-dd", Locale.US),
        SimpleDateFormat("dd.MM.yyyy", TurkishLocale),
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US),
        SimpleDateFormat("dd/MM/yyyy", Locale.US),
    ).onEach { it.isLenient = true }

    return dataRows.mapNotNull { cols ->
        if (cols.size < 4) return@mapNotNull null
        val dateRaw = cols.getOrNull(0)?.trim().orEmpty()
        val parsedDate = dateFormats.firstNotNullOfOrNull { fmt ->
            runCatching { fmt.parse(dateRaw) }.getOrNull()
        } ?: Date()

        val typeRaw = cols.getOrNull(1)?.trim().orEmpty()
        val txType = when {
            typeRaw.equals("Gelir", ignoreCase = true) || typeRaw.equals("INCOME", ignoreCase = true) -> TransactionType.INCOME
            typeRaw.equals("Transfer", ignoreCase = true) || typeRaw.equals("TRANSFER", ignoreCase = true) -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val amount = parseLocalizedAmount(cols.getOrNull(2).orEmpty())?.takeIf { it > 0.0 } ?: return@mapNotNull null
        val category = cols.getOrNull(3)?.trim()?.take(50)?.ifEmpty { null }
            ?: if (txType == TransactionType.INCOME) "Diğer Gelir" else if (txType == TransactionType.TRANSFER) "Hesap Transferi" else "Diğer Gider"
        val merchant = cols.getOrNull(4)?.trim()?.take(100)?.ifEmpty { null } ?: category
        val paymentMethod = cols.getOrNull(5)?.trim()?.take(40)?.ifEmpty { null } ?: PaymentMethod.OTHER.label
        val device = cols.getOrNull(6)?.trim()?.take(40)?.ifEmpty { null } ?: fallbackDevice
        val note = cols.getOrNull(7)?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }
        val currency = CurrencyOption.fromCode(cols.getOrNull(8)?.trim())
        val accountName = cols.getOrNull(9)?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
        val toAccountName = cols.getOrNull(10)?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
        val commission = cols.getOrNull(11)?.let { parseLocalizedAmount(it) }?.takeIf { it > 0.0 }

        CsvImportRow(
            date = Timestamp(parsedDate),
            type = txType,
            amount = amount,
            category = category,
            merchant = merchant,
            paymentMethod = paymentMethod,
            deviceLabel = device,
            note = note,
            currency = currency,
            accountName = accountName,
            toAccountName = toAccountName,
            commission = commission,
        )
    }
}

private fun detectCsvDelimiter(headerLine: String): Char {
    var commas = 0
    var semis = 0
    var inQuotes = false
    for (ch in headerLine) {
        if (ch == '"') inQuotes = !inQuotes
        else if (!inQuotes) {
            if (ch == ',') commas++
            else if (ch == ';') semis++
        }
    }
    return if (semis > commas) ';' else ','
}

private fun parseCsvRecords(input: String, delimiter: Char): List<List<String>> {
    val result = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentField = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < input.length) {
        val ch = input[i]
        when {
            inQuotes -> {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        currentField.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(ch)
                }
            }
            ch == '"' -> inQuotes = true
            ch == delimiter -> {
                currentRow.add(currentField.toString())
                currentField.clear()
            }
            ch == '\n' -> {
                currentRow.add(currentField.toString())
                currentField.clear()
                if (currentRow.any { it.isNotBlank() }) {
                    result.add(currentRow.toList())
                }
                currentRow.clear()
            }
            else -> currentField.append(ch)
        }
        i++
    }
    if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
        currentRow.add(currentField.toString())
        if (currentRow.any { it.isNotBlank() }) {
            result.add(currentRow.toList())
        }
    }
    return result
}

private fun csvEscape(value: String): String {
    val safe = value.replace("\"", "\"\"")
    return if (safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains(';')) "\"$safe\"" else safe
}

fun shareCsvReport(context: Context, records: List<TransactionRecord>) {
    val csv = buildTransactionsCsv(records)
    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Cüzdanım Hareket Raporu ($dateStamp)")
        putExtra(Intent.EXTRA_TEXT, csv)
    }
    context.startActivity(Intent.createChooser(shareIntent, "CSV Raporunu Paylaş"))
}
