package com.ledgur.app.fx

import com.ledgur.app.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL

data class FxState(
    /** Units of each currency per 1 USD. */
    val perUsd: Map<String, Double> = mapOf("USD" to 1.0),
    val updatedAt: Long = 0L,
    val lastError: String? = null,
)

/**
 * Exchange rates and crypto prices.
 *  - Fiat: Frankfurter (free, no key, central-bank data) - https://frankfurter.dev
 *  - Crypto: CoinGecko simple price endpoint. Stablecoins fall back to a 1:1 USD peg if it fails.
 * Only public rates are downloaded. Nothing about your transactions is ever sent.
 */
class FxRates(private val prefs: Prefs) {

    private val _state = MutableStateFlow(load())
    val state: StateFlow<FxState> = _state.asStateFlow()

    /** CoinGecko API id -> currency code used in LedgUR. */
    private val cryptoIds = mapOf(
        "tether" to "USDT",
        "usd-coin" to "USDC",
        "plasma" to "XPL",
        "bitcoin" to "BTC",
        "ethereum" to "ETH",
    )

    private fun load(): FxState {
        val json = prefs.fxJson
        if (json.isBlank()) return FxState(perUsd = defaultPegs())
        return try {
            val o = JSONObject(json)
            val map = HashMap<String, Double>()
            o.keys().forEach { k -> map[k] = o.getDouble(k) }
            FxState(perUsd = defaultPegs() + map, updatedAt = prefs.fxUpdatedAt)
        } catch (e: Exception) {
            FxState(perUsd = defaultPegs())
        }
    }

    private fun defaultPegs() = mapOf("USD" to 1.0, "USDT" to 1.0, "USDC" to 1.0)

    /** Blocking - call from Dispatchers.IO. */
    fun refreshIfStale(maxAgeMs: Long = 12 * 60 * 60 * 1000L) {
        if (System.currentTimeMillis() - _state.value.updatedAt > maxAgeMs) refresh()
    }

    /** Blocking - call from Dispatchers.IO. Returns null on success or an error message. */
    fun refresh(): String? {
        val map = HashMap<String, Double>(defaultPegs())
        val errors = ArrayList<String>()

        // Fiat
        val fiat = fetchFiat("https://api.frankfurter.dev/v1/latest?base=USD")
            ?: fetchFiat("https://api.frankfurter.app/latest?from=USD")
        if (fiat == null) errors.add("fiat rates unavailable") else map.putAll(fiat)
        map["USD"] = 1.0

        // Crypto
        try {
            val ids = cryptoIds.keys.joinToString(",")
            val key = prefs.coingeckoKey
            val url = "https://api.coingecko.com/api/v3/simple/price?ids=$ids&vs_currencies=usd" +
                if (key.isNotBlank()) "&x_cg_demo_api_key=$key" else ""
            val o = JSONObject(httpGet(url))
            for ((id, code) in cryptoIds) {
                val usdPrice = o.optJSONObject(id)?.optDouble("usd", Double.NaN) ?: Double.NaN
                if (!usdPrice.isNaN() && usdPrice > 0) map[code] = 1.0 / usdPrice
            }
        } catch (e: Exception) {
            errors.add("crypto prices unavailable (${e.javaClass.simpleName})")
        }

        val ok = fiat != null
        val error = if (errors.isEmpty()) null else errors.joinToString("; ")
        if (ok) {
            val o = JSONObject()
            map.forEach { (k, v) -> o.put(k, v) }
            prefs.fxJson = o.toString()
            val now = System.currentTimeMillis()
            prefs.fxUpdatedAt = now
            _state.value = FxState(perUsd = map, updatedAt = now, lastError = error)
        } else {
            _state.value = _state.value.copy(lastError = error)
        }
        return error
    }

    private fun fetchFiat(url: String): Map<String, Double>? = try {
        val o = JSONObject(httpGet(url))
        val rates = o.getJSONObject("rates")
        val map = HashMap<String, Double>()
        rates.keys().forEach { k -> map[k] = rates.getDouble(k) }
        if (map.isEmpty()) null else map
    } catch (e: Exception) {
        null
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "LedgUR/0.1 (personal Android app)")
            val code = conn.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun hasRate(code: String): Boolean = _state.value.perUsd.containsKey(code)

    /** Converts using the latest rates. Returns null if either currency is unknown. */
    fun convert(amount: BigDecimal, from: String, to: String): BigDecimal? {
        if (from == to) return amount
        val rates = _state.value.perUsd
        val f = rates[from] ?: return null
        val t = rates[to] ?: return null
        if (f == 0.0) return null
        return amount.multiply(BigDecimal(t / f), MathContext.DECIMAL64).setScale(8, RoundingMode.HALF_UP)
    }
}
