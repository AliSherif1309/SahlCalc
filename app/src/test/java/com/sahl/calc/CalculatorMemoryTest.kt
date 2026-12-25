package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CalculatorMemoryTest {

    @Test fun memoryAddSubtractRecallClear() {
        val mem = CalculatorMemory()
        assertFalse(mem.hasValue)
        assertNull(mem.recall())

        mem.add(BigDecimal("25.5"))
        assertTrue(mem.hasValue)
        assertEquals(0, mem.recall()!!.compareTo(BigDecimal("25.5")))

        mem.add(BigDecimal("4.5"))
        assertEquals(0, mem.recall()!!.compareTo(BigDecimal("30")))

        mem.subtract(BigDecimal("12"))
        assertEquals(0, mem.recall()!!.compareTo(BigDecimal("18")))

        mem.subtract(BigDecimal("18"))
        assertEquals(0, mem.recall()!!.compareTo(BigDecimal.ZERO))

        mem.clear()
        assertFalse(mem.hasValue)
        assertNull(mem.recall())
    }
}
