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
