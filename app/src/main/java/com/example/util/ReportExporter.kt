package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.CurrencyOption
import com.example.data.MonthlyReportSummary
import com.example.data.TransactionType
import com.example.data.formatSignedPercent
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN_H = 36f

private val REPORT_PALETTE = intArrayOf(
    Color.parseColor("#2563EB"),
    Color.parseColor("#DC2626"),
    Color.parseColor("#059669"),
    Color.parseColor("#D97706"),
    Color.parseColor("#7C3AED"),
    Color.parseColor("#0891B2"),
    Color.parseColor("#BE185D"),
    Color.parseColor("#4B5563"),
)

fun buildMonthlyReportFileName(year: Int, month: Int, extension: String): String {
    val safeMonth = (month + 1).coerceIn(1, 12).toString().padStart(2, '0')
    return "Cuzdanim_Rapor_${year}_${safeMonth}.$extension"
}

private fun reportsCacheDir(context: Context): File {
    return File(context.cacheDir, "reports").apply {
        if (!exists()) mkdirs()
    }
}

fun shareMonthlyPdfReport(context: Context, summary: MonthlyReportSummary): Result<File> = runCatching {
    val outFile = File(
        reportsCacheDir(context),
        buildMonthlyReportFileName(summary.year, summary.month, "pdf"),
    )
    generateMonthlyPdfReport(summary, outFile)
    shareReportFile(
        context = context,
        file = outFile,
        mimeType = "application/pdf",
        subject = "Cüzdanım Aylık Özet Raporu — ${summary.monthLabel}",
        chooserTitle = "PDF Raporunu Paylaş",
    )
    outFile
}

fun shareMonthlyExcelReport(context: Context, summary: MonthlyReportSummary): Result<File> = runCatching {
    val outFile = File(
        reportsCacheDir(context),
        buildMonthlyReportFileName(summary.year, summary.month, "xlsx"),
    )
    generateMonthlyXlsxReport(summary, outFile)
    shareReportFile(
        context = context,
        file = outFile,
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        subject = "Cüzdanım Aylık Özet Raporu — ${summary.monthLabel}",
        chooserTitle = "Excel Raporunu Paylaş",
    )
    outFile
}

private fun shareReportFile(
    context: Context,
    file: File,
    mimeType: String,
    subject: String,
    chooserTitle: String,
) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

fun generateMonthlyPdfReport(summary: MonthlyReportSummary, outFile: File) {
    val doc = PdfDocument()
    val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR"))

    val brandDark = Color.parseColor("#152952")
    val brandGold = Color.parseColor("#38BDF8")
    val incomeGreen = Color.parseColor("#15803D")
    val expenseRed = Color.parseColor("#B91C1C")
    val surfaceLight = Color.parseColor("#F3F4F6")
    val borderLight = Color.parseColor("#E5E7EB")
    val textMuted = Color.parseColor("#6B7280")

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = borderLight
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    var pageIndex = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
    var canvas = page.canvas

    fun drawFooter(c: Canvas, pNum: Int) {
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9f
        textPaint.color = textMuted
        textPaint.textAlign = Paint.Align.LEFT
        c.drawText("Cüzdanım • Oluşturulma: ${dateFmt.format(Date())}", MARGIN_H, PAGE_HEIGHT - 20f, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        c.drawText("Sayfa $pNum", PAGE_WIDTH - MARGIN_H, PAGE_HEIGHT - 20f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    // Header Banner
    bgPaint.color = brandDark
    canvas.drawRoundRect(RectF(MARGIN_H, 28f, PAGE_WIDTH - MARGIN_H, 102f), 14f, 14f, bgPaint)
    bgPaint.color = brandGold
    canvas.drawRoundRect(RectF(MARGIN_H + 16f, 44f, MARGIN_H + 22f, 86f), 3f, 3f, bgPaint)

    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 20f
    textPaint.color = Color.WHITE
    canvas.drawText("Cüzdanım Aylık Finans Özeti", MARGIN_H + 34f, 64f, textPaint)

    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    textPaint.textSize = 11f
    textPaint.color = Color.parseColor("#D1D5DB")
    canvas.drawText(
        "${summary.monthLabel}  •  Önceki ay ile karşılaştırmalı özet rapor",
        MARGIN_H + 34f,
        84f,
        textPaint,
    )

    // KPI Cards Row
    val kpiTop = 120f
    val kpiGap = 12f
    val kpiWidth = (PAGE_WIDTH - MARGIN_H * 2 - kpiGap * 2) / 3f
    val kpis = listOf(
        Triple("Toplam Gelir", "+${formatCurrency(summary.income, summary.currency)}", summary.incomeDeltaPercent to incomeGreen),
        Triple("Toplam Gider", "-${formatCurrency(summary.expense, summary.currency)}", summary.expenseDeltaPercent to expenseRed),
        Triple(
            "Net Durum",
            formatSignedAmount(summary.net, if (summary.net >= 0) TransactionType.INCOME else TransactionType.EXPENSE, summary.currency),
            summary.netDeltaPercent to if (summary.net >= 0) incomeGreen else expenseRed,
        ),
    )

    kpis.forEachIndexed { idx, (title, valueText, deltaPair) ->
        val left = MARGIN_H + idx * (kpiWidth + kpiGap)
        val rect = RectF(left, kpiTop, left + kpiWidth, kpiTop + 76f)
        bgPaint.color = surfaceLight
        canvas.drawRoundRect(rect, 10f, 10f, bgPaint)
        canvas.drawRoundRect(rect, 10f, 10f, strokePaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        textPaint.color = textMuted
        canvas.drawText(title, left + 12f, kpiTop + 20f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 14f
        textPaint.color = deltaPair.second
        canvas.drawText(valueText.take(18), left + 12f, kpiTop + 44f, textPaint)

        val deltaStr = deltaPair.first?.let { "${formatSignedPercent(it)} geçen aya göre" } ?: "Önceki ay verisi yok"
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 8.5f
        textPaint.color = textMuted
        canvas.drawText(deltaStr, left + 12f, kpiTop + 62f, textPaint)
    }

    // Grouped Bar Chart: Previous Month vs Selected Month
    val chartTop = 216f
    val chartHeight = 166f
    val chartRect = RectF(MARGIN_H, chartTop, PAGE_WIDTH - MARGIN_H, chartTop + chartHeight)
    bgPaint.color = Color.WHITE
    canvas.drawRoundRect(chartRect, 10f, 10f, bgPaint)
    canvas.drawRoundRect(chartRect, 10f, 10f, strokePaint)

    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 12f
    textPaint.color = brandDark
    canvas.drawText("${summary.monthLabel} Gelir / Gider Karşılaştırması", MARGIN_H + 14f, chartTop + 22f, textPaint)

    // Legend
    val legendY = chartTop + 18f
    bgPaint.color = Color.parseColor("#CBD5E1")
    canvas.drawRoundRect(RectF(PAGE_WIDTH - MARGIN_H - 186f, legendY - 7f, PAGE_WIDTH - MARGIN_H - 176f, legendY + 3f), 2f, 2f, bgPaint)
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    textPaint.textSize = 8.5f
    textPaint.color = textMuted
    canvas.drawText("Önceki Ay", PAGE_WIDTH - MARGIN_H - 172f, legendY + 1f, textPaint)

    bgPaint.color = brandDark
    canvas.drawRoundRect(RectF(PAGE_WIDTH - MARGIN_H - 110f, legendY - 7f, PAGE_WIDTH - MARGIN_H - 100f, legendY + 3f), 2f, 2f, bgPaint)
    canvas.drawText(summary.monthLabel, PAGE_WIDTH - MARGIN_H - 96f, legendY + 1f, textPaint)

    val maxBarVal = max(
        max(summary.income, summary.prevIncome),
        max(summary.expense, max(summary.prevExpense, max(kotlin.math.abs(summary.net), kotlin.math.abs(summary.prevNet)))),
    ).coerceAtLeast(1.0)
    val barBaseY = chartTop + chartHeight - 28f
    val maxBarHeight = 90f

    val groups = listOf(
        Triple("Gelir", summary.prevIncome to summary.income, incomeGreen),
        Triple("Gider", summary.prevExpense to summary.expense, expenseRed),
        Triple("Net", kotlin.math.abs(summary.prevNet) to kotlin.math.abs(summary.net), Color.parseColor("#2563EB")),
    )
    val groupSpan = (PAGE_WIDTH - MARGIN_H * 2 - 48f) / groups.size
    val baselinePaint = Paint().apply { color = borderLight; strokeWidth = 1f }
    canvas.drawLine(MARGIN_H + 18f, barBaseY, PAGE_WIDTH - MARGIN_H - 18f, barBaseY, baselinePaint)

    groups.forEachIndexed { idx, (label, values, curColor) ->
        val cx = MARGIN_H + 24f + groupSpan * idx + groupSpan / 2f
        val barW = 28f
        val prevH = ((values.first / maxBarVal) * maxBarHeight).toFloat().coerceAtLeast(if (values.first > 0) 4f else 1f)
        val curH = ((values.second / maxBarVal) * maxBarHeight).toFloat().coerceAtLeast(if (values.second > 0) 4f else 1f)

        bgPaint.color = Color.parseColor("#CBD5E1")
        canvas.drawRoundRect(RectF(cx - barW - 4f, barBaseY - prevH, cx - 4f, barBaseY), 4f, 4f, bgPaint)

        bgPaint.color = curColor
        canvas.drawRoundRect(RectF(cx + 4f, barBaseY - curH, cx + barW + 4f, barBaseY), 4f, 4f, bgPaint)

        textPaint.textSize = 7.5f
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = textMuted
        canvas.drawText(formatCompactAmount(values.first, summary.currency), cx - barW / 2f - 4f, barBaseY - prevH - 4f, textPaint)
        textPaint.color = brandDark
        canvas.drawText(formatCompactAmount(values.second, summary.currency), cx + barW / 2f + 4f, barBaseY - curH - 4f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 9.5f
        textPaint.color = brandDark
        canvas.drawText(label, cx, barBaseY + 15f, textPaint)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    textPaint.textAlign = Paint.Align.LEFT

    // Category Breakdown Horizontal Bars
    var cursorY = chartTop + chartHeight + 18f
    val topCats = summary.expenseByCategory.take(7)
    val catBoxHeight = if (topCats.isEmpty()) 64f else 42f + topCats.size * 24f
    val catRect = RectF(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY + catBoxHeight)
    bgPaint.color = Color.WHITE
    canvas.drawRoundRect(catRect, 10f, 10f, bgPaint)
    canvas.drawRoundRect(catRect, 10f, 10f, strokePaint)

    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 12f
    textPaint.color = brandDark
    canvas.drawText("Kategoriye Göre Gider Dağılımı", MARGIN_H + 14f, cursorY + 22f, textPaint)

    if (topCats.isEmpty()) {
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 10f
        textPaint.color = textMuted
        canvas.drawText("Bu ayda gider kaydı bulunmuyor.", MARGIN_H + 14f, cursorY + 46f, textPaint)
    } else {
        val maxCat = topCats.maxOf { it.amount }.coerceAtLeast(1.0)
        val barStartX = MARGIN_H + 132f
        val barMaxW = PAGE_WIDTH - MARGIN_H - 132f - barStartX
        topCats.forEachIndexed { idx, row ->
            val rowY = cursorY + 42f + idx * 24f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 9.5f
            textPaint.color = brandDark
            canvas.drawText(row.category.take(18), MARGIN_H + 14f, rowY + 4f, textPaint)

            bgPaint.color = surfaceLight
            canvas.drawRoundRect(RectF(barStartX, rowY - 6f, barStartX + barMaxW, rowY + 6f), 4f, 4f, bgPaint)

            val fillW = ((row.amount / maxCat) * barMaxW).toFloat().coerceAtLeast(4f)
            bgPaint.color = REPORT_PALETTE[idx % REPORT_PALETTE.size]
            canvas.drawRoundRect(RectF(barStartX, rowY - 6f, barStartX + fillW, rowY + 6f), 4f, 4f, bgPaint)

            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.textSize = 9f
            textPaint.color = textMuted
            canvas.drawText(
                "${formatCurrency(row.amount, summary.currency)} (%${row.sharePercent.roundToInt()})",
                PAGE_WIDTH - MARGIN_H - 14f,
                rowY + 4f,
                textPaint,
            )
            textPaint.textAlign = Paint.Align.LEFT
        }
    }

    cursorY += catBoxHeight + 18f

    // Transactions Table (Paginated)
    fun drawTableHeader(c: Canvas, y: Float) {
        bgPaint.color = brandDark
        c.drawRoundRect(RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 22f), 5f, 5f, bgPaint)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 8.5f
        textPaint.color = Color.WHITE
        c.drawText("Tarih", MARGIN_H + 8f, y + 14f, textPaint)
        c.drawText("Kategori", MARGIN_H + 74f, y + 14f, textPaint)
        c.drawText("Açıklama", MARGIN_H + 178f, y + 14f, textPaint)
        c.drawText("Ödeme", MARGIN_H + 344f, y + 14f, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        c.drawText("Tutar", PAGE_WIDTH - MARGIN_H - 8f, y + 14f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    if (cursorY > PAGE_HEIGHT - 120f) {
        drawFooter(canvas, pageIndex)
        doc.finishPage(page)
        pageIndex++
        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
        canvas = page.canvas
        cursorY = 38f
    }

    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textPaint.textSize = 12f
    textPaint.color = brandDark
    canvas.drawText("Ay İçi Hareketler (${summary.transactions.size} kayıt)", MARGIN_H, cursorY + 12f, textPaint)
    cursorY += 20f
    drawTableHeader(canvas, cursorY)
    cursorY += 24f

    if (summary.transactions.isEmpty()) {
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        textPaint.color = textMuted
        canvas.drawText("Bu ayda kayıtlı hareket bulunmuyor.", MARGIN_H + 8f, cursorY + 16f, textPaint)
    } else {
        summary.transactions.forEachIndexed { idx, tx ->
            if (cursorY > PAGE_HEIGHT - 48f) {
                drawFooter(canvas, pageIndex)
                doc.finishPage(page)
                pageIndex++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
                canvas = page.canvas
                cursorY = 38f
                drawTableHeader(canvas, cursorY)
                cursorY += 24f
            }

            if (idx % 2 == 1) {
                bgPaint.color = surfaceLight
                canvas.drawRect(MARGIN_H, cursorY - 1f, PAGE_WIDTH - MARGIN_H, cursorY + 19f, bgPaint)
            }
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 8.5f
            textPaint.color = brandDark
            canvas.drawText(dateFmt.format(tx.effectiveDate.toDate()), MARGIN_H + 8f, cursorY + 12f, textPaint)
            canvas.drawText(tx.category.take(16), MARGIN_H + 74f, cursorY + 12f, textPaint)
            canvas.drawText((tx.merchant.ifBlank { tx.note ?: "-" }).take(26), MARGIN_H + 178f, cursorY + 12f, textPaint)
            canvas.drawText(tx.paymentMethod.take(14), MARGIN_H + 344f, cursorY + 12f, textPaint)

            val amtColor = when (tx.parsedType) {
                TransactionType.INCOME -> incomeGreen
                TransactionType.EXPENSE -> expenseRed
                TransactionType.TRANSFER -> Color.parseColor("#2563EB")
            }
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = amtColor
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                formatSignedAmount(tx.amount, tx.parsedType, tx.parsedCurrency),
                PAGE_WIDTH - MARGIN_H - 8f,
                cursorY + 12f,
                textPaint,
            )
            textPaint.textAlign = Paint.Align.LEFT
            cursorY += 20f
        }
    }

    drawFooter(canvas, pageIndex)
    doc.finishPage(page)

    FileOutputStream(outFile).use { fos ->
        doc.writeTo(fos)
    }
    doc.close()
}

/**
 * Generates a genuine multi-sheet OOXML Excel (.xlsx) workbook using ZipOutputStream
 * with zero third-party dependencies. Opens cleanly in Microsoft Excel and Google Sheets.
 */
fun generateMonthlyXlsxReport(summary: MonthlyReportSummary, outFile: File) {
    val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR"))

    val summaryRows = buildList {
        add(listOf(XlsxCell.text("Cüzdanım Aylık Finans Özeti"), XlsxCell.text(summary.monthLabel)))
        add(listOf(XlsxCell.text("Para Birimi"), XlsxCell.text(summary.currency.code)))
        add(emptyList())
        add(
            listOf(
                XlsxCell.text("Metrik"),
                XlsxCell.text(summary.monthLabel),
                XlsxCell.text(summary.prevMonthLabel),
                XlsxCell.text("Değişim (%)"),
            )
        )
        add(
            listOf(
                XlsxCell.text("Toplam Gelir"),
                XlsxCell.number(summary.income),
                XlsxCell.number(summary.prevIncome),
                XlsxCell.text(summary.incomeDeltaPercent?.let { formatSignedPercent(it) } ?: "-"),
            )
        )
        add(
            listOf(
                XlsxCell.text("Toplam Gider"),
                XlsxCell.number(summary.expense),
                XlsxCell.number(summary.prevExpense),
                XlsxCell.text(summary.expenseDeltaPercent?.let { formatSignedPercent(it) } ?: "-"),
            )
        )
        add(
            listOf(
                XlsxCell.text("Net Durum"),
                XlsxCell.number(summary.net),
                XlsxCell.number(summary.prevNet),
                XlsxCell.text(summary.netDeltaPercent?.let { formatSignedPercent(it) } ?: "-"),
            )
        )
    }

    val categoryRows = buildList {
        add(
            listOf(
                XlsxCell.text("Tür"),
                XlsxCell.text("Kategori"),
                XlsxCell.text("Tutar (${summary.currency.code})"),
                XlsxCell.text("Oran (%)"),
                XlsxCell.text("İşlem Adedi"),
            )
        )
        summary.expenseByCategory.forEach { row ->
            add(
                listOf(
                    XlsxCell.text("Gider"),
                    XlsxCell.text(row.category),
                    XlsxCell.number(row.amount),
                    XlsxCell.number(row.sharePercent),
                    XlsxCell.number(row.count.toDouble()),
                )
            )
        }
        summary.incomeByCategory.forEach { row ->
            add(
                listOf(
                    XlsxCell.text("Gelir"),
                    XlsxCell.text(row.category),
                    XlsxCell.number(row.amount),
                    XlsxCell.number(row.sharePercent),
                    XlsxCell.number(row.count.toDouble()),
                )
            )
        }
    }

    val txRows = buildList {
        add(
            listOf(
                XlsxCell.text("Tarih"),
                XlsxCell.text("Tür"),
                XlsxCell.text("Kategori"),
                XlsxCell.text("Açıklama"),
                XlsxCell.text("Hesap"),
                XlsxCell.text("Ödeme Yöntemi"),
                XlsxCell.text("Tutar"),
                XlsxCell.text("Para Birimi"),
                XlsxCell.text("Not"),
            )
        )
        summary.transactions.forEach { tx ->
            val typeLabel = when (tx.parsedType) {
                TransactionType.INCOME -> "Gelir"
                TransactionType.EXPENSE -> "Gider"
                TransactionType.TRANSFER -> "Transfer"
            }
            add(
                listOf(
                    XlsxCell.text(dateFmt.format(tx.effectiveDate.toDate())),
                    XlsxCell.text(typeLabel),
                    XlsxCell.text(tx.category),
                    XlsxCell.text(tx.merchant),
                    XlsxCell.text(tx.accountName ?: ""),
                    XlsxCell.text(tx.paymentMethod),
                    XlsxCell.number(if (tx.parsedType == TransactionType.EXPENSE) -tx.amount else tx.amount),
                    XlsxCell.text(tx.parsedCurrency.code),
                    XlsxCell.text(tx.note ?: ""),
                )
            )
        }
    }

    ZipOutputStream(FileOutputStream(outFile)).use { zip ->
        zip.putUtf8Entry("[Content_Types].xml", CONTENT_TYPES_XML)
        zip.putUtf8Entry("_rels/.rels", ROOT_RELS_XML)
        zip.putUtf8Entry("xl/workbook.xml", WORKBOOK_XML)
        zip.putUtf8Entry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
        zip.putUtf8Entry("xl/styles.xml", STYLES_XML)
        zip.putUtf8Entry("xl/worksheets/sheet1.xml", buildWorksheetXml(summaryRows, headerRowIndex = 4))
        zip.putUtf8Entry("xl/worksheets/sheet2.xml", buildWorksheetXml(categoryRows, headerRowIndex = 1))
        zip.putUtf8Entry("xl/worksheets/sheet3.xml", buildWorksheetXml(txRows, headerRowIndex = 1))
    }
}

private data class XlsxCell(
    val isNumber: Boolean,
    val textValue: String = "",
    val numValue: Double = 0.0,
) {
    companion object {
        fun text(value: String): XlsxCell = XlsxCell(isNumber = false, textValue = value)
        fun number(value: Double): XlsxCell = XlsxCell(isNumber = true, numValue = value)
    }
}

private fun ZipOutputStream.putUtf8Entry(name: String, content: String) {
    putNextEntry(ZipEntry(name))
    write(content.toByteArray(Charsets.UTF_8))
    closeEntry()
}

private fun xmlEscape(raw: String): String {
    return buildString(raw.length + 8) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch >= ' ' || ch == '\t' || ch == '\n') append(ch)
            }
        }
    }
}

private fun columnRef(colIndexZeroBased: Int): String {
    var n = colIndexZeroBased
    val sb = StringBuilder()
    do {
        sb.append(('A' + (n % 26)))
        n = n / 26 - 1
    } while (n >= 0)
    return sb.reverse().toString()
}

private fun buildWorksheetXml(rows: List<List<XlsxCell>>, headerRowIndex: Int): String {
    val sb = StringBuilder()
    sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
    rows.forEachIndexed { rIdx, cols ->
        val rowNum = rIdx + 1
        val isHeader = rowNum == headerRowIndex
        sb.append("""<row r="$rowNum">""")
        cols.forEachIndexed { cIdx, cell ->
            val ref = "${columnRef(cIdx)}$rowNum"
            if (cell.isNumber) {
                val formatted = String.format(Locale.US, "%.2f", cell.numValue)
                sb.append("""<c r="$ref" s="2"><v>$formatted</v></c>""")
            } else {
                val styleAttr = if (isHeader) """ s="1"""" else ""
                sb.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${xmlEscape(cell.textValue)}</t></is></c>""")
            }
        }
        sb.append("</row>")
    }
    sb.append("</sheetData></worksheet>")
    return sb.toString()
}

private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Ozet" sheetId="1" r:id="rId1"/>
    <sheet name="Kategoriler" sheetId="2" r:id="rId2"/>
    <sheet name="Hareketler" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>"""

private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF111827"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
