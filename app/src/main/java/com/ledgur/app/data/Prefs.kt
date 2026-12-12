package com.ledgur.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("ledgur_prefs", Context.MODE_PRIVATE)

    private val _homeCurrency = MutableStateFlow(sp.getString("home_currency", "USD") ?: "USD")
    val homeCurrency: StateFlow<String> = _homeCurrency.asStateFlow()

    fun setHomeCurrency(code: String) {
        sp.edit().putString("home_currency", code).apply()
        _homeCurrency.value = code
    }

    /** "system", "en", "zh-Hans" or "zh-Hant". */
    private val _language = MutableStateFlow(sp.getString("language", "system") ?: "system")
    val language: StateFlow<String> = _language.asStateFlow()

    fun setLanguage(code: String) {
        sp.edit().putString("language", code).apply()
        _language.value = code
    }

    var lockEnabled: Boolean
        get() = sp.getBoolean("lock_enabled", true)
        set(v) { sp.edit().putBoolean("lock_enabled", v).apply() }

    var smsCaptureEnabled: Boolean
        get() = sp.getBoolean("sms_capture", true)
        set(v) { sp.edit().putBoolean("sms_capture", v).apply() }

    /** Optional free CoinGecko "demo" key. Crypto prices are tried without a key first. */
    var coingeckoKey: String
        get() = sp.getString("coingecko_key", "") ?: ""
        set(v) { sp.edit().putString("coingecko_key", v.trim()).apply() }

    /** Units of each currency per 1 USD, stored as JSON. */
    var fxJson: String
        get() = sp.getString("fx_json", "") ?: ""
        set(v) { sp.edit().putString("fx_json", v).apply() }

    var fxUpdatedAt: Long
        get() = sp.getLong("fx_updated", 0L)
        set(v) { sp.edit().putLong("fx_updated", v).apply() }
}
