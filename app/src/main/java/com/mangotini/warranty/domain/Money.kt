package com.mangotini.warranty.domain

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Price parsing and display. Prices are stored as whole minor units (pence, cents). */
object Money {
    private const val MAX_MINOR = 9_999_999_999_999L
    private val PLAIN = Regex("""^\d+(\.\d+)?$""")

    fun defaultCurrencyCode(): String = Currency.getInstance(Locale.getDefault()).currencyCode

    /** Blank means "no price". Returns null for a malformed or too-large amount. */
    fun parseToMinor(input: String, currency: Currency): Long? {
        val clean = input.trim().replace(",", "")
        if (clean.isEmpty()) return null
        if (!PLAIN.matches(clean)) return null
        val decimal = runCatching { BigDecimal(clean) }.getOrNull() ?: return null
        val digits = currency.defaultFractionDigits.coerceAtLeast(0)
        val fraction = clean.substringAfter('.', "")
        if (fraction.length > digits) return null
        val minor = runCatching { decimal.movePointRight(digits).longValueExact() }.getOrNull() ?: return null
        if (minor < 0L || minor > MAX_MINOR) return null
        return minor
    }

    fun format(minor: Long, currencyCode: String): String {
        val currency = currencyOrFallback(currencyCode)
        val format = NumberFormat.getCurrencyInstance()
        format.currency = currency
        return format.format(BigDecimal.valueOf(minor, currency.defaultFractionDigits.coerceAtLeast(0)))
    }

    /** Plain amount for editing, without a currency symbol or grouping. */
    fun formatPlain(minor: Long, currencyCode: String): String {
        val currency = currencyOrFallback(currencyCode)
        return BigDecimal.valueOf(minor, currency.defaultFractionDigits.coerceAtLeast(0)).toPlainString()
    }

    fun isValidCurrencyCode(code: String): Boolean =
        code.length == 3 && code == code.uppercase(Locale.ROOT) && runCatching { Currency.getInstance(code) }.isSuccess

    private fun currencyOrFallback(code: String): Currency =
        runCatching { Currency.getInstance(code) }.getOrElse { Currency.getInstance("USD") }
}
