package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class CoreHelpersTest {

    @Test fun numeralFormattingWesternAndEastern() {
        assertEquals("1,234.5", NumeralFormatter.format(BigDecimal("1234.500"), NumeralStyle.WESTERN))
        assertEquals("١,٢٣٤.٥", NumeralFormatter.format(BigDecimal("1234.500"), NumeralStyle.EASTERN))
        assertEquals("0", NumeralFormatter.format(BigDecimal("-0.00"), NumeralStyle.WESTERN))
        assertEquals("−٤٢", NumeralFormatter.format(BigDecimal("-42"), NumeralStyle.EASTERN))
        assertEquals("123.45", NumeralFormatter.toAsciiDigits("١٢٣٫٤٥"))
        assertEquals("1,250.00", NumeralFormatter.formatMoney(BigDecimal("1250"), NumeralStyle.WESTERN))
        assertEquals("١,٢٥٠.٠٠", NumeralFormatter.formatMoney(BigDecimal("1250"), NumeralStyle.EASTERN))
    }

    @Test fun percentageAndDiscountVat() {
        assertEquals(0, PercentageCalculator.percentOf(BigDecimal("15"), BigDecimal("200")).compareTo(BigDecimal("30")))
        val up = PercentageCalculator.percentChange(BigDecimal("100"), BigDecimal("125"))
        assertEquals(0, up.delta.compareTo(BigDecimal("25")))
        assertEquals(0, up.percentChange!!.compareTo(BigDecimal("25")))
        val down = PercentageCalculator.percentChange(BigDecimal("200"), BigDecimal("150"))
        assertEquals(0, down.delta.compareTo(BigDecimal("-50")))
        assertEquals(0, down.percentChange!!.compareTo(BigDecimal("-25")))
        assertNull(PercentageCalculator.percentChange(BigDecimal.ZERO, BigDecimal("50")).percentChange)

        val disc = PercentageCalculator.discountAndVat(BigDecimal("200"), BigDecimal("20"), BigDecimal("15"))
        assertEquals(0, disc.discountAmount.compareTo(BigDecimal("40")))
        assertEquals(0, disc.subtotalAfterDiscount.compareTo(BigDecimal("160")))
        assertEquals(0, disc.vatAmount.compareTo(BigDecimal("24")))
        assertEquals(0, disc.finalPrice.compareTo(BigDecimal("184")))
    }

    @Test fun historyStoreCapsAt100AndRoundTrips() {
        var list = emptyList<HistoryEntry>()
        for (i in 1..120) {
            list = HistoryStore.prependAndTrim(list, HistoryEntry("$i+1", "${i + 1}", i.toLong()))
        }
        assertEquals(HistoryStore.MAX_ENTRIES, list.size)
        assertEquals("120+1", list.first().expression)
        assertEquals("21+1", list.last().expression)
        val encoded = HistoryStore.encode(list)
        val decoded = HistoryStore.decode(encoded)
        assertEquals(list, decoded)
    }

    @Test fun updaterHelpers() {
        assertEquals(-1, Updater.compareVersions("0.1.0", "0.2.0"))
        assertEquals(0, Updater.compareVersions("v0.1.0", "0.1"))
        assertEquals(1, Updater.compareVersions("1.0.0", "0.9.9"))
        assertEquals(null, Updater.compareVersions("invalid", "0.1.0"))
        assertEquals("v0.2.0", Updater.parseTagFromReleaseUrl("https://github.com/AliSherif1309/SahlCalc/releases/tag/v0.2.0"))
        val valid = "https://github.com/AliSherif1309/SahlCalc/releases/download/v0.1.0/SahlCalc-v0.1.0.apk"
        assertEquals(true, Updater.validAsset(valid))
        assertEquals(false, Updater.validAsset("https://evil.example.com/SahlCalc-v0.1.0.apk"))
        val json = """
            {"tag_name":"v0.1.0","draft":false,"prerelease":false,"body":"Initial release",
             "assets":[{"name":"SahlCalc-v0.1.0.apk","state":"uploaded","browser_download_url":"$valid"}]}
        """.trimIndent()
        val parsed = Updater.parseRelease(json)
        assertEquals("v0.1.0", parsed.tag)
        assertEquals(valid, parsed.apk)
    }
}
