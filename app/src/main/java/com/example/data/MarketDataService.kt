package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ExchangeRates(
    val usdToTry: Double = 0.0,
    val eurToTry: Double = 0.0,
    val updatedAtMillis: Long = 0L,
) {
    val hasValidRates: Boolean
        get() = usdToTry > 0.0 && eurToTry > 0.0

    fun toTry(amount: Double, currency: CurrencyOption): Double? = when (currency) {
        CurrencyOption.TRY -> amount
        CurrencyOption.USD -> if (usdToTry > 0.0) amount * usdToTry else null
        CurrencyOption.EUR -> if (eurToTry > 0.0) amount * eurToTry else null
    }

    fun convert(amount: Double, from: CurrencyOption, to: CurrencyOption): Double {
        if (from == to) return amount
        if (!hasValidRates) return amount
        val inTry = toTry(amount, from) ?: return amount
        return when (to) {
            CurrencyOption.TRY -> inTry
            CurrencyOption.USD -> inTry / usdToTry
            CurrencyOption.EUR -> inTry / eurToTry
        }
    }
}

data class BistQuote(
    val ticker: String,
    val priceTry: Double,
    val currency: String = "TRY",
)

class MarketDataService(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun loadCachedRates(): ExchangeRates {
        val usd = prefs.getString(KEY_USD_TRY, null)?.toDoubleOrNull() ?: 0.0
        val eur = prefs.getString(KEY_EUR_TRY, null)?.toDoubleOrNull() ?: 0.0
        val updated = prefs.getLong(KEY_UPDATED_AT, 0L)
        return ExchangeRates(usdToTry = usd, eurToTry = eur, updatedAtMillis = updated)
    }

    suspend fun fetchLiveExchangeRates(): Result<ExchangeRates> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://open.er-api.com/v6/latest/TRY")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("Kur bilgisi alınamadı (${response.code})."))
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val rates = json.getJSONObject("rates")
                val tryToUsd = rates.optDouble("USD", 0.0)
                val tryToEur = rates.optDouble("EUR", 0.0)
                if (tryToUsd <= 0.0 || tryToEur <= 0.0) {
                    return@withContext Result.failure(Exception("Kur verisi geçersiz."))
                }
                val now = System.currentTimeMillis()
                val result = ExchangeRates(
                    usdToTry = 1.0 / tryToUsd,
                    eurToTry = 1.0 / tryToEur,
                    updatedAtMillis = now,
                )
                prefs.edit()
                    .putString(KEY_USD_TRY, result.usdToTry.toString())
                    .putString(KEY_EUR_TRY, result.eurToTry.toString())
                    .putLong(KEY_UPDATED_AT, now)
                    .apply()
                Result.success(result)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch live exchange rates", e)
            Result.failure(e)
        }
    }

    suspend fun fetchBistQuote(rawTicker: String): Result<BistQuote> = withContext(Dispatchers.IO) {
        val cleanTicker = rawTicker.trim().uppercase()
            .removePrefix("BIST:")
            .removeSuffix(".IS")
            .replace(Regex("[^A-Z0-9]"), "")
        if (cleanTicker.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Lütfen geçerli bir BIST hisse kodu girin."))
        }
        try {
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/$cleanTicker.IS?interval=1d&range=1d"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("$cleanTicker fiyatı alınamadı (${response.code})."))
                }
                val body = response.body?.string().orEmpty()
                val meta = JSONObject(body)
                    .getJSONObject("chart")
                    .getJSONArray("result")
                    .getJSONObject(0)
                    .getJSONObject("meta")
                val price = meta.optDouble("regularMarketPrice", 0.0)
                if (!price.isFinite() || price <= 0.0) {
                    return@withContext Result.failure(Exception("$cleanTicker için güncel fiyat bulunamadı."))
                }
                Result.success(BistQuote(ticker = cleanTicker, priceTry = price))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch BIST quote for $cleanTicker", e)
            Result.failure(Exception("Borsa İstanbul fiyatı alınamadı. Fiyatı manuel girebilirsiniz.", e))
        }
    }

    companion object {
        private const val TAG = "MarketData"
        private const val PREFS_NAME = "cuzdanim_exchange_rates"
        private const val KEY_USD_TRY = "usd_try"
        private const val KEY_EUR_TRY = "eur_try"
        private const val KEY_UPDATED_AT = "updated_at"
    }
}
