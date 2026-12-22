package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.CurrencyOption
import com.example.data.PaymentMethod
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

data class ScannedReceiptResult(
    val merchant: String,
    val totalAmount: Double,
    val currency: CurrencyOption,
    val category: String,
    val paymentMethod: String,
    val dateMillis: Long?,
    val noteDetails: String,
)

class ReceiptScannerService {

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "merchant" to Schema.string(description = "Mağaza veya işletme adı"),
            "totalAmount" to Schema.double(description = "Fişteki genel toplam tutar"),
            "currency" to Schema.enumeration(
                values = listOf("TRY", "USD", "EUR"),
                description = "Para birimi kodu",
            ),
            "category" to Schema.enumeration(
                values = listOf(
                    "Market", "Yemek", "Oyun", "Ulaşım", "Fatura",
                    "Kira", "Sağlık", "Giyim", "Eğlence", "Eğitim",
                    "Borsa Hissesi", "Diğer Gider"
                ),
                description = "Harcamaya en uygun kategori",
            ),
            "paymentMethod" to Schema.enumeration(
                values = listOf("Nakit", "Kredi Kartı", "Banka Kartı", "Havale / EFT", "Diğer"),
                description = "Ödeme yöntemi",
            ),
            "dateIso" to Schema.string(description = "Fiş tarihi YYYY-MM-DD HH:mm formatında"),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Ürün veya hizmet adı"),
                        "price" to Schema.double(description = "Ürün fiyatı"),
                    )
                ),
                description = "Fişteki ürünler ve fiyatları",
            ),
        ),
        optionalProperties = listOf("dateIso", "items"),
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = receiptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
        )
    }

    suspend fun scanReceipt(context: Context, imageUri: Uri): Result<ScannedReceiptResult> {
        return try {
            val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(context, imageUri, MAX_IMAGE_DIM) }
                ?: return Result.failure(IllegalArgumentException("Fiş görseli okunamadı. Lütfen başka bir fotoğraf seçin."))

            val prompt = content {
                image(bitmap)
                text(
                    "Bu bir alışveriş fişi veya fatura fotoğrafıdır. " +
                        "Türkçe olarak mağaza adını (merchant), genel toplam tutarı (totalAmount), " +
                        "para birimini (currency: TRY, USD veya EUR), en uygun kategoriyi (category), " +
                        "ödeme şeklini (paymentMethod: fişte nakit/kart/temassız vb. görünüyorsa ona göre, görünmüyorsa Diğer), " +
                        "varsa tarih-saati (dateIso: YYYY-MM-DD HH:mm) ve fişte yer alan tüm ürün adları ile fiyatlarını (items) çıkar. " +
                        "Sadece şemaya uygun JSON döndür."
                )
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Fişten bilgi okunamadı. Daha net bir fotoğraf deneyin."))
            }

            val json = JSONObject(jsonString)
            val merchant = json.optString("merchant").trim().ifEmpty { "Fiş Harcaması" }.take(100)
            val total = json.optDouble("totalAmount", 0.0).takeIf { it.isFinite() && it > 0.0 }
                ?: return Result.failure(IllegalStateException("Fiş üzerindeki toplam tutar okunamadı."))
            val currency = CurrencyOption.fromCode(json.optString("currency", "TRY"))
            val category = json.optString("category", "Market").ifBlank { "Market" }
            val paymentMethod = PaymentMethod.fromLabel(json.optString("paymentMethod", "Diğer")).label
            val dateMillis = parseDateIso(json.optString("dateIso"))

            val itemsBuilder = StringBuilder()
            val itemsArray = json.optJSONArray("items")
            if (itemsArray != null && itemsArray.length() > 0) {
                for (i in 0 until itemsArray.length()) {
                    val itemObj = itemsArray.optJSONObject(i) ?: continue
                    val name = itemObj.optString("name").trim()
                    val price = itemObj.optDouble("price", Double.NaN)
                    if (name.isNotEmpty()) {
                        val priceStr = if (price.isFinite() && price >= 0.0) {
                            if (currency == CurrencyOption.TRY) {
                                String.format(Locale("tr", "TR"), "%.2f%s", price, currency.symbol)
                            } else {
                                String.format(Locale("tr", "TR"), "%s%.2f", currency.symbol, price)
                            }
                        } else {
                            ""
                        }
                        if (priceStr.isNotEmpty()) {
                            itemsBuilder.appendLine("• $name — $priceStr")
                        } else {
                            itemsBuilder.appendLine("• $name")
                        }
                    }
                }
            }
            val noteDetails = itemsBuilder.toString().trim().take(980)

            Result.success(
                ScannedReceiptResult(
                    merchant = merchant,
                    totalAmount = total,
                    currency = currency,
                    category = category,
                    paymentMethod = paymentMethod,
                    dateMillis = dateMillis,
                    noteDetails = noteDetails,
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt scan timed out", e)
            Result.failure(Exception("Fiş tarama zaman aşımına uğradı. Lütfen tekrar deneyin.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt scan failed", e)
            Result.failure(e)
        }
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDim * 2 || boundsOpts.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val longest = maxOf(raw.width, raw.height)
        return if (longest > maxDim) {
            val scale = maxDim.toFloat() / longest
            val scaledW = (raw.width * scale).toInt().coerceAtLeast(1)
            val scaledH = (raw.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(raw, scaledW, scaledH, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }
    }

    private fun parseDateIso(raw: String?): Long? {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val patterns = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd", "dd.MM.yyyy HH:mm", "dd.MM.yyyy")
        for (pattern in patterns) {
            try {
                val parsed = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(clean)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private companion object {
        const val TAG = "ReceiptScanner"
        const val MAX_IMAGE_DIM = 1280
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
        )
    }
}
