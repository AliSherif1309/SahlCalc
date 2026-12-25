package com.sahl.calc

import android.content.Context
import java.math.BigDecimal

/**
 * Pure Kotlin/BigDecimal calculator memory state machine (MC / MR / M+ / M-).
 * Separated from Android storage so all memory operations are directly unit-testable.
 */
class CalculatorMemory(initialValue: BigDecimal = BigDecimal.ZERO, initialHasValue: Boolean = false) {
    var value: BigDecimal = initialValue
        private set
    var hasValue: Boolean = initialHasValue
        private set

    fun clear() {
        value = BigDecimal.ZERO
        hasValue = false
    }

    fun recall(): BigDecimal? = if (hasValue) value else null

    fun add(delta: BigDecimal) {
        value = value.add(delta).stripTrailingZeros()
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            value = BigDecimal.ZERO
        }
        hasValue = true
    }

    fun subtract(delta: BigDecimal) {
        add(delta.negate())
    }
}

/** Persistent wrapper for calculator memory in SharedPreferences. */
object MemoryStore {
    private const val KEY_VALUE = "calc_mem_value"
    private const val KEY_HAS = "calc_mem_has"

    fun load(ctx: Context): CalculatorMemory {
        val prefs = SahlUi.prefs(ctx)
        val has = prefs.getBoolean(KEY_HAS, false)
        val raw = prefs.getString(KEY_VALUE, null)
        val value = if (has && !raw.isNullOrBlank()) {
            runCatching { BigDecimal(raw) }.getOrDefault(BigDecimal.ZERO)
        } else {
            BigDecimal.ZERO
        }
        return CalculatorMemory(value, has)
    }

    fun save(ctx: Context, memory: CalculatorMemory) {
        SahlUi.prefs(ctx).edit()
            .putBoolean(KEY_HAS, memory.hasValue)
            .putString(KEY_VALUE, if (memory.hasValue) memory.value.toPlainString() else null)
            .apply()
    }
}
