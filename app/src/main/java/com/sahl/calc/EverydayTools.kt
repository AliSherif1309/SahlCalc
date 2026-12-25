package com.sahl.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit
import kotlin.math.abs

data class DateDurationResult(
    val signedDays: Long,
    val totalDays: Long,
    val weeks: Long,
    val remainingDaysAfterWeeks: Long,
    val years: Int,
    val months: Int,
    val days: Int,
    val isNegative: Boolean,
)

data class BillSplitResult(
    val billAmount: BigDecimal,
    val tipAmount: BigDecimal,
    val totalWithTip: BigDecimal,
    val people: Int,
    val perPerson: BigDecimal,
    val tipPerPerson: BigDecimal,
)

data class LoanResult(
    val principal: BigDecimal,
    val annualRatePercent: BigDecimal,
    val months: Int,
    val monthlyPayment: BigDecimal,
    val totalPayment: BigDecimal,
    val totalInterest: BigDecimal,
    val interestShare: Float,
)

/**
 * Pure Kotlin/JDK calculators for Everyday & Engineering tools:
 * - Date & Duration between dates + add/subtract days
 * - Bill Split & Tip
 * - Loan / Installment amortization
 */
object EverydayTools {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal("100")
    private val TWELVE = BigDecimal("12")

    fun durationBetween(start: LocalDate, end: LocalDate): DateDurationResult {
        val signedDays = ChronoUnit.DAYS.between(start, end)
        val isNegative = signedDays < 0
        val earlier = if (isNegative) end else start
        val later = if (isNegative) start else end
        val absDays = abs(signedDays)
        val period = Period.between(earlier, later)
        return DateDurationResult(
            signedDays = signedDays,
            totalDays = absDays,
            weeks = absDays / 7L,
            remainingDaysAfterWeeks = absDays % 7L,
            years = period.years,
            months = period.months,
            days = period.days,
            isNegative = isNegative,
        )
    }

    fun addDays(base: LocalDate, days: Long): LocalDate = base.plusDays(days)

    fun calculateBillSplit(
        billAmount: BigDecimal,
        tipPercent: BigDecimal,
        people: Int,
    ): BillSplitResult {
        val safePeople = people.coerceAtLeast(1)
        val safeBill = if (billAmount < BigDecimal.ZERO) BigDecimal.ZERO else billAmount
        val safeTipPct = if (tipPercent < BigDecimal.ZERO) BigDecimal.ZERO else tipPercent
        val tip = safeBill.multiply(safeTipPct, MC).divide(HUNDRED, MC)
        val total = safeBill.add(tip, MC)
        val divisor = BigDecimal(safePeople)
        return BillSplitResult(
            billAmount = safeBill,
            tipAmount = tip,
            totalWithTip = total,
            people = safePeople,
            perPerson = total.divide(divisor, MC),
            tipPerPerson = tip.divide(divisor, MC),
        )
    }

    fun calculateLoan(
        principal: BigDecimal,
        annualRatePercent: BigDecimal,
        months: Int,
    ): LoanResult {
        val safePrincipal = if (principal < BigDecimal.ZERO) BigDecimal.ZERO else principal
        val safeRate = if (annualRatePercent < BigDecimal.ZERO) BigDecimal.ZERO else annualRatePercent
        val safeMonths = months.coerceAtLeast(1)

        val monthlyPayment = if (safePrincipal.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO
        } else if (safeRate.compareTo(BigDecimal.ZERO) == 0) {
            safePrincipal.divide(BigDecimal(safeMonths), MC)
        } else {
            val monthlyRate = safeRate.divide(HUNDRED, MC).divide(TWELVE, MC)
            val onePlusR = BigDecimal.ONE.add(monthlyRate, MC)
            val factor = onePlusR.pow(safeMonths, MC)
            val numerator = safePrincipal.multiply(monthlyRate, MC).multiply(factor, MC)
            val denominator = factor.subtract(BigDecimal.ONE, MC)
            if (denominator.compareTo(BigDecimal.ZERO) == 0) {
                safePrincipal.divide(BigDecimal(safeMonths), MC)
            } else {
                numerator.divide(denominator, MC)
            }
        }

        val roundedMonthly = monthlyPayment.setScale(2, RoundingMode.HALF_UP)
        val totalPayment = roundedMonthly.multiply(BigDecimal(safeMonths), MC)
        val totalInterest = totalPayment.subtract(safePrincipal, MC).let {
            if (it < BigDecimal.ZERO) BigDecimal.ZERO else it
        }
        val share = if (totalPayment.compareTo(BigDecimal.ZERO) <= 0) {
            0f
        } else {
            totalInterest.divide(totalPayment, MC).toFloat().coerceIn(0f, 1f)
        }
        return LoanResult(
            principal = safePrincipal,
            annualRatePercent = safeRate,
            months = safeMonths,
            monthlyPayment = roundedMonthly,
            totalPayment = totalPayment,
            totalInterest = totalInterest,
            interestShare = share,
        )
    }
}
