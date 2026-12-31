package com.sahl.calc

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.sqrt

// ── Zakat Calculator ──────────────────────────────────────────────────────────

enum class NisabBasis { GOLD_85G, SILVER_595G }

enum class GoldKarat(val purity: Double) {
    K24(1.0),
    K22(22.0 / 24.0),
    K21(21.0 / 24.0),
    K18(18.0 / 24.0),
}

data class ZakatResult(
    val goldValue: BigDecimal,
    val totalAssets: BigDecimal,
    val netWealth: BigDecimal,
    val nisabThreshold: BigDecimal,
    val isDue: Boolean,
    val zakatPayable: BigDecimal,
)

object ZakatCalculator {
    private val MC = MathContext.DECIMAL128
    private val GOLD_NISAB_GRAMS = BigDecimal("85")
    private val SILVER_NISAB_GRAMS = BigDecimal("595")
    private val ZAKAT_RATE = BigDecimal("0.025")

    fun calculate(
        cash: BigDecimal,
        goldGrams: BigDecimal,
        goldKarat: GoldKarat,
        goldPricePerGram24k: BigDecimal,
        investments: BigDecimal,
        debts: BigDecimal,
        silverPricePerGram: BigDecimal,
        nisabBasis: NisabBasis,
    ): ZakatResult {
        val safeCash = cash.coerceAtLeast(BigDecimal.ZERO)
        val safeGoldGrams = goldGrams.coerceAtLeast(BigDecimal.ZERO)
        val safeGoldPrice = goldPricePerGram24k.coerceAtLeast(BigDecimal.ZERO)
        val safeInv = investments.coerceAtLeast(BigDecimal.ZERO)
        val safeDebts = debts.coerceAtLeast(BigDecimal.ZERO)
        val safeSilverPrice = silverPricePerGram.coerceAtLeast(BigDecimal.ZERO)

        val pureGoldGrams = safeGoldGrams.multiply(BigDecimal.valueOf(goldKarat.purity), MC)
        val goldValue = pureGoldGrams.multiply(safeGoldPrice, MC)
        val totalAssets = safeCash.add(goldValue, MC).add(safeInv, MC)
        val netWealth = totalAssets.subtract(safeDebts, MC).coerceAtLeast(BigDecimal.ZERO)

        val nisab = when (nisabBasis) {
            NisabBasis.GOLD_85G -> GOLD_NISAB_GRAMS.multiply(safeGoldPrice, MC)
            NisabBasis.SILVER_595G -> SILVER_NISAB_GRAMS.multiply(safeSilverPrice, MC)
        }
        val isDue = nisab > BigDecimal.ZERO && netWealth >= nisab
        val zakat = if (isDue) netWealth.multiply(ZAKAT_RATE, MC) else BigDecimal.ZERO

        return ZakatResult(
            goldValue = goldValue,
            totalAssets = totalAssets,
            netWealth = netWealth,
            nisabThreshold = nisab,
            isDue = isDue,
            zakatPayable = zakat,
        )
    }
}

// ── Health: BMI & BMR Calculator ──────────────────────────────────────────────

enum class BmiCategory { UNDERWEIGHT, HEALTHY, OVERWEIGHT, OBESE }

data class BmiResult(
    val bmi: BigDecimal,
    val category: BmiCategory,
    val healthyMinKg: BigDecimal,
    val healthyMaxKg: BigDecimal,
    val scaleProgress: Float,
)

object HealthCalculator {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal("100")
    private val LB_TO_KG = BigDecimal("0.45359237")
    private val IN_TO_CM = BigDecimal("2.54")
    private val TWELVE = BigDecimal("12")

    fun calculateBmiMetric(weightKg: BigDecimal, heightCm: BigDecimal): BmiResult? {
        if (weightKg <= BigDecimal.ZERO || heightCm <= BigDecimal.ZERO) return null
        val heightM = heightCm.divide(HUNDRED, MC)
        val heightM2 = heightM.multiply(heightM, MC)
        if (heightM2.compareTo(BigDecimal.ZERO) == 0) return null
        val bmi = weightKg.divide(heightM2, MC).setScale(1, RoundingMode.HALF_UP)
        val bmiD = bmi.toDouble()
        val category = when {
            bmiD < 18.5 -> BmiCategory.UNDERWEIGHT
            bmiD < 25.0 -> BmiCategory.HEALTHY
            bmiD < 30.0 -> BmiCategory.OVERWEIGHT
            else -> BmiCategory.OBESE
        }
        val healthyMin = BigDecimal("18.5").multiply(heightM2, MC).setScale(1, RoundingMode.HALF_UP)
        val healthyMax = BigDecimal("24.9").multiply(heightM2, MC).setScale(1, RoundingMode.HALF_UP)
        val progress = ((bmiD - 15.0) / 25.0).toFloat().coerceIn(0f, 1f)
        return BmiResult(
            bmi = bmi,
            category = category,
            healthyMinKg = healthyMin,
            healthyMaxKg = healthyMax,
            scaleProgress = progress,
        )
    }

    /** Converts imperial (pounds, feet, inches) to metric Pair(weightKg, heightCm). */
    fun imperialToMetric(
        pounds: BigDecimal,
        feet: BigDecimal,
        inches: BigDecimal,
    ): Pair<BigDecimal, BigDecimal> {
        val kg = pounds.coerceAtLeast(BigDecimal.ZERO).multiply(LB_TO_KG, MC)
        val totalInches = feet.coerceAtLeast(BigDecimal.ZERO).multiply(TWELVE, MC)
            .add(inches.coerceAtLeast(BigDecimal.ZERO), MC)
        val cm = totalInches.multiply(IN_TO_CM, MC)
        return kg to cm
    }

    /** Estimates Basal Metabolic Rate (kcal/day) using the Mifflin-St Jeor equation. */
    fun estimateBmr(
        weightKg: BigDecimal,
        heightCm: BigDecimal,
        ageYears: Int,
        isMale: Boolean,
    ): BigDecimal? {
        if (weightKg <= BigDecimal.ZERO || heightCm <= BigDecimal.ZERO || ageYears <= 0) return null
        val base = BigDecimal("10").multiply(weightKg, MC)
            .add(BigDecimal("6.25").multiply(heightCm, MC), MC)
            .subtract(BigDecimal("5").multiply(BigDecimal(ageYears), MC), MC)
        val adjusted = if (isMale) base.add(BigDecimal("5"), MC) else base.subtract(BigDecimal("161"), MC)
        return adjusted.setScale(0, RoundingMode.HALF_UP)
    }
}

// ── Programmer Base & Bitwise Engine ──────────────────────────────────────────

enum class Radix(val base: Int) {
    DEC(10),
    HEX(16),
    OCT(8),
    BIN(2),
}

enum class BitwiseOp { AND, OR, XOR, NOT, SHL, SHR }

data class BaseRepresentation(
    val dec: String,
    val hex: String,
    val oct: String,
    val binGrouped: String,
)

object BaseConverter {
    private const val MAX_SHIFT = 128

    fun parse(input: String, radix: Radix): BigInteger? {
        var s = NumeralFormatter.toAsciiDigits(input).replace(" ", "").replace("_", "").trim()
        if (s.isEmpty()) return null
        val negative = s.startsWith("-")
        if (negative || s.startsWith("+")) {
            s = s.substring(1)
        }
        if (s.isEmpty()) return null
        when (radix) {
            Radix.HEX -> if (s.startsWith("0x", ignoreCase = true)) s = s.substring(2)
            Radix.BIN -> if (s.startsWith("0b", ignoreCase = true)) s = s.substring(2)
            Radix.OCT -> if (s.startsWith("0o", ignoreCase = true)) s = s.substring(2)
            Radix.DEC -> {}
        }
        if (s.isEmpty()) return null
        return runCatching {
            val mag = BigInteger(s, radix.base)
            if (negative && mag != BigInteger.ZERO) mag.negate() else mag
        }.getOrNull()
    }

    fun formatAll(value: BigInteger): BaseRepresentation {
        val negative = value < BigInteger.ZERO
        val absVal = value.abs()
        val sign = if (negative) "-" else ""
        val dec = sign + absVal.toString(10)
        val hex = sign + absVal.toString(16).uppercase()
        val oct = sign + absVal.toString(8)
        val binRaw = absVal.toString(2)
        val paddedLen = ((binRaw.length + 3) / 4) * 4
        val binPadded = binRaw.padStart(paddedLen, '0')
        val grouped = binPadded.chunked(4).joinToString(" ")
        return BaseRepresentation(
            dec = dec,
            hex = hex,
            oct = oct,
            binGrouped = sign + grouped,
        )
    }

    fun bitwise(a: BigInteger, b: BigInteger?, op: BitwiseOp): BigInteger? {
        return when (op) {
            BitwiseOp.NOT -> a.not()
            BitwiseOp.AND -> b?.let { a.and(it) }
            BitwiseOp.OR -> b?.let { a.or(it) }
            BitwiseOp.XOR -> b?.let { a.xor(it) }
            BitwiseOp.SHL -> {
                val shift = b?.takeIf { it >= BigInteger.ZERO && it <= BigInteger.valueOf(MAX_SHIFT.toLong()) }?.toInt() ?: return null
                a.shiftLeft(shift)
            }
            BitwiseOp.SHR -> {
                val shift = b?.takeIf { it >= BigInteger.ZERO && it <= BigInteger.valueOf(MAX_SHIFT.toLong()) }?.toInt() ?: return null
                a.shiftRight(shift)
            }
        }
    }
}

// ── Equation Solver ───────────────────────────────────────────────────────────

sealed class QuadraticSolution {
    data class NotQuadratic(val linearRoot: BigDecimal?) : QuadraticSolution()
    data class TwoRealRoots(
        val discriminant: BigDecimal,
        val x1: BigDecimal,
        val x2: BigDecimal,
        val vertexX: BigDecimal,
        val vertexY: BigDecimal,
    ) : QuadraticSolution()
    data class OneRealRoot(
        val discriminant: BigDecimal,
        val x: BigDecimal,
        val vertexX: BigDecimal,
        val vertexY: BigDecimal,
    ) : QuadraticSolution()
    data class ComplexRoots(
        val discriminant: BigDecimal,
        val realPart: BigDecimal,
        val imagPart: BigDecimal,
        val vertexX: BigDecimal,
        val vertexY: BigDecimal,
    ) : QuadraticSolution()
}

sealed class Linear2x2Solution {
    data class Unique(val det: BigDecimal, val x: BigDecimal, val y: BigDecimal) : Linear2x2Solution()
    data object InfiniteSolutions : Linear2x2Solution()
    data object NoSolution : Linear2x2Solution()
}

object EquationSolver {
    private val MC = MathContext.DECIMAL128
    private val TWO = BigDecimal("2")
    private val FOUR = BigDecimal("4")
    private const val EPS = 1e-12

    fun solveQuadratic(a: BigDecimal, b: BigDecimal, c: BigDecimal): QuadraticSolution {
        if (a.compareTo(BigDecimal.ZERO) == 0) {
            val root = if (b.compareTo(BigDecimal.ZERO) == 0) {
                null
            } else {
                normalize(c.negate().divide(b, MC))
            }
            return QuadraticSolution.NotQuadratic(root)
        }

        val twoA = TWO.multiply(a, MC)
        val disc = b.multiply(b, MC).subtract(FOUR.multiply(a, MC).multiply(c, MC), MC)
        val vertexX = normalize(b.negate().divide(twoA, MC))
        val vertexY = normalize(
            a.multiply(vertexX, MC).multiply(vertexX, MC)
                .add(b.multiply(vertexX, MC), MC)
                .add(c, MC),
        )
        val discD = disc.toDouble()
        val normDisc = normalize(disc)

        return when {
            abs(discD) < EPS -> {
                QuadraticSolution.OneRealRoot(
                    discriminant = BigDecimal.ZERO,
                    x = vertexX,
                    vertexX = vertexX,
                    vertexY = vertexY,
                )
            }
            discD > 0.0 -> {
                val sqrtD = BigDecimal.valueOf(sqrt(discD))
                val r1 = normalize(b.negate().add(sqrtD, MC).divide(twoA, MC))
                val r2 = normalize(b.negate().subtract(sqrtD, MC).divide(twoA, MC))
                QuadraticSolution.TwoRealRoots(
                    discriminant = normDisc,
                    x1 = r1,
                    x2 = r2,
                    vertexX = vertexX,
                    vertexY = vertexY,
                )
            }
            else -> {
                val imag = normalize(BigDecimal.valueOf(sqrt(-discD)).divide(twoA.abs(), MC))
                QuadraticSolution.ComplexRoots(
                    discriminant = normDisc,
                    realPart = vertexX,
                    imagPart = imag,
                    vertexX = vertexX,
                    vertexY = vertexY,
                )
            }
        }
    }

    /** Solves a₁x + b₁y = c₁ and a₂x + b₂y = c₂ using Cramer's rule. */
    fun solveLinear2x2(
        a1: BigDecimal, b1: BigDecimal, c1: BigDecimal,
        a2: BigDecimal, b2: BigDecimal, c2: BigDecimal,
    ): Linear2x2Solution {
        val det = a1.multiply(b2, MC).subtract(a2.multiply(b1, MC), MC)
        val detX = c1.multiply(b2, MC).subtract(c2.multiply(b1, MC), MC)
        val detY = a1.multiply(c2, MC).subtract(a2.multiply(c1, MC), MC)
        return if (det.compareTo(BigDecimal.ZERO) == 0) {
            if (detX.compareTo(BigDecimal.ZERO) == 0 && detY.compareTo(BigDecimal.ZERO) == 0) {
                Linear2x2Solution.InfiniteSolutions
            } else {
                Linear2x2Solution.NoSolution
            }
        } else {
            Linear2x2Solution.Unique(
                det = normalize(det),
                x = normalize(detX.divide(det, MC)),
                y = normalize(detY.divide(det, MC)),
            )
        }
    }

    private fun normalize(v: BigDecimal): BigDecimal =
        if (abs(v.toDouble()) < EPS) BigDecimal.ZERO else v.round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
}
