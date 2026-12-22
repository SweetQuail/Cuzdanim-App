package com.example.ai

import android.util.Log
import com.example.data.AccountRecord
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CATEGORY_TRANSFER
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.PaymentMethod
import com.example.data.TransactionType
import com.example.data.VoiceDraftTransaction
import com.example.data.VoiceParseResult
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class VoiceLedgerService {

    private val transactionItemSchema = Schema.obj(
        properties = mapOf(
            "tempId" to Schema.string(description = "Kayıt için geçici benzersiz kimlik"),
            "type" to Schema.enumeration(
                values = listOf("EXPENSE", "INCOME", "TRANSFER"),
                description = "İşlem türü",
            ),
            "amount" to Schema.double(description = "İşlem tutarı"),
            "currency" to Schema.enumeration(
                values = listOf("TRY", "USD", "EUR"),
                description = "Para birimi",
            ),
            "category" to Schema.string(description = "Konu / kategori adı"),
            "merchant" to Schema.string(description = "Nereden veya kimden bilgisi"),
            "paymentMethod" to Schema.enumeration(
                values = listOf("Nakit", "Kredi Kartı", "Banka Kartı", "Havale / EFT", "Diğer"),
                description = "Ödeme yöntemi",
            ),
            "accountName" to Schema.string(description = "Varsa eşleşen kaynak hesap adı"),
            "toAccountName" to Schema.string(description = "Transfer ise hedef hesap adı"),
            "dateTimeIso" to Schema.string(description = "İşlem tarih ve saati YYYY-MM-DD HH:mm formatında"),
            "stockTicker" to Schema.string(description = "BIST hisse kodu varsa örn THYAO"),
            "stockQuantity" to Schema.double(description = "BIST hisse lot adedi"),
            "stockUnitPrice" to Schema.double(description = "BIST hisse birim fiyatı"),
            "commission" to Schema.double(description = "Komisyon tutarı"),
            "note" to Schema.string(description = "Ek not veya ürün detayı"),
            "needsClarification" to Schema.boolean(description = "Eksik veya netleştirilmesi gereken bilgi varsa true"),
            "clarificationNote" to Schema.string(description = "Eksik bilginin kısa açıklaması"),
        ),
        optionalProperties = listOf(
            "accountName",
            "toAccountName",
            "dateTimeIso",
            "stockTicker",
            "stockQuantity",
            "stockUnitPrice",
            "commission",
            "note",
            "needsClarification",
            "clarificationNote",
        ),
    )

    private val voiceResponseSchema = Schema.obj(
        properties = mapOf(
            "assistantMessage" to Schema.string(description = "Kullanıcıya kısa Türkçe özet mesajı"),
            "missingInfoQuestions" to Schema.array(
                items = Schema.string(description = "Eksik detay varsa kullanıcıya sorulacak net Türkçe soru"),
                description = "Tamamlanması gereken detaylar için sorular",
            ),
            "transactions" to Schema.array(
                items = transactionItemSchema,
                description = "Çıkarılan veya güncellenen tüm gelir, gider ve transfer kayıtları",
            ),
        ),
        optionalProperties = listOf("missingInfoQuestions"),
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = voiceResponseSchema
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

    suspend fun parseVoiceOrText(
        audioBytes: ByteArray?,
        textCommand: String?,
        categories: List<CategoryOption>,
        accounts: List<AccountRecord>,
        defaultCurrency: CurrencyOption,
        existingDrafts: List<VoiceDraftTransaction>,
    ): Result<VoiceParseResult> {
        if (audioBytes == null && textCommand.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Ses kaydı veya metin talimatı bulunamadı."))
        }
        return try {
            val promptText = buildPromptText(
                textCommand = textCommand,
                categories = categories,
                accounts = accounts,
                defaultCurrency = defaultCurrency,
                existingDrafts = existingDrafts,
            )

            val prompt = content {
                if (audioBytes != null && audioBytes.isNotEmpty()) {
                    inlineData(audioBytes, "audio/mp4")
                }
                text(promptText)
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Ses kaydı çözümlenemedi. Lütfen tekrar deneyin."))
            }

            val parsed = parseJsonResult(
                jsonString = jsonString,
                categories = categories,
                accounts = accounts,
                defaultCurrency = defaultCurrency,
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice parse timed out", e)
            Result.failure(Exception("Sesli analiz zaman aşımına uğradı. Lütfen tekrar deneyin.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice parse failed", e)
            Result.failure(e)
        }
    }

    private fun buildPromptText(
        textCommand: String?,
        categories: List<CategoryOption>,
        accounts: List<AccountRecord>,
        defaultCurrency: CurrencyOption,
        existingDrafts: List<VoiceDraftTransaction>,
    ): String {
        val nowIso = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val expenseCats = categories.filter { it.type == TransactionType.EXPENSE }.joinToString(", ") { it.name }
        val incomeCats = categories.filter { it.type == TransactionType.INCOME }.joinToString(", ") { it.name }
        val accountsText = if (accounts.isEmpty()) {
            "Tanımlı hesap yok"
        } else {
            accounts.joinToString("; ") { "${it.name} (${it.parsedGroup.shortLabel}, ${it.currency})" }
        }

        val draftsJson = if (existingDrafts.isEmpty()) {
            "Yok"
        } else {
            val arr = JSONArray()
            existingDrafts.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("tempId", d.tempId)
                        put("type", d.type.name)
                        put("amount", d.amount)
                        put("currency", d.currency.code)
                        put("category", d.category)
                        put("merchant", d.merchant)
                        put("paymentMethod", d.paymentMethod)
                        d.accountName?.let { put("accountName", it) }
                        d.toAccountName?.let { put("toAccountName", it) }
                        put("dateTimeIso", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(d.dateTimeMillis)))
                        d.stockTicker?.let { put("stockTicker", it) }
                        d.stockQuantity?.let { put("stockQuantity", it) }
                        d.stockUnitPrice?.let { put("stockUnitPrice", it) }
                        d.commission?.let { put("commission", it) }
                        d.note?.let { put("note", it) }
                    }
                )
            }
            arr.toString()
        }

        return buildString {
            appendLine("Sen kişisel finans uygulaması Cüzdanım'ın Türkçe sesli işlem asistanısın.")
            appendLine("Şu anki yerel tarih ve saat: $nowIso")
            appendLine("Varsayılan para birimi: ${defaultCurrency.code}")
            appendLine("Gider kategorileri: $expenseCats")
            appendLine("Gelir kategorileri: $incomeCats")
            appendLine("Kullanıcının mevcut hesapları: $accountsText")
            appendLine("Ödeme yöntemleri: Nakit, Kredi Kartı, Banka Kartı, Havale / EFT, Diğer")
            appendLine()
            if (existingDrafts.isNotEmpty()) {
                appendLine("MEVCUT TASLAK KAYITLAR (JSON):")
                appendLine(draftsJson)
                appendLine("Kullanıcının yeni sesli veya yazılı mesajı bu mevcut taslakları düzenlemek, eksik soruları yanıtlamak, yeni kayıt eklemek veya bir kaydı silmek içindir.")
                appendLine("Güncellenmiş TÜM taslak listesini (korunan kayıtların tempId değerlerini koruyarak) transactions dizisinde geri döndür.")
            } else {
                appendLine("Kullanıcı tek konuşmada 1 veya 15'ten fazla farklı gelir, gider veya transfer işlemini saat saat ya da gün içinde yaptıkları olarak anlatabilir.")
                appendLine("Anlatılan HER BİR gelir, gider veya hesap transferini eksiksiz biçimde ayrı bir eleman olarak transactions dizisine ekle.")
            }
            appendLine()
            appendLine("Kurallar:")
            appendLine("1. Saat/tarih belirtildiyse (örn. 'sabah 9'da', 'saat 14:30', 'dün akşam') şu anki tarih ($nowIso) referans alınarak YYYY-MM-DD HH:mm üret; belirtilmediyse '$nowIso' kullan.")
            appendLine("2. Borsa İstanbul hissesi alımı (type='EXPENSE') veya satışı (type='INCOME') varsa kategoriyi '$CATEGORY_BIST_STOCK', stockTicker/stockQuantity/stockUnitPrice/commission alanlarını doldur.")
            appendLine("3. Hesaplar arası para gönderimi/aktarımı anlatıldıysa type='TRANSFER', category='$CATEGORY_TRANSFER', accountName ve toAccountName alanlarını doldur.")
            appendLine("4. Kullanıcı tutar, hangi hesap olduğu, kime/nereden olduğu gibi kritik bir detayı belirsiz bıraktıysa kaydı yine taslağa ekle ama needsClarification=true yap ve missingInfoQuestions listesinde kullanıcıya kısa, net Türkçe soru sor.")
            if (!textCommand.isNullOrBlank()) {
                appendLine()
                appendLine("Kullanıcının yazılı ek mesajı: $textCommand")
            }
            appendLine("Yalnızca şemaya uygun JSON döndür.")
        }
    }

    private fun parseJsonResult(
        jsonString: String,
        categories: List<CategoryOption>,
        accounts: List<AccountRecord>,
        defaultCurrency: CurrencyOption,
    ): VoiceParseResult {
        val json = JSONObject(jsonString)
        val assistantMessage = json.optString("assistantMessage").trim()
            .ifEmpty { "Taslak kayıtlar hazırlandı." }

        val questions = mutableListOf<String>()
        val qArray = json.optJSONArray("missingInfoQuestions")
        if (qArray != null) {
            for (i in 0 until qArray.length()) {
                val q = qArray.optString(i).trim()
                if (q.isNotEmpty()) questions += q
            }
        }

        val drafts = mutableListOf<VoiceDraftTransaction>()
        val txArray = json.optJSONArray("transactions")
        if (txArray != null) {
            for (i in 0 until txArray.length()) {
                val obj = txArray.optJSONObject(i) ?: continue
                val type = TransactionType.fromRaw(obj.optString("type", "EXPENSE"))
                val amount = obj.optDouble("amount", 0.0).let {
                    if (it.isFinite() && it >= 0.0) it else 0.0
                }
                val currency = CurrencyOption.fromCode(
                    obj.optString("currency").takeIf { it.isNotBlank() } ?: defaultCurrency.code
                )
                val rawCategory = obj.optString("category").trim()
                val resolvedCategory = resolveCategory(rawCategory, type, categories)
                val merchant = obj.optString("merchant").trim().take(100)
                val paymentMethod = PaymentMethod.fromLabel(obj.optString("paymentMethod", PaymentMethod.CASH.label)).label

                val rawAccountName = obj.optString("accountName").trim().takeIf { it.isNotEmpty() }
                val matchedAccount = rawAccountName?.let { name ->
                    accounts.firstOrNull { it.name.equals(name, ignoreCase = true) }
                        ?: accounts.firstOrNull { it.name.contains(name, ignoreCase = true) || name.contains(it.name, ignoreCase = true) }
                }

                val rawToAccountName = obj.optString("toAccountName").trim().takeIf { it.isNotEmpty() }
                val matchedToAccount = rawToAccountName?.let { name ->
                    accounts.firstOrNull { it.name.equals(name, ignoreCase = true) }
                        ?: accounts.firstOrNull { it.name.contains(name, ignoreCase = true) || name.contains(it.name, ignoreCase = true) }
                }

                val dateMillis = parseDateIso(obj.optString("dateTimeIso")) ?: System.currentTimeMillis()
                val stockTicker = obj.optString("stockTicker").trim().uppercase().takeIf { it.isNotEmpty() }
                val stockQty = obj.optDouble("stockQuantity", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                val stockUnitPrice = obj.optDouble("stockUnitPrice", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                val commission = obj.optDouble("commission", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
                val note = obj.optString("note").trim().takeIf { it.isNotEmpty() }
                val clarificationNote = obj.optString("clarificationNote").trim().takeIf { it.isNotEmpty() }
                val needsClarification = obj.optBoolean("needsClarification", false) || amount <= 0.0

                val tempId = obj.optString("tempId").trim().ifEmpty { UUID.randomUUID().toString() }

                drafts += VoiceDraftTransaction(
                    tempId = tempId,
                    type = type,
                    amount = amount,
                    currency = currency,
                    category = resolvedCategory,
                    merchant = merchant.ifEmpty {
                        if (type == TransactionType.TRANSFER) "Hesap Transferi" else resolvedCategory
                    },
                    paymentMethod = paymentMethod,
                    accountId = matchedAccount?.id,
                    accountName = matchedAccount?.name ?: rawAccountName,
                    toAccountId = matchedToAccount?.id,
                    toAccountName = matchedToAccount?.name ?: rawToAccountName,
                    dateTimeMillis = dateMillis,
                    stockTicker = stockTicker,
                    stockQuantity = stockQty,
                    stockUnitPrice = stockUnitPrice,
                    commission = commission,
                    note = note,
                    needsClarification = needsClarification,
                    clarificationNote = clarificationNote ?: if (amount <= 0.0) "Tutar belirtilmedi." else null,
                )
            }
        }

        return VoiceParseResult(
            assistantMessage = assistantMessage,
            missingInfoQuestions = questions.distinct(),
            drafts = drafts,
        )
    }

    private fun resolveCategory(
        raw: String,
        type: TransactionType,
        categories: List<CategoryOption>,
    ): String {
        if (type == TransactionType.TRANSFER) return CATEGORY_TRANSFER
        val matchingType = categories.filter { it.type == type }
        val exact = matchingType.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        if (exact != null) return exact.name
        val fuzzy = matchingType.firstOrNull {
            raw.isNotEmpty() && (it.name.contains(raw, ignoreCase = true) || raw.contains(it.name, ignoreCase = true))
        }
        if (fuzzy != null) return fuzzy.name
        return if (type == TransactionType.INCOME) "Diğer Gelir" else "Diğer Gider"
    }

    private fun parseDateIso(raw: String?): Long? {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val patterns = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd", "dd.MM.yyyy HH:mm", "dd.MM.yyyy")
        for (pattern in patterns) {
            try {
                val parsed = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(clean)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // next pattern
            }
        }
        return null
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary voice model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary voice model hit transient error; falling back", e)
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

    private companion object {
        const val TAG = "VoiceLedgerService"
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
