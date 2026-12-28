package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL

data class LiveRateFetchResult(
    val success: Boolean,
    val baseCode: String,
    val ratesToBase: Map<String, String> = emptyMap(), // fromCode -> decimal string (1 fromCode = ? baseCode)
    val ratesFromBase: Map<String, String> = emptyMap(), // toCode -> decimal string (1 baseCode = ? toCode)
    val source: String = "",
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val error: String? = null
)

/**
 * Fetches live market currency exchange rates from open, keyless public FX endpoints
 * (primary: open.er-api.com, fallback: api.frankfurter.app).
 * Gracefully returns failure when offline so the app continues using cached local rates.
 */
object LiveRateFetcher {

    private val priorityCodes = setOf(
        "USD", "EUR", "GBP", "BDT", "INR", "SAR", "AED", "QAR", "KWD", "OMR", "BHD",
        "MYR", "SGD", "JPY", "CNY", "KRW", "AUD", "CAD", "CHF", "TRY", "THB", "IDR",
        "PHP", "PKR", "NPR", "LKR", "NZD", "SEK", "NOK", "DKK", "ZAR", "BRL", "MXN"
    )

    suspend fun fetchRates(baseCurrency: String): LiveRateFetchResult = withContext(Dispatchers.IO) {
        val base = baseCurrency.uppercase().trim().ifBlank { "BDT" }
        val primary = tryEndpoint("https://open.er-api.com/v6/latest/$base", base, "open.er-api.com")
        if (primary.success) return@withContext primary
        val fallback = tryEndpoint("https://api.frankfurter.app/latest?from=$base", base, "frankfurter.app")
        if (fallback.success) return@withContext fallback
        primary.copy(error = fallback.error ?: primary.error ?: "Offline or unreachable")
    }

    private fun tryEndpoint(urlStr: String, base: String, sourceLabel: String): LiveRateFetchResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6500
                readTimeout = 6500
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return LiveRateFetchResult(false, base, source = sourceLabel, error = "HTTP $code")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val ratesObj = json.optJSONObject("rates")
                ?: return LiveRateFetchResult(false, base, source = sourceLabel, error = "Invalid response")

            val fromBaseMap = mutableMapOf<String, String>()
            val toBaseMap = mutableMapOf<String, String>()
            val keys = ratesObj.keys()
            while (keys.hasNext()) {
                val k = keys.next().uppercase()
                if (k == base || k !in priorityCodes) continue
                val d = ratesObj.optDouble(k, Double.NaN)
                if (d.isFinite() && d > 0.0) {
                    val bdFromBase = BigDecimal.valueOf(d).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
                    fromBaseMap[k] = bdFromBase.toPlainString()
                    val inv = BigDecimal.ONE.divide(BigDecimal.valueOf(d), 6, RoundingMode.HALF_UP).stripTrailingZeros()
                    toBaseMap[k] = inv.toPlainString()
                }
            }
            if (fromBaseMap.isEmpty()) {
                LiveRateFetchResult(false, base, source = sourceLabel, error = "No rates parsed")
            } else {
                LiveRateFetchResult(
                    success = true,
                    baseCode = base,
                    ratesToBase = toBaseMap,
                    ratesFromBase = fromBaseMap,
                    source = sourceLabel,
                    fetchedAtMs = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            LiveRateFetchResult(false, base, source = sourceLabel, error = e.message ?: "Network error")
        } finally {
            conn?.disconnect()
        }
    }
}
