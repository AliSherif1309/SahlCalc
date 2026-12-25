package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ExpressionEvaluatorTest {

    private fun evalOk(expr: String, angle: AngleUnit = AngleUnit.DEG): BigDecimal {
        val result = ExpressionEvaluator.evaluate(expr, angle)
        assertTrue("Expected Ok for '$expr' but got $result", result is EvalResult.Ok)
        return (result as EvalResult.Ok).value
    }

    private fun evalErr(expr: String, expected: CalcError, angle: AngleUnit = AngleUnit.DEG) {
        val result = ExpressionEvaluator.evaluate(expr, angle)
        assertEquals("Unexpected result for '$expr'", EvalResult.Error(expected), result)
    }

    @Test fun basicPrecedenceAndParentheses() {
        assertEquals(0, evalOk("2+3×4").compareTo(BigDecimal("14")))
        assertEquals(0, evalOk("(2+3)×4").compareTo(BigDecimal("20")))
        assertEquals(0, evalOk("10−4÷2").compareTo(BigDecimal("8")))
        assertEquals(0, evalOk("2^3^2").compareTo(BigDecimal("512"))) // right-associative
        assertEquals(0, evalOk("−5+12").compareTo(BigDecimal("7")))
    }

    @Test fun bigDecimalExactPrecision() {
        assertEquals(0, evalOk("0.1+0.2").compareTo(BigDecimal("0.3")))
        assertEquals(0, evalOk("1.05+2.15").compareTo(BigDecimal("3.2")))
        assertEquals(0, evalOk("0.3−0.1").compareTo(BigDecimal("0.2")))
        assertEquals(0, evalOk("1000000000000+0.0001").compareTo(BigDecimal("1000000000000.0001")))
    }

    @Test fun implicitMultiplicationAndConstants() {
        assertEquals(0, evalOk("2(3+4)").compareTo(BigDecimal("14")))
        assertEquals(0, evalOk("(2)(5)").compareTo(BigDecimal("10")))
        assertEquals(0, evalOk("2sin(30)").compareTo(BigDecimal("1")))
        assertEquals(3.14159265359, evalOk("π").toDouble(), 1e-9)
        assertEquals(2.71828182846, evalOk("e").toDouble(), 1e-9)
    }

    @Test fun scientificOperationsDegAndRad() {
        assertEquals(0.0, evalOk("sin(0)", AngleUnit.DEG).toDouble(), 1e-10)
        assertEquals(0.5, evalOk("sin(30)", AngleUnit.DEG).toDouble(), 1e-10)
        assertEquals(1.0, evalOk("sin(90)", AngleUnit.DEG).toDouble(), 1e-10)
        assertEquals(0.5, evalOk("cos(60)", AngleUnit.DEG).toDouble(), 1e-10)
        assertEquals(1.0, evalOk("tan(45)", AngleUnit.DEG).toDouble(), 1e-10)
        assertEquals(1.0, evalOk("sin(π÷2)", AngleUnit.RAD).toDouble(), 1e-9)
        assertEquals(-1.0, evalOk("cos(π)", AngleUnit.RAD).toDouble(), 1e-9)
        assertEquals(2.0, evalOk("log(100)").toDouble(), 1e-10)
        assertEquals(1.0, evalOk("ln(e)").toDouble(), 1e-9)
        assertEquals(0, evalOk("√(81)").compareTo(BigDecimal("9")))
        assertEquals(0, evalOk("√16").compareTo(BigDecimal("4")))
        assertEquals(0, evalOk("2^(−3)").compareTo(BigDecimal("0.125")))
    }

    @Test fun percentHandling() {
        assertEquals(0, evalOk("50%").compareTo(BigDecimal("0.5")))
        assertEquals(0, evalOk("200×10%").compareTo(BigDecimal("20")))
        assertEquals(0, evalOk("100+10%").compareTo(BigDecimal("110")))
        assertEquals(0, evalOk("200−15%").compareTo(BigDecimal("170")))
    }

    @Test fun easternArabicDigitsAccepted() {
        assertEquals(0, evalOk("١٢+٣×٤").compareTo(BigDecimal("24")))
    }

    @Test fun errorsHandledCleanly() {
        evalErr("5÷0", CalcError.DIVIDE_BY_ZERO)
        evalErr("0^(−2)", CalcError.DIVIDE_BY_ZERO)
        evalErr("√(−4)", CalcError.INVALID_DOMAIN)
        evalErr("log(0)", CalcError.INVALID_DOMAIN)
        evalErr("ln(−5)", CalcError.INVALID_DOMAIN)
        evalErr("tan(90)", CalcError.INVALID_DOMAIN, AngleUnit.DEG)
        evalErr("(2+3", CalcError.SYNTAX_ERROR)
        evalErr("   ", CalcError.SYNTAX_ERROR)
        evalErr("2..", CalcError.SYNTAX_ERROR)
    }
}
