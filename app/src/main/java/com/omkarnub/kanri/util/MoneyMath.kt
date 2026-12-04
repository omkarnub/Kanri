package com.omkarnub.kanri.util

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Exact monetary arithmetic in integer minor units (paise / cents) and [BigDecimal]
 * to eliminate IEEE-754 binary floating-point drift (e.g. 0.1 + 0.2 == 0.30000000000000004).
 */
object MoneyMath {

    private val HUNDRED = BigDecimal(100)

    /** Converts a Double currency amount to exact integer paise (HALF_UP). Non-finite values become 0L. */
    fun toPaise(amount: Double): Long {
        if (!amount.isFinite()) return 0L
        return BigDecimal.valueOf(amount)
            .multiply(HUNDRED)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /** Parses a decimal string (with optional commas) directly to exact integer paise without Double intermediate. */
    fun parseToPaise(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace(",", "").trim()
        return try {
            BigDecimal(cleaned)
                .multiply(HUNDRED)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /** Converts integer paise back to a clean 2-decimal Double without -0.0. */
    fun fromPaise(paise: Long): Double {
        if (paise == 0L) return 0.0
        return BigDecimal.valueOf(paise, 2).toDouble()
    }

    /** Rounds any Double to exact 2 decimal places (HALF_UP), normalizing -0.0 and non-finite values to 0.0. */
    fun roundTo2Decimals(amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        val rounded = fromPaise(toPaise(amount))
        return if (abs(rounded) < 0.0001) 0.0 else rounded
    }

    fun add(a: Double, b: Double): Double = fromPaise(toPaise(a) + toPaise(b))

    fun subtract(a: Double, b: Double): Double = fromPaise(toPaise(a) - toPaise(b))

    fun sumAmounts(amounts: Iterable<Double>): Double {
        var totalPaise = 0L
        for (amt in amounts) {
            totalPaise += toPaise(amt)
        }
        return fromPaise(totalPaise)
    }

    /** Divides [numerator] by [divisor] with exact HALF_UP 2-decimal rounding. */
    fun divide(numerator: Double, divisor: Int): Double {
        if (!numerator.isFinite() || divisor <= 0) return 0.0
        return BigDecimal.valueOf(toPaise(numerator), 2)
            .divide(BigDecimal.valueOf(divisor.toLong()), 2, RoundingMode.HALF_UP)
            .toDouble()
    }
}
