package com.sahl.calc

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class UnitConverterTest {

    private fun unit(cat: UnitCategory, sym: String) = cat.units.first { it.symbol == sym }

    @Test fun lengthConversions() {
        val mToKm = UnitConverter.convert(BigDecimal("1500"), unit(UnitCategory.LENGTH, "m"), unit(UnitCategory.LENGTH, "km"), UnitCategory.LENGTH)
        assertEquals(0, mToKm.compareTo(BigDecimal("1.5")))
        val inToCm = UnitConverter.convert(BigDecimal("10"), unit(UnitCategory.LENGTH, "in"), unit(UnitCategory.LENGTH, "cm"), UnitCategory.LENGTH)
        assertEquals(25.4, inToCm.toDouble(), 1e-9)
    }

    @Test fun weightConversions() {
        val kgToG = UnitConverter.convert(BigDecimal("2.5"), unit(UnitCategory.WEIGHT, "kg"), unit(UnitCategory.WEIGHT, "g"), UnitCategory.WEIGHT)
        assertEquals(0, kgToG.compareTo(BigDecimal("2500")))
        val lbToKg = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.WEIGHT, "lb"), unit(UnitCategory.WEIGHT, "kg"), UnitCategory.WEIGHT)
        assertEquals(0.45359237, lbToKg.toDouble(), 1e-8)
    }

    @Test fun temperatureRoundTrips() {
        val cToF = UnitConverter.convert(BigDecimal("100"), unit(UnitCategory.TEMPERATURE, "°C"), unit(UnitCategory.TEMPERATURE, "°F"), UnitCategory.TEMPERATURE)
        assertEquals(212.0, cToF.toDouble(), 1e-9)
        val fToC = UnitConverter.convert(BigDecimal("32"), unit(UnitCategory.TEMPERATURE, "°F"), unit(UnitCategory.TEMPERATURE, "°C"), UnitCategory.TEMPERATURE)
        assertEquals(0.0, fToC.toDouble(), 1e-9)
        val cToK = UnitConverter.convert(BigDecimal("0"), unit(UnitCategory.TEMPERATURE, "°C"), unit(UnitCategory.TEMPERATURE, "K"), UnitCategory.TEMPERATURE)
        assertEquals(273.15, cToK.toDouble(), 1e-9)
        val kToF = UnitConverter.convert(BigDecimal("310.15"), unit(UnitCategory.TEMPERATURE, "K"), unit(UnitCategory.TEMPERATURE, "°F"), UnitCategory.TEMPERATURE)
        assertEquals(98.6, kToF.toDouble(), 1e-6)
    }

    @Test fun biomedicalPressureConversions() {
        val barToKpa = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.PRESSURE, "bar"), unit(UnitCategory.PRESSURE, "kPa"), UnitCategory.PRESSURE)
        assertEquals(0, barToKpa.compareTo(BigDecimal("100")))
        val barToPsi = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.PRESSURE, "bar"), unit(UnitCategory.PRESSURE, "psi"), UnitCategory.PRESSURE)
        assertEquals(14.50377377, barToPsi.toDouble(), 1e-6)
        val atmToMmHg = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.PRESSURE, "atm"), unit(UnitCategory.PRESSURE, "mmHg"), UnitCategory.PRESSURE)
        assertEquals(760.0, atmToMmHg.toDouble(), 0.01)
        val kpaToMmHg = UnitConverter.convert(BigDecimal("16"), unit(UnitCategory.PRESSURE, "kPa"), unit(UnitCategory.PRESSURE, "mmHg"), UnitCategory.PRESSURE)
        assertEquals(120.0098, kpaToMmHg.toDouble(), 0.05) // systolic BP ~120 mmHg
    }

    @Test fun dataSizeSiAndBinary() {
        val kbToB = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.DATA_SIZE, "KB"), unit(UnitCategory.DATA_SIZE, "B"), UnitCategory.DATA_SIZE)
        assertEquals(0, kbToB.compareTo(BigDecimal("1000")))
        val kibToB = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.DATA_SIZE, "KiB"), unit(UnitCategory.DATA_SIZE, "B"), UnitCategory.DATA_SIZE)
        assertEquals(0, kibToB.compareTo(BigDecimal("1024")))
    }

    @Test fun areaVolumeSpeedAndIdentity() {
        val haToM2 = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.AREA, "ha"), unit(UnitCategory.AREA, "m²"), UnitCategory.AREA)
        assertEquals(0, haToM2.compareTo(BigDecimal("10000")))
        val lToMl = UnitConverter.convert(BigDecimal("1.5"), unit(UnitCategory.VOLUME, "L"), unit(UnitCategory.VOLUME, "mL"), UnitCategory.VOLUME)
        assertEquals(0, lToMl.compareTo(BigDecimal("1500")))
        val msToKmh = UnitConverter.convert(BigDecimal("10"), unit(UnitCategory.SPEED, "m/s"), unit(UnitCategory.SPEED, "km/h"), UnitCategory.SPEED)
        assertEquals(36.0, msToKmh.toDouble(), 1e-6)
        val same = UnitConverter.convert(BigDecimal("42.7"), unit(UnitCategory.LENGTH, "m"), unit(UnitCategory.LENGTH, "m"), UnitCategory.LENGTH)
        assertEquals(0, same.compareTo(BigDecimal("42.7")))
    }

    @Test fun flowRatePowerAndEnergyConversions() {
        val lMinToMlHr = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.FLOW_RATE, "L/min"), unit(UnitCategory.FLOW_RATE, "mL/hr"), UnitCategory.FLOW_RATE)
        assertEquals(60000.0, lMinToMlHr.toDouble(), 1e-3)
        val gpmToLMin = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.FLOW_RATE, "GPM"), unit(UnitCategory.FLOW_RATE, "L/min"), UnitCategory.FLOW_RATE)
        assertEquals(3.785411784, gpmToLMin.toDouble(), 1e-6)

        val kwToW = UnitConverter.convert(BigDecimal("2.5"), unit(UnitCategory.POWER, "kW"), unit(UnitCategory.POWER, "W"), UnitCategory.POWER)
        assertEquals(0, kwToW.compareTo(BigDecimal("2500")))
        val kwToBtuH = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.POWER, "kW"), unit(UnitCategory.POWER, "BTU/h"), UnitCategory.POWER)
        assertEquals(3412.1416, kwToBtuH.toDouble(), 0.05)

        val kcalToJ = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.ENERGY, "kcal"), unit(UnitCategory.ENERGY, "J"), UnitCategory.ENERGY)
        assertEquals(4184.0, kcalToJ.toDouble(), 1e-6)
        val kwhToKcal = UnitConverter.convert(BigDecimal("1"), unit(UnitCategory.ENERGY, "kWh"), unit(UnitCategory.ENERGY, "kcal"), UnitCategory.ENERGY)
        assertEquals(860.42, kwhToKcal.toDouble(), 0.05)
    }
}
