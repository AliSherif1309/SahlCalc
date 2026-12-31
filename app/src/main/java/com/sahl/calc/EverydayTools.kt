package com.sahl.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Period
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class WeekendStyle { FRI_SAT, SAT_SUN }

enum class LoanRateType { REDUCING, FLAT }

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

data class ExtendedBillSplitResult(
    val billAmount: BigDecimal,
    val taxAmount: BigDecimal,
    val tipAmount: BigDecimal,
    val grandTotal: BigDecimal,
    val people: Int,
    val perPerson: BigDecimal,
    val roundedPerPerson: BigDecimal,
    val taxPerPerson: BigDecimal,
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

data class AmortizationRow(
    val month: Int,
    val payment: BigDecimal,
    val principalPart: BigDecimal,
    val interestPart: BigDecimal,
    val remainingBalance: BigDecimal,
)

data class DetailedLoanResult(
    val summary: LoanResult,
    val downPayment: BigDecimal,
    val financedPrincipal: BigDecimal,
    val rateType: LoanRateType,
    val schedule: List<AmortizationRow>,
)

/**
 * Pure Kotlin/JDK calculators for Everyday & Engineering tools:
 * - Date & Duration between dates, workdays, Hijri date conversion + add/subtract days
 * - Bill Split, Tax & Tip (with optional ceiling round-up)
 * - Loan / Installment amortization (reducing & flat rate with full monthly schedule)
 */
object EverydayTools {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal("100")
    private val TWELVE = BigDecimal("12")

    private val HIJRI_MONTHS_EN = arrayOf(
        "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani",
        "Jumada al-Ula", "Jumada al-Thani", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah",
    )

    private val HIJRI_MONTHS_AR = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الثاني",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )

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

    /** Counts business days between the earlier date (inclusive) and later date (exclusive). */
    fun countWorkdays(
        start: LocalDate,
        end: LocalDate,
        weekend: WeekendStyle = WeekendStyle.FRI_SAT,
    ): Long {
        val earlier = if (start.isAfter(end)) end else start
        val later = if (start.isAfter(end)) start else end
        var count = 0L
        var d = earlier
        while (d.isBefore(later)) {
            val dow = d.dayOfWeek
            val isWeekend = when (weekend) {
                WeekendStyle.FRI_SAT -> dow == DayOfWeek.FRIDAY || dow == DayOfWeek.SATURDAY
                WeekendStyle.SAT_SUN -> dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
            }
            if (!isWeekend) count++
            d = d.plusDays(1)
        }
        return count
    }

    /** Converts a Gregorian [LocalDate] to a localized Hijri date string using [HijrahDate]. */
    fun toHijriDateString(
        date: LocalDate,
        isArabic: Boolean,
        style: NumeralStyle,
    ): String {
        val hijri = HijrahDate.from(date)
        val day = hijri.get(ChronoField.DAY_OF_MONTH)
        val monthIdx = (hijri.get(ChronoField.MONTH_OF_YEAR) - 1).coerceIn(0, 11)
        val year = hijri.get(ChronoField.YEAR_OF_ERA)
        val monthName = if (isArabic) HIJRI_MONTHS_AR[monthIdx] else HIJRI_MONTHS_EN[monthIdx]
        val suffix = if (isArabic) "هـ" else "AH"
        val raw = "$day $monthName $year $suffix"
        return NumeralFormatter.localizeDigits(raw, style)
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

    /** Calculates bill split with both tax and tip (both computed on the base bill), plus optional round-up. */
    fun calculateBillSplitExtended(
        billAmount: BigDecimal,
        taxPercent: BigDecimal,
        tipPercent: BigDecimal,
        people: Int,
        roundUpPerPerson: Boolean = false,
    ): ExtendedBillSplitResult {
        val safePeople = people.coerceAtLeast(1)
        val safeBill = if (billAmount < BigDecimal.ZERO) BigDecimal.ZERO else billAmount
        val safeTaxPct = if (taxPercent < BigDecimal.ZERO) BigDecimal.ZERO else taxPercent
        val safeTipPct = if (tipPercent < BigDecimal.ZERO) BigDecimal.ZERO else tipPercent
        val tax = safeBill.multiply(safeTaxPct, MC).divide(HUNDRED, MC)
        val tip = safeBill.multiply(safeTipPct, MC).divide(HUNDRED, MC)
        val grandTotal = safeBill.add(tax, MC).add(tip, MC)
        val divisor = BigDecimal(safePeople)
        val perPerson = grandTotal.divide(divisor, MC)
        val roundedPerPerson = if (roundUpPerPerson) perPerson.setScale(0, RoundingMode.CEILING) else perPerson
        return ExtendedBillSplitResult(
            billAmount = safeBill,
            taxAmount = tax,
            tipAmount = tip,
            grandTotal = grandTotal,
            people = safePeople,
            perPerson = perPerson,
            roundedPerPerson = roundedPerPerson,
            taxPerPerson = tax.divide(divisor, MC),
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

    /**
     * Calculates a loan with optional down payment, supporting both REDUCING balance
     * amortization and FLAT annual interest, and returns the full month-by-month schedule.
     */
    fun calculateLoanDetailed(
        price: BigDecimal,
        downPayment: BigDecimal,
        annualRatePercent: BigDecimal,
        months: Int,
        rateType: LoanRateType = LoanRateType.REDUCING,
    ): DetailedLoanResult {
        val safePrice = if (price < BigDecimal.ZERO) BigDecimal.ZERO else price
        val safeDown = downPayment.coerceIn(BigDecimal.ZERO, safePrice)
        val financed = safePrice.subtract(safeDown, MC)
        val safeRate = if (annualRatePercent < BigDecimal.ZERO) BigDecimal.ZERO else annualRatePercent
        val safeMonths = months.coerceAtLeast(1)

        val schedule = ArrayList<AmortizationRow>(safeMonths)

        val summary = when (rateType) {
            LoanRateType.REDUCING -> {
                val base = calculateLoan(financed, safeRate, safeMonths)
                val monthlyRate = safeRate.divide(HUNDRED, MC).divide(TWELVE, MC)
                var balance = financed
                for (m in 1..safeMonths) {
                    val interest = balance.multiply(monthlyRate, MC).setScale(2, RoundingMode.HALF_UP)
                    var principalPart = base.monthlyPayment.subtract(interest, MC)
                    if (m == safeMonths || principalPart > balance) {
                        principalPart = balance.setScale(2, RoundingMode.HALF_UP)
                    }
                    val payment = principalPart.add(interest, MC)
                    balance = balance.subtract(principalPart, MC).let {
                        if (it < BigDecimal.ZERO) BigDecimal.ZERO else it
                    }
                    schedule.add(
                        AmortizationRow(
                            month = m,
                            payment = payment,
                            principalPart = principalPart,
                            interestPart = interest,
                            remainingBalance = balance.setScale(2, RoundingMode.HALF_UP),
                        ),
                    )
                }
                base
            }
            LoanRateType.FLAT -> {
                val years = BigDecimal(safeMonths).divide(TWELVE, MC)
                val totalInterest = financed.multiply(safeRate.divide(HUNDRED, MC), MC)
                    .multiply(years, MC)
                    .setScale(2, RoundingMode.HALF_UP)
                val totalPayment = financed.add(totalInterest, MC)
                val monthlyPayment = totalPayment.divide(BigDecimal(safeMonths), MC)
                    .setScale(2, RoundingMode.HALF_UP)
                val monthlyInterest = totalInterest.divide(BigDecimal(safeMonths), MC)
                    .setScale(2, RoundingMode.HALF_UP)
                val monthlyPrincipal = financed.divide(BigDecimal(safeMonths), MC)
                    .setScale(2, RoundingMode.HALF_UP)
                var balance = financed
                for (m in 1..safeMonths) {
                    val pPart = if (m == safeMonths) balance.setScale(2, RoundingMode.HALF_UP) else monthlyPrincipal
                    val iPart = monthlyInterest
                    balance = balance.subtract(pPart, MC).let {
                        if (it < BigDecimal.ZERO) BigDecimal.ZERO else it
                    }
                    schedule.add(
                        AmortizationRow(
                            month = m,
                            payment = pPart.add(iPart, MC),
                            principalPart = pPart,
                            interestPart = iPart,
                            remainingBalance = balance.setScale(2, RoundingMode.HALF_UP),
                        ),
                    )
                }
                val share = if (totalPayment.compareTo(BigDecimal.ZERO) <= 0) {
                    0f
                } else {
                    totalInterest.divide(totalPayment, MC).toFloat().coerceIn(0f, 1f)
                }
                LoanResult(
                    principal = financed,
                    annualRatePercent = safeRate,
                    months = safeMonths,
                    monthlyPayment = monthlyPayment,
                    totalPayment = totalPayment.setScale(2, RoundingMode.HALF_UP),
                    totalInterest = totalInterest,
                    interestShare = share,
                )
            }
        }

        return DetailedLoanResult(
            summary = summary,
            downPayment = safeDown,
            financedPrincipal = financed,
            rateType = rateType,
            schedule = schedule,
        )
    }
}
