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

        val rev = PercentageCalculator.reverseVat(BigDecimal("115"), BigDecimal("15"))
        assertEquals(0, rev.netPrice.compareTo(BigDecimal("100")))
        assertEquals(0, rev.vatAmount.compareTo(BigDecimal("15")))
    }

    @Test fun liveExpressionGroupingAndCursorMapping() {
        assertEquals("1,234+5,678.9012", NumeralFormatter.formatExpressionGrouped("1234+5678.9012", NumeralStyle.WESTERN))
        assertEquals("١,٢٣٤+log٢(١,٠٠٠)", NumeralFormatter.formatExpressionGrouped("1234+log2(1000)", NumeralStyle.EASTERN))

        val raw = "1000+25000"
        val formatted = NumeralFormatter.formatExpressionGrouped(raw, NumeralStyle.WESTERN)
        assertEquals("1,000+25,000", formatted)
        assertEquals(0, NumeralFormatter.rawToFormattedCursor(raw, 0))
        assertEquals(1, NumeralFormatter.rawToFormattedCursor(raw, 1))
        assertEquals(3, NumeralFormatter.rawToFormattedCursor(raw, 2))
        assertEquals(formatted.length, NumeralFormatter.rawToFormattedCursor(raw, raw.length))

        for (rawPos in 0..raw.length) {
            val fmtPos = NumeralFormatter.rawToFormattedCursor(raw, rawPos)
            assertEquals(rawPos, NumeralFormatter.formattedToRawCursor(formatted, fmtPos))
        }
    }

    @Test fun fractionApproximator() {
        assertEquals("3/8", NumeralFormatter.toFractionString(BigDecimal("0.375"), NumeralStyle.WESTERN))
        assertEquals("1 1/3", NumeralFormatter.toFractionString(BigDecimal("1.3333333333"), NumeralStyle.WESTERN))
        assertEquals("−3/4", NumeralFormatter.toFractionString(BigDecimal("-0.75"), NumeralStyle.WESTERN))
        assertEquals("٣/٨", NumeralFormatter.toFractionString(BigDecimal("0.375"), NumeralStyle.EASTERN))
        assertNull(NumeralFormatter.toFractionString(BigDecimal("5"), NumeralStyle.WESTERN))
        assertNull(NumeralFormatter.toFractionString(BigDecimal("3.14159265359"), NumeralStyle.WESTERN))
    }

    @Test fun historyFilterNoteAndPinRoundTrip() {
        val entries = listOf(
            HistoryEntry("2+2", "4", 1L, note = "grocery", pinned = false),
            HistoryEntry("10×5", "50", 2L, note = "rent", pinned = true),
            HistoryEntry("3+7", "10", 3L, note = "", pinned = false),
        )
        val decoded = HistoryStore.decode(HistoryStore.encode(entries))
        assertEquals(entries, decoded)

        val allSorted = HistoryStore.filterEntries(entries, "")
        assertEquals("10×5", allSorted.first().expression) // pinned first

        val byNote = HistoryStore.filterEntries(entries, "GROCERY")
        assertEquals(1, byNote.size)
        assertEquals("2+2", byNote.first().expression)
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
