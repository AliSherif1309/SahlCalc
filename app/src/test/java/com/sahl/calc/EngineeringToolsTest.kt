package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class EngineeringToolsTest {

    @Test fun zakatGoldAndSilverNisab() {
        val due = ZakatCalculator.calculate(
            cash = BigDecimal("10000"),
            goldGrams = BigDecimal("100"),
            goldKarat = GoldKarat.K24,
            goldPricePerGram24k = BigDecimal("100"),
            investments = BigDecimal("5000"),
            debts = BigDecimal("5000"),
            silverPricePerGram = BigDecimal("1"),
            nisabBasis = NisabBasis.GOLD_85G,
        )
        // gold = 10000, assets = 25000, net = 20000, nisab = 8500 -> zakat = 500
        assertEquals(0, due.netWealth.compareTo(BigDecimal("20000")))
        assertEquals(0, due.nisabThreshold.compareTo(BigDecimal("8500")))
        assertTrue(due.isDue)
        assertEquals(500.0, due.zakatPayable.toDouble(), 1e-6)

        val notDue = ZakatCalculator.calculate(
            cash = BigDecimal("100"),
            goldGrams = BigDecimal.ZERO,
            goldKarat = GoldKarat.K21,
            goldPricePerGram24k = BigDecimal("100"),
            investments = BigDecimal.ZERO,
            debts = BigDecimal.ZERO,
            silverPricePerGram = BigDecimal("1"),
            nisabBasis = NisabBasis.SILVER_595G,
        )
        assertEquals(0, notDue.nisabThreshold.compareTo(BigDecimal("595")))
        assertFalse(notDue.isDue)
        assertEquals(0, notDue.zakatPayable.compareTo(BigDecimal.ZERO))
    }

    @Test fun healthBmiImperialAndBmr() {
        val healthy = HealthCalculator.calculateBmiMetric(BigDecimal("70"), BigDecimal("175"))!!
        assertEquals(22.9, healthy.bmi.toDouble(), 0.1)
        assertEquals(BmiCategory.HEALTHY, healthy.category)
        assertTrue(healthy.scaleProgress in 0f..1f)

        val (kg, cm) = HealthCalculator.imperialToMetric(BigDecimal("154"), BigDecimal("5"), BigDecimal("9"))
        assertEquals(69.85, kg.toDouble(), 0.1)
        assertEquals(175.26, cm.toDouble(), 0.1)

        val bmrMale = HealthCalculator.estimateBmr(BigDecimal("70"), BigDecimal("175"), 30, isMale = true)!!
        val bmrFemale = HealthCalculator.estimateBmr(BigDecimal("70"), BigDecimal("175"), 30, isMale = false)!!
        assertTrue(bmrMale > bmrFemale)
        assertNull(HealthCalculator.calculateBmiMetric(BigDecimal.ZERO, BigDecimal("175")))
    }

    @Test fun baseConverterAndBitwiseOps() {
        val parsedHex = BaseConverter.parse("0xFA", Radix.HEX)!!
        assertEquals(BigInteger.valueOf(250), parsedHex)
        val parsedBin = BaseConverter.parse("0b1111 1010", Radix.BIN)!!
        assertEquals(parsedHex, parsedBin)

        val rep = BaseConverter.formatAll(parsedHex)
        assertEquals("250", rep.dec)
        assertEquals("FA", rep.hex)
        assertEquals("372", rep.oct)
        assertEquals("1111 1010", rep.binGrouped)

        val a = BigInteger.valueOf(0b1100)
        val b = BigInteger.valueOf(0b1010)
        assertEquals(BigInteger.valueOf(0b1000), BaseConverter.bitwise(a, b, BitwiseOp.AND))
        assertEquals(BigInteger.valueOf(0b1110), BaseConverter.bitwise(a, b, BitwiseOp.OR))
        assertEquals(BigInteger.valueOf(0b0110), BaseConverter.bitwise(a, b, BitwiseOp.XOR))
        assertEquals(a.not(), BaseConverter.bitwise(a, null, BitwiseOp.NOT))
        assertEquals(BigInteger.valueOf(48), BaseConverter.bitwise(a, BigInteger.TWO, BitwiseOp.SHL))
        assertEquals(BigInteger.valueOf(3), BaseConverter.bitwise(a, BigInteger.TWO, BitwiseOp.SHR))
        assertNull(BaseConverter.bitwise(a, BigInteger.valueOf(129), BitwiseOp.SHL))
    }

    @Test fun quadraticAndLinearSolvers() {
        val two = EquationSolver.solveQuadratic(BigDecimal("1"), BigDecimal("-5"), BigDecimal("6"))
        assertTrue(two is QuadraticSolution.TwoRealRoots)
        two as QuadraticSolution.TwoRealRoots
        assertEquals(3.0, two.x1.toDouble(), 1e-9)
        assertEquals(2.0, two.x2.toDouble(), 1e-9)

        val one = EquationSolver.solveQuadratic(BigDecimal("1"), BigDecimal("-4"), BigDecimal("4"))
        assertTrue(one is QuadraticSolution.OneRealRoot)
        assertEquals(2.0, (one as QuadraticSolution.OneRealRoot).x.toDouble(), 1e-9)

        val complex = EquationSolver.solveQuadratic(BigDecimal("1"), BigDecimal("0"), BigDecimal("4"))
        assertTrue(complex is QuadraticSolution.ComplexRoots)
        complex as QuadraticSolution.ComplexRoots
        assertEquals(0.0, complex.realPart.toDouble(), 1e-9)
        assertEquals(2.0, complex.imagPart.toDouble(), 1e-9)

        val deg = EquationSolver.solveQuadratic(BigDecimal.ZERO, BigDecimal("2"), BigDecimal("-8"))
        assertTrue(deg is QuadraticSolution.NotQuadratic)
        assertEquals(4.0, (deg as QuadraticSolution.NotQuadratic).linearRoot!!.toDouble(), 1e-9)

        val unique = EquationSolver.solveLinear2x2(
            BigDecimal("2"), BigDecimal("1"), BigDecimal("5"),
            BigDecimal("1"), BigDecimal("-1"), BigDecimal("1"),
        )
        assertTrue(unique is Linear2x2Solution.Unique)
        unique as Linear2x2Solution.Unique
        assertEquals(2.0, unique.x.toDouble(), 1e-9)
        assertEquals(1.0, unique.y.toDouble(), 1e-9)

        val parallel = EquationSolver.solveLinear2x2(
            BigDecimal("1"), BigDecimal("1"), BigDecimal("2"),
            BigDecimal("2"), BigDecimal("2"), BigDecimal("5"),
        )
        assertTrue(parallel is Linear2x2Solution.NoSolution)

        val inf = EquationSolver.solveLinear2x2(
            BigDecimal("1"), BigDecimal("1"), BigDecimal("2"),
            BigDecimal("2"), BigDecimal("2"), BigDecimal("4"),
        )
        assertTrue(inf is Linear2x2Solution.InfiniteSolutions)
        assertNotNull(unique.det)
    }
}
