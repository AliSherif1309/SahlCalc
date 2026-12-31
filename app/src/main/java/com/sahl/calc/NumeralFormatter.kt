package com.sahl.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Numeral script preference: Western (123) or Eastern Arabic-Indic (١٢٣). */
enum class NumeralStyle {
    WESTERN,
    EASTERN,
}

object NumeralFormatter {
    private val WESTERN_DIGITS = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
    private val EASTERN_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    /** Converts any Eastern Arabic-Indic or Extended Arabic-Indic digits to ASCII 0-9. */
    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                '٫' -> sb.append('.')
                '٬' -> {} // Arabic thousands separator ignored when parsing
                '−' -> sb.append('-')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Renders ASCII digits according to [style]. Leaves operators and letters untouched. */
    fun localizeDigits(input: String, style: NumeralStyle): String {
        if (style == NumeralStyle.WESTERN) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(EASTERN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Formats a [BigDecimal] cleanly for calculator/converter display:
     * - Strips insignificant trailing zeros
     * - Normalizes -0 to 0
     * - Uses scientific notation outside [1e-9, 1e12)
     * - Optionally inserts thousands grouping separators
     */
    fun format(
        value: BigDecimal,
        style: NumeralStyle = NumeralStyle.WESTERN,
        grouping: Boolean = true,
        maxFractionDigits: Int = 10,
    ): String {
        val normalized = if (value.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO
        } else {
            value.round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
        }

        val abs = normalized.abs()
        val raw = if (abs.compareTo(BigDecimal.ZERO) > 0 &&
            (abs >= BigDecimal("1E12") || abs < BigDecimal("1E-9"))
        ) {
            normalized.round(MathContext(8, RoundingMode.HALF_UP)).stripTrailingZeros().toString()
                .replace('E', 'e')
        } else {
            val scaled = if (normalized.scale() > maxFractionDigits) {
                normalized.setScale(maxFractionDigits, RoundingMode.HALF_UP).stripTrailingZeros()
            } else {
                normalized
            }
            val plain = scaled.toPlainString()
            if (grouping) addGrouping(plain) else plain
        }

        val clean = raw.replace("-", "−")
        return localizeDigits(clean, style)
    }

    /** Formats a raw calculator expression string using the selected numeral style. */
    fun formatExpression(expression: String, style: NumeralStyle): String =
        localizeDigits(expression, style)

    /**
     * Formats integer parts of numeric literals inside [raw] with `,` thousands separators,
     * leaving decimals, operators, and function names untouched, then localizes digits.
     */
    fun formatExpressionGrouped(raw: String, style: NumeralStyle): String =
        localizeDigits(groupExpressionIntegerParts(raw), style)

    /**
     * Maps a cursor offset in a raw ungrouped expression to the corresponding offset
     * in the comma-grouped formatted string.
     */
    fun rawToFormattedCursor(raw: String, rawCursor: Int): Int {
        val safeRaw = rawCursor.coerceIn(0, raw.length)
        if (safeRaw == 0) return 0
        val formatted = groupExpressionIntegerParts(raw)
        var rawMatched = 0
        var i = 0
        while (i < formatted.length) {
            if (rawMatched == safeRaw) return i
            if (formatted[i] == raw[rawMatched]) {
                rawMatched++
            }
            i++
        }
        return formatted.length
    }

    /**
     * Maps a cursor offset in a comma-grouped formatted expression back to the
     * corresponding offset in the raw ungrouped expression.
     */
    fun formattedToRawCursor(formatted: String, formattedCursor: Int): Int {
        val safePos = formattedCursor.coerceIn(0, formatted.length)
        var rawCount = 0
        for (i in 0 until safePos) {
            if (formatted[i] != ',') rawCount++
        }
        return rawCount
    }

    /**
     * Uses continued fractions to approximate a non-integer finite [value] as a localized
     * fraction string (e.g. `"3/8"`, `"1 1/3"`, `"−3/4"`), or null if integer or not close.
     */
    fun toFractionString(
        value: BigDecimal,
        style: NumeralStyle,
        maxDenom: Int = 1000,
    ): String? {
        val absBd = value.abs()
        if (absBd.compareTo(BigDecimal.ZERO) == 0) return null
        if (absBd > BigDecimal("1000000")) return null
        if (value.stripTrailingZeros().scale() <= 0) return null

        val target = absBd.toDouble()
        if (target.isNaN() || target.isInfinite()) return null

        var h0 = 0L
        var h1 = 1L
        var k0 = 1L
        var k1 = 0L
        var x = target

        for (iter in 0 until 64) {
            val a = kotlin.math.floor(x).toLong()
            val h2 = a * h1 + h0
            val k2 = a * k1 + k0
            if (k2 > maxDenom) break
            h0 = h1; h1 = h2
            k0 = k1; k1 = k2
            if (k1 >= 2 && kotlin.math.abs(target - h1.toDouble() / k1.toDouble()) <= 1e-9) {
                val g = gcd(h1, k1)
                val num = h1 / g
                val den = k1 / g
                if (den < 2) return null
                val whole = num / den
                val rem = num % den
                val sign = if (value < BigDecimal.ZERO) "−" else ""
                val text = if (whole > 0) "$sign$whole $rem/$den" else "$sign$rem/$den"
                return localizeDigits(text, style)
            }
            val frac = x - a
            if (frac < 1e-12) break
            x = 1.0 / frac
        }
        return null
    }

    private fun gcd(a: Long, b: Long): Long {
        var x = kotlin.math.abs(a)
        var y = kotlin.math.abs(b)
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0L) 1L else x
    }

    private fun isExprDigit(ch: Char): Boolean =
        ch in '0'..'9' || ch in '٠'..'٩' || ch in '۰'..'۹'

    private fun groupExpressionIntegerParts(raw: String): String {
        val sb = StringBuilder(raw.length + raw.length / 3)
        var i = 0
        var inFraction = false
        while (i < raw.length) {
            val ch = raw[i]
            if (isExprDigit(ch)) {
                val precededByLetter = i > 0 && raw[i - 1].isLetter()
                val start = i
                while (i < raw.length && isExprDigit(raw[i])) i++
                val digits = raw.substring(start, i)
                if (inFraction || precededByLetter || digits.length <= 3) {
                    sb.append(digits)
                } else {
                    for (j in digits.indices) {
                        if (j > 0 && (digits.length - j) % 3 == 0) sb.append(',')
                        sb.append(digits[j])
                    }
                }
            } else {
                sb.append(ch)
                inFraction = (ch == '.' || ch == '٫')
                i++
            }
        }
        return sb.toString()
    }

    /** Formats a fixed 2-decimal currency value (e.g. price after discount / VAT). */
    fun formatMoney(value: BigDecimal, style: NumeralStyle = NumeralStyle.WESTERN): String {
        val scaled = if (value.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else {
            value.setScale(2, RoundingMode.HALF_UP)
        }
        val plain = addGrouping(scaled.toPlainString()).replace("-", "−")
        return localizeDigits(plain, style)
    }

    private fun addGrouping(plain: String): String {
        val neg = plain.startsWith("-")
        val unsigned = if (neg) plain.substring(1) else plain
        val dot = unsigned.indexOf('.')
        val intPart = if (dot >= 0) unsigned.substring(0, dot) else unsigned
        val fracPart = if (dot >= 0) unsigned.substring(dot) else ""
        if (intPart.length <= 3) return plain
        val sb = StringBuilder(unsigned.length + intPart.length / 3 + 1)
        if (neg) sb.append('-')
        for (i in intPart.indices) {
            if (i > 0 && (intPart.length - i) % 3 == 0) sb.append(',')
            sb.append(intPart[i])
        }
        sb.append(fracPart)
        return sb.toString()
    }

    fun digitLabel(digit: Int, style: NumeralStyle): String {
        require(digit in 0..9)
        return if (style == NumeralStyle.EASTERN) EASTERN_DIGITS[digit].toString() else WESTERN_DIGITS[digit].toString()
    }
}
