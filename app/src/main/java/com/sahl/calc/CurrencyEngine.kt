package com.sahl.calc

import android.content.Context
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Snapshot of currency exchange rates normalized to USD = 1.0.
 */
data class CurrencyRatesSnapshot(
    val baseCode: String,
    val rates: Map<String, Double>,
    val updatedAtUnixSec: Long,
    val cachedAtMs: Long,
    val isLiveCache: Boolean,
)

/**
 * Pure JSON parser & converter for open.er-api.com (zero API key, offline-cacheable).
 */
object CurrencyEngine {
    const val ENDPOINT_URL = "https://open.er-api.com/v6/latest/USD"
    val PINNED_DEFAULTS = listOf("QAR", "EGP", "USD", "SAR", "AED", "EUR", "GBP")

    private val MC = MathContext.DECIMAL128

    /** Built-in baseline rates so the converter is usable immediately even before the first network fetch. */
    val FALLBACK_RATES: Map<String, Double> = linkedMapOf(
        "USD" to 1.0,
        "QAR" to 3.64,
        "EGP" to 49.50,
        "SAR" to 3.75,
        "AED" to 3.6725,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "KWD" to 0.307,
        "BHD" to 0.376,
        "OMR" to 0.3845,
        "JOD" to 0.709,
        "TRY" to 34.80,
        "JPY" to 153.0,
        "CNY" to 7.24,
        "INR" to 84.50,
        "CAD" to 1.40,
        "AUD" to 1.54,
        "CHF" to 0.88,
        "MAD" to 9.95,
        "SDG" to 601.0,
        "LBP" to 89500.0,
        "IQD" to 1310.0,
        "SYP" to 13000.0,
        "YER" to 250.0,
        "TND" to 3.12,
        "DZD" to 133.5,
        "LYD" to 4.86,
        "PKR" to 278.0,
        "IDR" to 15850.0,
        "MYR" to 4.45,
    )

    private val NAMES_EN: Map<String, String> = mapOf(
        "USD" to "US Dollar", "QAR" to "Qatari Riyal", "EGP" to "Egyptian Pound",
        "SAR" to "Saudi Riyal", "AED" to "UAE Dirham", "EUR" to "Euro",
        "GBP" to "British Pound", "KWD" to "Kuwaiti Dinar", "BHD" to "Bahraini Dinar",
        "OMR" to "Omani Rial", "JOD" to "Jordanian Dinar", "TRY" to "Turkish Lira",
        "JPY" to "Japanese Yen", "CNY" to "Chinese Yuan", "INR" to "Indian Rupee",
        "CAD" to "Canadian Dollar", "AUD" to "Australian Dollar", "CHF" to "Swiss Franc",
        "MAD" to "Moroccan Dirham", "TND" to "Tunisian Dinar", "DZD" to "Algerian Dinar",
        "LYD" to "Libyan Dinar", "SDG" to "Sudanese Pound", "IQD" to "Iraqi Dinar",
        "LBP" to "Lebanese Pound", "SYP" to "Syrian Pound", "YER" to "Yemeni Rial",
        "PKR" to "Pakistani Rupee", "IDR" to "Indonesian Rupiah", "MYR" to "Malaysian Ringgit",
        "SGD" to "Singapore Dollar", "HKD" to "Hong Kong Dollar", "KRW" to "South Korean Won",
        "SEK" to "Swedish Krona", "NOK" to "Norwegian Krone", "DKK" to "Danish Krone",
        "PLN" to "Polish Zloty", "ZAR" to "South African Rand", "BRL" to "Brazilian Real",
        "MXN" to "Mexican Peso", "RUB" to "Russian Ruble", "NZD" to "New Zealand Dollar",
        "THB" to "Thai Baht", "PHP" to "Philippine Peso", "VND" to "Vietnamese Dong",
        "BDT" to "Bangladeshi Taka", "NGN" to "Nigerian Naira", "KES" to "Kenyan Shilling",
        "GHS" to "Ghanaian Cedi", "ILS" to "Israeli Shekel",
    )

    private val NAMES_AR: Map<String, String> = mapOf(
        "USD" to "دولار أمريكي", "QAR" to "ريال قطري", "EGP" to "جنيه مصري",
        "SAR" to "ريال سعودي", "AED" to "درهم إماراتي", "EUR" to "يورو",
        "GBP" to "جنيه إسترليني", "KWD" to "دينار كويتي", "BHD" to "دينار بحريني",
        "OMR" to "ريال عُماني", "JOD" to "دينار أردني", "TRY" to "ليرة تركية",
        "JPY" to "ين ياباني", "CNY" to "يوان صيني", "INR" to "روبية هندية",
        "CAD" to "دولار كندي", "AUD" to "دولار أسترالي", "CHF" to "فرنك سويسري",
        "MAD" to "درهم مغربي", "TND" to "دينار تونسي", "DZD" to "دينار جزائري",
        "LYD" to "دينار ليبي", "SDG" to "جنيه سوداني", "IQD" to "دينار عراقي",
        "LBP" to "ليرة لبنانية", "SYP" to "ليرة سورية", "YER" to "ريال يمني",
        "PKR" to "روبية باكستانية", "IDR" to "روبية إندونيسية", "MYR" to "رينغيت ماليزي",
        "SGD" to "دولار سنغافوري", "HKD" to "دولار هونغ كونغ", "KRW" to "وون كوري",
        "SEK" to "كرونة سويدية", "NOK" to "كرونة نرويجية", "DKK" to "كرونة دنماركية",
        "PLN" to "زلوتي بولندي", "ZAR" to "راند جنوب أفريقي", "BRL" to "ريال برازيلي",
        "MXN" to "بيزو مكسيكي", "RUB" to "روبل روسي", "NZD" to "دولار نيوزيلندي",
        "THB" to "بات تايلاندي", "PHP" to "بيزو فلبيني", "VND" to "دونغ فيتنامي",
        "BDT" to "تاكا بنغلاديشية", "NGN" to "نايرا نيجيرية", "KES" to "شلن كيني",
    )

    private val SYMBOLS: Map<String, String> = mapOf(
        "USD" to "$",
        "EUR" to "€",
        "GBP" to "£",
        "QAR" to "ر.ق",
        "EGP" to "ج.م",
        "SAR" to "ر.س",
        "AED" to "د.إ",
        "KWD" to "د.ك",
        "BHD" to "د.ب",
        "OMR" to "ر.ع",
        "JOD" to "د.أ",
        "JPY" to "¥",
        "CNY" to "¥",
        "TRY" to "₺",
        "INR" to "₹",
        "CHF" to "CHF",
    )

    fun currencySymbol(code: String): String =
        SYMBOLS[code.uppercase()] ?: code.uppercase()

    fun currencyName(code: String, isArabic: Boolean): String =
        (if (isArabic) NAMES_AR[code] else NAMES_EN[code]) ?: NAMES_EN[code] ?: code

    /** Parses an `open.er-api.com` JSON response payload into a [CurrencyRatesSnapshot]. */
    fun parseRatesJson(json: String, cachedAtMs: Long = System.currentTimeMillis()): CurrencyRatesSnapshot? {
        return runCatching {
            val obj = JSONObject(json)
            if (obj.optString("result") != "success") return null
            val ratesObj = obj.optJSONObject("rates") ?: return null
            val map = linkedMapOf<String, Double>()
            val keys = ratesObj.keys()
            while (keys.hasNext()) {
                val code = keys.next().uppercase()
                val value = ratesObj.optDouble(code, Double.NaN)
                if (!value.isNaN() && !value.isInfinite() && value > 0.0) {
                    map[code] = value
                }
            }
            if (map.isEmpty() || !map.containsKey("USD")) return null
            val base = obj.optString("base_code", "USD").uppercase()
            val updatedUnix = obj.optLong("time_last_update_unix", 0L)
            CurrencyRatesSnapshot(
                baseCode = base,
                rates = map,
                updatedAtUnixSec = updatedUnix,
                cachedAtMs = cachedAtMs,
                isLiveCache = true,
            )
        }.getOrNull()
    }

    /** Returns cached snapshot if valid; otherwise returns bundled fallback rates. */
    fun resolveSnapshot(cachedJson: String?, cachedAtMs: Long): CurrencyRatesSnapshot {
        if (!cachedJson.isNullOrBlank()) {
            parseRatesJson(cachedJson, cachedAtMs)?.let { return it }
        }
        return CurrencyRatesSnapshot(
            baseCode = "USD",
            rates = FALLBACK_RATES,
            updatedAtUnixSec = 0L,
            cachedAtMs = 0L,
            isLiveCache = false,
        )
    }

    /** Converts [amount] from [fromCode] to [toCode] using USD-normalized [rates]. */
    fun convert(amount: BigDecimal, fromCode: String, toCode: String, rates: Map<String, Double>): BigDecimal? {
        if (fromCode.equals(toCode, ignoreCase = true)) return amount
        val fromRate = rates[fromCode.uppercase()] ?: return null
        val toRate = rates[toCode.uppercase()] ?: return null
        if (fromRate <= 0.0 || toRate <= 0.0) return null
        val usd = amount.divide(BigDecimal.valueOf(fromRate), MC)
        return usd.multiply(BigDecimal.valueOf(toRate), MC)
    }

    /**
     * Converts [amount] using [customDirectRate] if provided and positive;
     * otherwise falls back to standard cross-rate conversion via [rates].
     */
    fun convertWithOverride(
        amount: BigDecimal,
        fromCode: String,
        toCode: String,
        rates: Map<String, Double>,
        customDirectRate: BigDecimal?,
    ): BigDecimal? {
        if (fromCode.equals(toCode, ignoreCase = true)) return amount
        if (customDirectRate != null && customDirectRate > BigDecimal.ZERO) {
            return amount.multiply(customDirectRate, MC)
        }
        return convert(amount, fromCode, toCode, rates)
    }

    /** Filters currency codes by ISO code or localized name query, prioritizing pinned defaults. */
    fun filterCurrencies(
        availableCodes: Collection<String>,
        query: String,
        isArabic: Boolean,
        pinned: List<String> = PINNED_DEFAULTS,
    ): List<String> {
        val q = query.trim().lowercase()
        val pinnedSet = pinned.toSet()
        val sorted = availableCodes.distinct().sortedWith(
            compareBy<String> { if (it in pinnedSet) pinned.indexOf(it) else Int.MAX_VALUE }
                .thenBy { it },
        )
        if (q.isEmpty()) return sorted
        return sorted.filter { code ->
            code.lowercase().contains(q) ||
                currencyName(code, false).lowercase().contains(q) ||
                currencyName(code, isArabic).lowercase().contains(q)
        }
    }

    /** Fetches raw JSON from open.er-api.com (blocking; call off main thread). */
    fun fetchLatestJson(endpoint: String = ENDPOINT_URL, timeoutMs: Int = 8000): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

/** SharedPreferences cache wrapper for CurrencyEngine. */
object CurrencyCacheStore {
    private const val KEY_JSON = "currency_rates_json"
    private const val KEY_TS = "currency_rates_ts_ms"
    private const val KEY_FROM = "currency_from"
    private const val KEY_TO = "currency_to"
    private const val KEY_PINNED = "currency_pinned_csv"
    private const val KEY_CUSTOM_RATE_PREFIX = "currency_custom_rate_"

    fun load(ctx: Context): CurrencyRatesSnapshot {
        val prefs = SahlUi.prefs(ctx)
        return CurrencyEngine.resolveSnapshot(
            prefs.getString(KEY_JSON, null),
            prefs.getLong(KEY_TS, 0L),
        )
    }

    fun saveJson(ctx: Context, json: String, nowMs: Long = System.currentTimeMillis()): CurrencyRatesSnapshot? {
        val parsed = CurrencyEngine.parseRatesJson(json, nowMs) ?: return null
        SahlUi.prefs(ctx).edit()
            .putString(KEY_JSON, json)
            .putLong(KEY_TS, nowMs)
            .apply()
        return parsed
    }

    fun fromCode(ctx: Context): String = SahlUi.prefs(ctx).getString(KEY_FROM, "USD") ?: "USD"
    fun toCode(ctx: Context): String = SahlUi.prefs(ctx).getString(KEY_TO, "EGP") ?: "EGP"

    fun savePair(ctx: Context, from: String, to: String) {
        SahlUi.prefs(ctx).edit()
            .putString(KEY_FROM, from.uppercase())
            .putString(KEY_TO, to.uppercase())
            .apply()
    }

    fun loadPinned(ctx: Context): List<String> {
        val raw = SahlUi.prefs(ctx).getString(KEY_PINNED, null) ?: return CurrencyEngine.PINNED_DEFAULTS
        val list = raw.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
        return list.ifEmpty { CurrencyEngine.PINNED_DEFAULTS }
    }

    fun isPinned(ctx: Context, code: String): Boolean =
        code.uppercase() in loadPinned(ctx)

    /** Toggles pinned state of [code]. Returns true if now pinned, false if unpinned. */
    fun togglePinned(ctx: Context, code: String): Boolean {
        val upper = code.uppercase()
        val current = loadPinned(ctx).toMutableList()
        val nowPinned = if (current.contains(upper)) {
            current.remove(upper)
            false
        } else {
            current.add(0, upper)
            true
        }
        SahlUi.prefs(ctx).edit().putString(KEY_PINNED, current.joinToString(",")).apply()
        return nowPinned
    }

    private fun customRateKey(from: String, to: String): String =
        "${KEY_CUSTOM_RATE_PREFIX}${from.uppercase()}_${to.uppercase()}"

    fun getCustomRate(ctx: Context, from: String, to: String): BigDecimal? {
        val raw = SahlUi.prefs(ctx).getString(customRateKey(from, to), null) ?: return null
        return runCatching { BigDecimal(raw) }.getOrNull()?.takeIf { it > BigDecimal.ZERO }
    }

    fun setCustomRate(ctx: Context, from: String, to: String, rate: BigDecimal?) {
        val editor = SahlUi.prefs(ctx).edit()
        val key = customRateKey(from, to)
        if (rate == null || rate <= BigDecimal.ZERO) {
            editor.remove(key)
        } else {
            editor.putString(key, rate.toPlainString())
        }
        editor.apply()
    }

    fun clearCustomRate(ctx: Context, from: String, to: String) {
        SahlUi.prefs(ctx).edit().remove(customRateKey(from, to)).apply()
    }
}
