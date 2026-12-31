package com.sahl.calc

import java.math.BigDecimal
import java.math.MathContext

data class ChangeResult(val delta: BigDecimal, val percentChange: BigDecimal?)

data class DiscountVatResult(
    val discountAmount: BigDecimal,
    val subtotalAfterDiscount: BigDecimal,
    val vatAmount: BigDecimal,
    val finalPrice: BigDecimal,
    val totalSaved: BigDecimal,
)

data class ReverseVatResult(
    val grossPrice: BigDecimal,
    val netPrice: BigDecimal,
    val vatAmount: BigDecimal,
)

/** Quick percentage, % change, discount/VAT, and reverse VAT calculation helpers. */
object PercentageCalculator {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal("100")

    fun percentOf(percent: BigDecimal, value: BigDecimal): BigDecimal =
        value.multiply(percent, MC).divide(HUNDRED, MC)

    fun percentChange(from: BigDecimal, to: BigDecimal): ChangeResult {
        val delta = to.subtract(from, MC)
        val pct = if (from.compareTo(BigDecimal.ZERO) == 0) {
            null
        } else {
            delta.divide(from.abs(), MC).multiply(HUNDRED, MC)
        }
        return ChangeResult(delta, pct)
    }

    fun discountAndVat(
        originalPrice: BigDecimal,
        discountPercent: BigDecimal,
        vatPercent: BigDecimal,
    ): DiscountVatResult {
        val discountAmount = percentOf(discountPercent, originalPrice)
        val subtotal = originalPrice.subtract(discountAmount, MC)
        val vatAmount = percentOf(vatPercent, subtotal)
        val finalPrice = subtotal.add(vatAmount, MC)
        return DiscountVatResult(
            discountAmount = discountAmount,
            subtotalAfterDiscount = subtotal,
            vatAmount = vatAmount,
            finalPrice = finalPrice,
            totalSaved = discountAmount,
        )
    }

    fun reverseVat(
        grossPrice: BigDecimal,
        vatPercent: BigDecimal,
    ): ReverseVatResult {
        val divisor = BigDecimal.ONE.add(vatPercent.divide(HUNDRED, MC), MC)
        val netPrice = if (divisor.compareTo(BigDecimal.ZERO) == 0) {
            grossPrice
        } else {
            grossPrice.divide(divisor, MC)
        }
        val vatAmount = grossPrice.subtract(netPrice, MC)
        return ReverseVatResult(
            grossPrice = grossPrice,
            netPrice = netPrice,
            vatAmount = vatAmount,
        )
    }
}
