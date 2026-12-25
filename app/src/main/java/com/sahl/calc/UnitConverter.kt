package com.sahl.calc

import java.math.BigDecimal
import java.math.MathContext

enum class UnitCategory(val id: String, val units: List<UnitDef>) {
    LENGTH(
        "length",
        listOf(
            UnitDef("mm", "0.001"),
            UnitDef("cm", "0.01"),
            UnitDef("m", "1"),
            UnitDef("km", "1000"),
            UnitDef("in", "0.0254"),
            UnitDef("ft", "0.3048"),
            UnitDef("yd", "0.9144"),
            UnitDef("mi", "1609.344"),
        ),
    ),
    WEIGHT(
        "weight",
        listOf(
            UnitDef("mg", "0.000001"),
            UnitDef("g", "0.001"),
            UnitDef("kg", "1"),
            UnitDef("t", "1000"),
            UnitDef("oz", "0.028349523125"),
            UnitDef("lb", "0.45359237"),
        ),
    ),
    TEMPERATURE(
        "temperature",
        listOf(
            UnitDef("°C", "1"),
            UnitDef("°F", "1"),
            UnitDef("K", "1"),
        ),
    ),
    AREA(
        "area",
        listOf(
            UnitDef("mm²", "0.000001"),
            UnitDef("cm²", "0.0001"),
            UnitDef("m²", "1"),
            UnitDef("ha", "10000"),
            UnitDef("km²", "1000000"),
            UnitDef("ft²", "0.09290304"),
            UnitDef("yd²", "0.83612736"),
            UnitDef("ac", "4046.8564224"),
            UnitDef("mi²", "2589988.110336"),
        ),
    ),
    VOLUME(
        "volume",
        listOf(
            UnitDef("mL", "0.001"),
            UnitDef("L", "1"),
            UnitDef("m³", "1000"),
            UnitDef("tsp", "0.00492892159375"),
            UnitDef("tbsp", "0.01478676478125"),
            UnitDef("fl oz", "0.0295735295625"),
            UnitDef("cup", "0.2365882365"),
            UnitDef("gal", "3.785411784"),
        ),
    ),
    SPEED(
        "speed",
        listOf(
            UnitDef("m/s", "1"),
            UnitDef("km/h", "0.2777777777777778"),
            UnitDef("mph", "0.44704"),
            UnitDef("kn", "0.5144444444444444"),
            UnitDef("ft/s", "0.3048"),
        ),
    ),
    DATA_SIZE(
        "data",
        listOf(
            UnitDef("B", "1"),
            UnitDef("KB", "1000"),
            UnitDef("MB", "1000000"),
            UnitDef("GB", "1000000000"),
            UnitDef("TB", "1000000000000"),
            UnitDef("KiB", "1024"),
            UnitDef("MiB", "1048576"),
            UnitDef("GiB", "1073741824"),
            UnitDef("TiB", "1099511627776"),
        ),
    ),
    PRESSURE(
        "pressure",
        listOf(
            UnitDef("Pa", "1"),
            UnitDef("kPa", "1000"),
            UnitDef("bar", "100000"),
            UnitDef("mbar", "100"),
            UnitDef("psi", "6894.757293168361"),
            UnitDef("mmHg", "133.322387415"),
            UnitDef("Torr", "133.32236842105263"),
            UnitDef("atm", "101325"),
        ),
    ),
    FLOW_RATE(
        "flow_rate",
        listOf(
            UnitDef("L/min", "1"),
            UnitDef("mL/min", "0.001"),
            UnitDef("mL/hr", "0.000016666666666666667"),
            UnitDef("L/hr", "0.016666666666666667"),
            UnitDef("L/s", "60"),
            UnitDef("m³/h", "16.666666666666667"),
            UnitDef("GPM", "3.785411784"),
        ),
    ),
    POWER(
        "power",
        listOf(
            UnitDef("W", "1"),
            UnitDef("kW", "1000"),
            UnitDef("MW", "1000000"),
            UnitDef("hp", "745.6998715822702"),
            UnitDef("BTU/h", "0.2930710701722222"),
            UnitDef("kcal/h", "1.163"),
        ),
    ),
    ENERGY(
        "energy",
        listOf(
            UnitDef("J", "1"),
            UnitDef("kJ", "1000"),
            UnitDef("cal", "4.184"),
            UnitDef("kcal", "4184"),
            UnitDef("Wh", "3600"),
            UnitDef("kWh", "3600000"),
            UnitDef("BTU", "1055.05585262"),
        ),
    ),
}

data class UnitDef(val symbol: String, val factorToBase: String) {
    val factor: BigDecimal get() = BigDecimal(factorToBase)
}

/** Fully offline exact BigDecimal unit conversion engine. */
object UnitConverter {
    private val MC = MathContext.DECIMAL128
    private val NINE = BigDecimal("9")
    private val FIVE = BigDecimal("5")
    private val THIRTY_TWO = BigDecimal("32")
    private val KELVIN_OFFSET = BigDecimal("273.15")

    fun convert(value: BigDecimal, from: UnitDef, to: UnitDef, category: UnitCategory): BigDecimal {
        if (from.symbol == to.symbol) return value
        return if (category == UnitCategory.TEMPERATURE) {
            val celsius = when (from.symbol) {
                "°C" -> value
                "°F" -> value.subtract(THIRTY_TWO, MC).multiply(FIVE, MC).divide(NINE, MC)
                "K" -> value.subtract(KELVIN_OFFSET, MC)
                else -> value
            }
            when (to.symbol) {
                "°C" -> celsius
                "°F" -> celsius.multiply(NINE, MC).divide(FIVE, MC).add(THIRTY_TWO, MC)
                "K" -> celsius.add(KELVIN_OFFSET, MC)
                else -> celsius
            }
        } else {
            val baseValue = value.multiply(from.factor, MC)
            baseValue.divide(to.factor, MC)
        }
    }

    fun convertAll(value: BigDecimal, from: UnitDef, category: UnitCategory): List<Pair<UnitDef, BigDecimal>> =
        category.units.map { unit -> unit to convert(value, from, unit, category) }
}
