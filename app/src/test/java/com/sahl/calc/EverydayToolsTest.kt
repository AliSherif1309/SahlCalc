package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class EverydayToolsTest {

    @Test fun dateDurationPositiveAndNegativeAndLeapYear() {
        val d1 = LocalDate.of(2024, 1, 1) // 2024 is a leap year
        val d2 = LocalDate.of(2025, 1, 1)
        val res = EverydayTools.durationBetween(d1, d2)
        assertFalse(res.isNegative)
        assertEquals(366L, res.totalDays)
        assertEquals(52L, res.weeks)
        assertEquals(2L, res.remainingDaysAfterWeeks)
        assertEquals(1, res.years)
        assertEquals(0, res.months)
        assertEquals(0, res.days)

        val rev = EverydayTools.durationBetween(d2, d1)
        assertTrue(rev.isNegative)
        assertEquals(-366L, rev.signedDays)
        assertEquals(366L, rev.totalDays)
    }

    @Test fun dateAddAndSubtractDays() {
        val base = LocalDate.of(2026, 2, 20)
        assertEquals(LocalDate.of(2026, 3, 2), EverydayTools.addDays(base, 10))
        assertEquals(LocalDate.of(2026, 1, 21), EverydayTools.addDays(base, -30))
    }

    @Test fun billSplitAndTipCalculation() {
        val r = EverydayTools.calculateBillSplit(BigDecimal("200"), BigDecimal("15"), 4)
        assertEquals(30.0, r.tipAmount.toDouble(), 1e-6)
        assertEquals(230.0, r.totalWithTip.toDouble(), 1e-6)
        assertEquals(57.5, r.perPerson.toDouble(), 1e-6)
        assertEquals(7.5, r.tipPerPerson.toDouble(), 1e-6)

        val zeroPeople = EverydayTools.calculateBillSplit(BigDecimal("100"), BigDecimal.ZERO, 0)
        assertEquals(1, zeroPeople.people)
        assertEquals(100.0, zeroPeople.perPerson.toDouble(), 1e-6)
    }

    @Test fun loanAmortizationStandardAndZeroRate() {
        // $10,000 at 12% APR (1%/mo) for 12 months => ~$888.49/mo
        val loan = EverydayTools.calculateLoan(BigDecimal("10000"), BigDecimal("12"), 12)
        assertEquals(888.49, loan.monthlyPayment.toDouble(), 0.01)
        assertEquals(10661.88, loan.totalPayment.toDouble(), 0.05)
        assertEquals(661.88, loan.totalInterest.toDouble(), 0.05)
        assertTrue(loan.interestShare > 0.05f && loan.interestShare < 0.08f)

        // 0% interest loan
        val zeroRate = EverydayTools.calculateLoan(BigDecimal("12000"), BigDecimal.ZERO, 12)
        assertEquals(1000.0, zeroRate.monthlyPayment.toDouble(), 1e-6)
        assertEquals(0.0, zeroRate.totalInterest.toDouble(), 1e-6)
        assertEquals(0f, zeroRate.interestShare, 1e-6f)
    }

    @Test fun workdaysAndHijriDate() {
        // 2026-01-01 (Thu) to 2026-01-08 (Thu) = 7 days = 5 workdays for both weekend styles
        val start = LocalDate.of(2026, 1, 1)
        val end = LocalDate.of(2026, 1, 8)
        assertEquals(5L, EverydayTools.countWorkdays(start, end, WeekendStyle.FRI_SAT))
        assertEquals(5L, EverydayTools.countWorkdays(start, end, WeekendStyle.SAT_SUN))

        val hijriEn = EverydayTools.toHijriDateString(start, isArabic = false, NumeralStyle.WESTERN)
        val hijriAr = EverydayTools.toHijriDateString(start, isArabic = true, NumeralStyle.EASTERN)
        assertTrue(hijriEn.endsWith("AH"))
        assertTrue(hijriAr.endsWith("هـ"))
    }

    @Test fun extendedBillSplitWithTaxAndRoundUp() {
        val r = EverydayTools.calculateBillSplitExtended(
            billAmount = BigDecimal("100"),
            taxPercent = BigDecimal("10"),
            tipPercent = BigDecimal("15"),
            people = 3,
            roundUpPerPerson = true,
        )
        assertEquals(125.0, r.grandTotal.toDouble(), 1e-6)
        assertEquals(41.6666667, r.perPerson.toDouble(), 1e-5)
        assertEquals(42.0, r.roundedPerPerson.toDouble(), 1e-6)
    }

    @Test fun detailedLoanReducingAndFlat() {
        val reducing = EverydayTools.calculateLoanDetailed(
            price = BigDecimal("12000"),
            downPayment = BigDecimal("2000"),
            annualRatePercent = BigDecimal("12"),
            months = 12,
            rateType = LoanRateType.REDUCING,
        )
        assertEquals(0, reducing.financedPrincipal.compareTo(BigDecimal("10000")))
        assertEquals(12, reducing.schedule.size)
        assertEquals(0.0, reducing.schedule.last().remainingBalance.toDouble(), 0.01)

        val flat = EverydayTools.calculateLoanDetailed(
            price = BigDecimal("12000"),
            downPayment = BigDecimal("2000"),
            annualRatePercent = BigDecimal("10"),
            months = 12,
            rateType = LoanRateType.FLAT,
        )
        assertEquals(1000.0, flat.summary.totalInterest.toDouble(), 0.01)
        assertEquals(12, flat.schedule.size)
        assertEquals(0.0, flat.schedule.last().remainingBalance.toDouble(), 0.01)
    }
}
