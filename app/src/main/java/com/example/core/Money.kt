package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Exact minor-unit monetary arithmetic utilities.
 *
 * All money values are stored in Room as Long minor units according to each currency's
 * ISO 4217 decimal precision (e.g. BDT/USD = 2 decimals -> 100 poisha/cents per unit,
 * JPY = 0 decimals, KWD/BHD/OMR = 3 decimals).
 *
 * Floating-point types (Float/Double) are NEVER used for financial storage or summation.
 */
object Money {

    private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun pow10(decimals: Int): BigDecimal {
        val safe = decimals.coerceIn(0, 6)
        return BigDecimal.TEN.pow(safe)
    }

    /**
     * Parses a user-entered string (supports both ASCII and Bengali digits, strips commas/spaces)
     * into exact minor units for [decimals]. Returns null if invalid or overflowing Long.
     */
    fun parseToMinor(raw: String, decimals: Int): Long? {
        val normalized = toAsciiDigits(raw)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (normalized.isEmpty()) return null
        return try {
            val bd = BigDecimal(normalized)
            val scaled = bd.multiply(pow10(decimals)).setScale(0, RoundingMode.HALF_UP)
            scaled.longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts minor units to a BigDecimal major value with exact scale.
     */
    fun minorToBigDecimal(minor: Long, decimals: Int): BigDecimal {
        val safe = decimals.coerceIn(0, 6)
        return BigDecimal.valueOf(minor, safe)
    }

    /**
     * Converts minor units from one currency to another using an exact decimal rate string.
     * Example: 100 USD -> BDT with rate "119.50" returns minor BDT.
     */
    fun convertMinor(
        amountMinor: Long,
        fromDecimals: Int,
        toDecimals: Int,
        rateDecimalStr: String
    ): Long? {
        return try {
            val rate = BigDecimal(toAsciiDigits(rateDecimalStr).trim())
            if (rate.compareTo(BigDecimal.ZERO) <= 0) return null
            val fromMajor = minorToBigDecimal(amountMinor, fromDecimals)
            val toMajor = fromMajor.multiply(rate)
            toMajor.multiply(pow10(toDecimals)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Multiplies a unit price in minor units by a quantity string (supports kg/g/L decimals)
     * cleanly using BigDecimal and rounds HALF_UP to exact minor units.
     */
    fun multiplyQuantity(unitPriceMinor: Long, quantityStr: String, decimals: Int): Long {
        return try {
            val qty = BigDecimal(toAsciiDigits(quantityStr).replace(",", "").trim())
            if (qty.compareTo(BigDecimal.ZERO) < 0) return 0L
            val priceMajor = minorToBigDecimal(unitPriceMinor, decimals)
            priceMajor.multiply(qty).multiply(pow10(decimals)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            0L
        }
    }

    fun formatInputString(minor: Long, decimals: Int): String {
        val bd = minorToBigDecimal(minor, decimals)
        return if (decimals == 0) bd.toBigInteger().toString() else bd.stripTrailingZeros().toPlainString()
    }

    fun format(
        minor: Long,
        symbol: String,
        decimals: Int = 2,
        useBengaliDigits: Boolean = false,
        showSign: Boolean = false,
        includeSymbol: Boolean = true,
        grouping: Boolean = true
    ): String {
        val safeDec = decimals.coerceIn(0, 4)
        val isNeg = minor < 0L
        val absMinor = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(minor)
        val majorBd = minorToBigDecimal(absMinor, safeDec)

        val pattern = buildString {
            append(if (grouping) "#,##0" else "0")
            if (safeDec > 0) {
                append('.')
                repeat(safeDec) { append('0') }
            }
        }
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat(pattern, symbols)
        df.roundingMode = RoundingMode.HALF_UP
        var formatted = df.format(majorBd)
        if (useBengaliDigits) {
            formatted = toBengaliDigits(formatted)
        }
        val sign = when {
            isNeg -> "-"
            showSign && minor > 0L -> "+"
            else -> ""
        }
        return if (includeSymbol && symbol.isNotEmpty()) {
            "$sign$symbol $formatted"
        } else {
            "$sign$formatted"
        }
    }

    fun safeAdd(a: Long, b: Long): Long {
        return try {
            Math.addExact(a, b)
        } catch (_: ArithmeticException) {
            if (a > 0 && b > 0) Long.MAX_VALUE else Long.MIN_VALUE
        }
    }

    fun safeSubtract(a: Long, b: Long): Long {
        return try {
            Math.subtractExact(a, b)
        } catch (_: ArithmeticException) {
            if (a >= 0 && b < 0) Long.MAX_VALUE else Long.MIN_VALUE
        }
    }

    fun toBengaliDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            if (ch in '0'..'9') append(BENGALI_DIGITS[ch - '0']) else append(ch)
        }
    }

    fun toAsciiDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            val idx = BENGALI_DIGITS.indexOf(ch)
            if (idx >= 0) append(('0'.code + idx).toChar()) else append(ch)
        }
    }
}
