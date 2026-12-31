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
            UnitDef("ct", "0.0002"),
            UnitDef("tola", "0.0116638038"),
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
            UnitDef("feddan", "4200.833333333333"),
            UnitDef("qirat", "175.0347222222222"),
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
    TIME(
        "time",
        listOf(
            UnitDef("ms", "0.001"),
            UnitDef("s", "1"),
            UnitDef("min", "60"),
            UnitDef("h", "3600"),
            UnitDef("d", "86400"),
            UnitDef("wk", "604800"),
            UnitDef("mo", "2629746"),
            UnitDef("yr", "31556952"),
        ),
    ),
    FUEL(
        "fuel",
        listOf(
            UnitDef("km/L", "1"),
            UnitDef("L/100km", "1"),
            UnitDef("mpg (US)", "0.425143707430272"),
            UnitDef("mpg (UK)", "0.3540061899346471"),
        ),
    ),
    ANGLE(
        "angle",
        listOf(
            UnitDef("°", "1"),
            UnitDef("rad", "57.29577951308232"),
            UnitDef("grad", "0.9"),
            UnitDef("arcmin", "0.016666666666666666"),
            UnitDef("arcsec", "0.0002777777777777778"),
            UnitDef("turn", "360"),
        ),
    ),
    FREQUENCY(
        "frequency",
        listOf(
            UnitDef("Hz", "1"),
            UnitDef("kHz", "1000"),
            UnitDef("MHz", "1000000"),
            UnitDef("GHz", "1000000000"),
            UnitDef("RPM", "0.016666666666666667"),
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
    private val HUNDRED = BigDecimal("100")
    private val MPG_US_TO_KML = BigDecimal("0.425143707430272")
    private val MPG_UK_TO_KML = BigDecimal("0.3540061899346471")

    private val UNIT_NAMES_EN: Map<String, String> = mapOf(
        // Length
        "mm" to "Millimeter", "cm" to "Centimeter", "m" to "Meter", "km" to "Kilometer",
        "in" to "Inch", "ft" to "Foot", "yd" to "Yard", "mi" to "Mile",
        // Weight
        "mg" to "Milligram", "g" to "Gram", "kg" to "Kilogram", "t" to "Metric Ton",
        "oz" to "Ounce", "lb" to "Pound", "ct" to "Carat", "tola" to "Tola",
        // Temperature
        "°C" to "Celsius", "°F" to "Fahrenheit", "K" to "Kelvin",
        // Area
        "mm²" to "Square Millimeter", "cm²" to "Square Centimeter", "m²" to "Square Meter",
        "ha" to "Hectare", "km²" to "Square Kilometer", "ft²" to "Square Foot",
        "yd²" to "Square Yard", "ac" to "Acre", "mi²" to "Square Mile",
        "feddan" to "Feddan", "qirat" to "Qirat",
        // Volume
        "mL" to "Milliliter", "L" to "Liter", "m³" to "Cubic Meter",
        "tsp" to "Teaspoon", "tbsp" to "Tablespoon", "fl oz" to "Fluid Ounce",
        "cup" to "Cup", "gal" to "US Gallon",
        // Speed
        "m/s" to "Meters per Second", "km/h" to "Kilometers per Hour",
        "mph" to "Miles per Hour", "kn" to "Knot", "ft/s" to "Feet per Second",
        // Data
        "B" to "Byte", "KB" to "Kilobyte", "MB" to "Megabyte", "GB" to "Gigabyte", "TB" to "Terabyte",
        "KiB" to "Kibibyte", "MiB" to "Mebibyte", "GiB" to "Gibibyte", "TiB" to "Tebibyte",
        // Pressure
        "Pa" to "Pascal", "kPa" to "Kilopascal", "bar" to "Bar", "mbar" to "Millibar",
        "psi" to "PSI", "mmHg" to "Millimeter of Mercury", "Torr" to "Torr", "atm" to "Atmosphere",
        // Flow rate
        "L/min" to "Liters per Minute", "mL/min" to "Milliliters per Minute",
        "mL/hr" to "Milliliters per Hour", "L/hr" to "Liters per Hour",
        "L/s" to "Liters per Second", "m³/h" to "Cubic Meters per Hour",
        "GPM" to "Gallons per Minute",
        // Power
        "W" to "Watt", "kW" to "Kilowatt", "MW" to "Megawatt",
        "hp" to "Horsepower", "BTU/h" to "BTU per Hour", "kcal/h" to "Kilocalories per Hour",
        // Energy
        "J" to "Joule", "kJ" to "Kilojoule", "cal" to "Calorie", "kcal" to "Kilocalorie",
        "Wh" to "Watt-hour", "kWh" to "Kilowatt-hour", "BTU" to "BTU",
        // Time
        "ms" to "Millisecond", "s" to "Second", "min" to "Minute", "h" to "Hour",
        "d" to "Day", "wk" to "Week", "mo" to "Month", "yr" to "Year",
        // Fuel
        "km/L" to "Kilometers per Liter", "L/100km" to "Liters per 100 km",
        "mpg (US)" to "Miles per Gallon (US)", "mpg (UK)" to "Miles per Gallon (UK)",
        // Angle
        "°" to "Degree", "rad" to "Radian", "grad" to "Gradian",
        "arcmin" to "Arcminute", "arcsec" to "Arcsecond", "turn" to "Turn",
        // Frequency
        "Hz" to "Hertz", "kHz" to "Kilohertz", "MHz" to "Megahertz",
        "GHz" to "Gigahertz", "RPM" to "Revolutions per Minute",
    )

    private val UNIT_NAMES_AR: Map<String, String> = mapOf(
        // Length
        "mm" to "مليمتر", "cm" to "سنتيمتر", "m" to "متر", "km" to "كيلومتر",
        "in" to "بوصة", "ft" to "قدم", "yd" to "ياردة", "mi" to "ميل",
        // Weight
        "mg" to "ملغ", "g" to "جرام", "kg" to "كيلوجرام", "t" to "طن متري",
        "oz" to "أونصة", "lb" to "رطل", "ct" to "قيراط", "tola" to "تولة",
        // Temperature
        "°C" to "مئوية", "°F" to "فهرنهايت", "K" to "كلفن",
        // Area
        "mm²" to "مليمتر مربع", "cm²" to "سنتيمتر مربع", "m²" to "متر مربع",
        "ha" to "هكتار", "km²" to "كيلومتر مربع", "ft²" to "قدم مربع",
        "yd²" to "ياردة مربعة", "ac" to "فدان إنجليزي", "mi²" to "ميل مربع",
        "feddan" to "فدان", "qirat" to "قيراط (مساحة)",
        // Volume
        "mL" to "مليلتر", "L" to "لتر", "m³" to "متر مكعب",
        "tsp" to "ملعقة صغيرة", "tbsp" to "ملعقة كبيرة", "fl oz" to "أونصة سائلة",
        "cup" to "كوب", "gal" to "غالون أمريكي",
        // Speed
        "m/s" to "متر/ثانية", "km/h" to "كيلومتر/ساعة",
        "mph" to "ميل/ساعة", "kn" to "عقدة", "ft/s" to "قدم/ثانية",
        // Data
        "B" to "بايت", "KB" to "كيلوبايت", "MB" to "ميجابايت", "GB" to "جيجابايت", "TB" to "تيرابايت",
        "KiB" to "كيبيبايت", "MiB" to "ميبيبايت", "GiB" to "جيبيبايت", "TiB" to "تيبيبايت",
        // Pressure
        "Pa" to "باسكال", "kPa" to "كيلوباسكال", "bar" to "بار", "mbar" to "مليبار",
        "psi" to "رطل/بوصة²", "mmHg" to "ملم زئبق", "Torr" to "تور", "atm" to "ضغط جوي",
        // Flow rate
        "L/min" to "لتر/دقيقة", "mL/min" to "مل/دقيقة",
        "mL/hr" to "مل/ساعة", "L/hr" to "لتر/ساعة",
        "L/s" to "لتر/ثانية", "m³/h" to "م³/ساعة",
        "GPM" to "غالون/دقيقة",
        // Power
        "W" to "واط", "kW" to "كيلوواط", "MW" to "ميجاواط",
        "hp" to "حصان", "BTU/h" to "وحدة حرارية/ساعة", "kcal/h" to "سعرة كبيرة/ساعة",
        // Energy
        "J" to "جول", "kJ" to "كيلوجول", "cal" to "سعرة", "kcal" to "سعرة كبيرة",
        "Wh" to "واط-ساعة", "kWh" to "كيلوواط-ساعة", "BTU" to "وحدة حرارية",
        // Time
        "ms" to "ملي ثانية", "s" to "ثانية", "min" to "دقيقة", "h" to "ساعة",
        "d" to "يوم", "wk" to "أسبوع", "mo" to "شهر", "yr" to "سنة",
        // Fuel
        "km/L" to "كم/لتر", "L/100km" to "لتر/١٠٠ كم",
        "mpg (US)" to "ميل/غالون (أمريكي)", "mpg (UK)" to "ميل/غالون (بريطاني)",
        // Angle
        "°" to "درجة", "rad" to "راديان", "grad" to "غراديان",
        "arcmin" to "دقيقة قوسية", "arcsec" to "ثانية قوسية", "turn" to "دورة كاملة",
        // Frequency
        "Hz" to "هرتز", "kHz" to "كيلوهرتز", "MHz" to "ميجاهرتز",
        "GHz" to "جيجاهرتز", "RPM" to "دورة/دقيقة",
    )

    fun unitName(symbol: String, isArabic: Boolean): String =
        (if (isArabic) UNIT_NAMES_AR[symbol] else UNIT_NAMES_EN[symbol]) ?: UNIT_NAMES_EN[symbol] ?: symbol

    fun searchUnits(query: String, isArabic: Boolean): List<Pair<UnitCategory, UnitDef>> {
        val q = query.trim().lowercase()
        val out = mutableListOf<Pair<UnitCategory, UnitDef>>()
        for (cat in UnitCategory.entries) {
            for (u in cat.units) {
                if (q.isEmpty() ||
                    u.symbol.lowercase().contains(q) ||
                    unitName(u.symbol, false).lowercase().contains(q) ||
                    unitName(u.symbol, true).lowercase().contains(q) ||
                    (isArabic && unitName(u.symbol, true).lowercase().contains(q))
                ) {
                    out.add(cat to u)
                }
            }
        }
        return out
    }

    fun convert(value: BigDecimal, from: UnitDef, to: UnitDef, category: UnitCategory): BigDecimal {
        if (from.symbol == to.symbol) return value
        return when (category) {
            UnitCategory.TEMPERATURE -> {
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
            }
            UnitCategory.FUEL -> {
                val kmPerL = when (from.symbol) {
                    "km/L" -> value
                    "L/100km" -> {
                        if (value.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO
                        HUNDRED.divide(value, MC)
                    }
                    "mpg (US)" -> value.multiply(MPG_US_TO_KML, MC)
                    "mpg (UK)" -> value.multiply(MPG_UK_TO_KML, MC)
                    else -> value
                }
                when (to.symbol) {
                    "km/L" -> kmPerL
                    "L/100km" -> {
                        if (kmPerL.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO
                        HUNDRED.divide(kmPerL, MC)
                    }
                    "mpg (US)" -> kmPerL.divide(MPG_US_TO_KML, MC)
                    "mpg (UK)" -> kmPerL.divide(MPG_UK_TO_KML, MC)
                    else -> kmPerL
                }
            }
            else -> {
                val baseValue = value.multiply(from.factor, MC)
                baseValue.divide(to.factor, MC)
            }
        }
    }

    fun convertAll(value: BigDecimal, from: UnitDef, category: UnitCategory): List<Pair<UnitDef, BigDecimal>> =
        category.units.map { unit -> unit to convert(value, from, unit, category) }
}
