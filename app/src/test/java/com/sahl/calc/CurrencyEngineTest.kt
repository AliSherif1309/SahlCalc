package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CurrencyEngineTest {

    private val sampleJson = """
        {
          "result": "success",
          "base_code": "USD",
          "time_last_update_unix": 1735084800,
          "rates": {
            "USD": 1,
            "QAR": 3.64,
            "EGP": 50.0,
            "SAR": 3.75,
            "AED": 3.6725,
            "EUR": 0.95,
            "GBP": 0.80,
            "JPY": 157.0
          }
        }
    """.trimIndent()

    @Test fun parsesValidOpenErApiJson() {
        val snap = CurrencyEngine.parseRatesJson(sampleJson, cachedAtMs = 123456L)
        assertNotNull(snap)
        snap!!
        assertTrue(snap.isLiveCache)
        assertEquals("USD", snap.baseCode)
        assertEquals(1735084800L, snap.updatedAtUnixSec)
        assertEquals(123456L, snap.cachedAtMs)
        assertEquals(50.0, snap.rates["EGP"]!!, 1e-9)
        assertEquals(3.64, snap.rates["QAR"]!!, 1e-9)
    }

    @Test fun rejectsErrorOrMalformedJson() {
        assertNull(CurrencyEngine.parseRatesJson("""{"result":"error","rates":{}}"""))
        assertNull(CurrencyEngine.parseRatesJson("""{"result":"success","rates":{"EUR":0.9}}""")) // missing USD
        assertNull(CurrencyEngine.parseRatesJson("not-json"))
    }

    @Test fun fallsBackToBundledRatesWhenCacheMissingOrCorrupt() {
        val fromNull = CurrencyEngine.resolveSnapshot(null, 0L)
        assertFalse(fromNull.isLiveCache)
        assertTrue(CurrencyEngine.PINNED_DEFAULTS.all { it in fromNull.rates })

        val fromCorrupt = CurrencyEngine.resolveSnapshot("{broken", 999L)
        assertFalse(fromCorrupt.isLiveCache)
        assertTrue(fromCorrupt.rates.containsKey("QAR"))
        assertTrue(fromCorrupt.rates.containsKey("EGP"))

        val fromValid = CurrencyEngine.resolveSnapshot(sampleJson, 555L)
        assertTrue(fromValid.isLiveCache)
        assertEquals(50.0, fromValid.rates["EGP"]!!, 1e-9)
    }

    @Test fun crossRateConversionsAreAccurate() {
        val snap = CurrencyEngine.parseRatesJson(sampleJson)!!
        val usdToEgp = CurrencyEngine.convert(BigDecimal("100"), "USD", "EGP", snap.rates)!!
        assertEquals(5000.0, usdToEgp.toDouble(), 1e-6)

        val eurToGbp = CurrencyEngine.convert(BigDecimal("95"), "EUR", "GBP", snap.rates)!!
        assertEquals(80.0, eurToGbp.toDouble(), 1e-6)

        val identity = CurrencyEngine.convert(BigDecimal("42.5"), "QAR", "QAR", snap.rates)!!
        assertEquals(0, identity.compareTo(BigDecimal("42.5")))

        assertNull(CurrencyEngine.convert(BigDecimal("10"), "USD", "ZZZ", snap.rates))
    }

    @Test fun searchPrioritizesPinnedDefaultsAndMatchesNames() {
        val codes = listOf("JPY", "EUR", "USD", "QAR", "GBP", "AED", "SAR", "EGP", "CAD")
        val all = CurrencyEngine.filterCurrencies(codes, "", isArabic = false)
        assertEquals(CurrencyEngine.PINNED_DEFAULTS, all.take(CurrencyEngine.PINNED_DEFAULTS.size))

        val byCode = CurrencyEngine.filterCurrencies(codes, "qar", isArabic = false)
        assertEquals(listOf("QAR"), byCode)

        val byArabicName = CurrencyEngine.filterCurrencies(codes, "قطري", isArabic = true)
        assertEquals(listOf("QAR"), byArabicName)
    }

    @Test fun currencySymbolsAndCustomRateOverride() {
        assertEquals("$", CurrencyEngine.currencySymbol("USD"))
        assertEquals("ج.م", CurrencyEngine.currencySymbol("EGP"))
        assertEquals("ر.ق", CurrencyEngine.currencySymbol("QAR"))
        assertEquals("XYZ", CurrencyEngine.currencySymbol("xyz"))

        val snap = CurrencyEngine.parseRatesJson(sampleJson)!!
        val overridden = CurrencyEngine.convertWithOverride(
            BigDecimal("10"), "USD", "EGP", snap.rates, BigDecimal("52.5"),
        )!!
        assertEquals(525.0, overridden.toDouble(), 1e-6)

        val fallback = CurrencyEngine.convertWithOverride(
            BigDecimal("10"), "USD", "EGP", snap.rates, null,
        )!!
        assertEquals(500.0, fallback.toDouble(), 1e-6)
    }
}
