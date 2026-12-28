package com.mangotini.warranty

import com.mangotini.warranty.domain.Money
import com.mangotini.warranty.domain.WarrantyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

class WarrantyMathTest {
    @Test
    fun monthEndsAreClamped() {
        assertEquals(LocalDate.of(2027, 2, 28), WarrantyMath.calculatedEnd(LocalDate.of(2027, 1, 31), 1))
        assertEquals(LocalDate.of(2028, 2, 29), WarrantyMath.calculatedEnd(LocalDate.of(2028, 1, 31), 1))
        assertEquals(LocalDate.of(2027, 3, 31), WarrantyMath.calculatedEnd(LocalDate.of(2027, 1, 31), 2))
        assertEquals(LocalDate.of(2028, 1, 31), WarrantyMath.calculatedEnd(LocalDate.of(2027, 1, 31), 12))
    }

    @Test
    fun daysLeftAndStatusText() {
        val today = LocalDate.of(2026, 12, 28)
        assertEquals(0L, WarrantyMath.daysLeft(today, today))
        assertEquals(12L, WarrantyMath.daysLeft(LocalDate.of(2027, 1, 9), today))
        assertEquals(-2L, WarrantyMath.daysLeft(LocalDate.of(2026, 12, 26), today))
        assertEquals("Ends today", WarrantyMath.statusText(0))
        assertEquals("1 day left", WarrantyMath.statusText(1))
        assertEquals("12 days left", WarrantyMath.statusText(12))
        assertEquals("Expired yesterday", WarrantyMath.statusText(-1))
        assertEquals("Expired 5 days ago", WarrantyMath.statusText(-5))
    }

    @Test
    fun endingSoonUsesLeadTimeAndSkipsExpired() {
        val today = LocalDate.of(2026, 12, 28)
        assertTrue(WarrantyMath.isEndingSoon(today, today, 30))
        assertTrue(WarrantyMath.isEndingSoon(today.plusDays(30), today, 30))
        assertFalse(WarrantyMath.isEndingSoon(today.plusDays(31), today, 30))
        assertFalse(WarrantyMath.isEndingSoon(today.minusDays(1), today, 30))
        assertFalse(WarrantyMath.isInWarranty(today.minusDays(1), today))
        assertTrue(WarrantyMath.isInWarranty(today, today))
    }

    @Test
    fun dateFormattingAndParsing() {
        val date = LocalDate.of(2027, 3, 5)
        assertEquals("2027-03-05", WarrantyMath.formatIso(date))
        assertEquals(date, WarrantyMath.parseIso("2027-03-05"))
        val expected = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        assertEquals(expected, WarrantyMath.formatDate(date))
    }

    @Test
    fun moneyParsingAndFormatting() {
        val gbp = Currency.getInstance("GBP")
        val jpy = Currency.getInstance("JPY")
        assertEquals(1299L, Money.parseToMinor("12.99", gbp))
        assertEquals(129950L, Money.parseToMinor("1,299.50", gbp))
        assertEquals(1200L, Money.parseToMinor("1200", jpy))
        assertNull(Money.parseToMinor("12.999", gbp))
        assertNull(Money.parseToMinor("12.5", jpy))
        assertNull(Money.parseToMinor("abc", gbp))
        assertNull(Money.parseToMinor("-1", gbp))
        assertNull(Money.parseToMinor("", gbp))
        assertEquals("12.99", Money.formatPlain(1299L, "GBP"))
        assertEquals("1200", Money.formatPlain(1200L, "JPY"))
        assertTrue(Money.format(1299L, "GBP").contains("12.99"))
        assertEquals("GBP", Currency.getInstance(Locale.UK).currencyCode)
        assertTrue(Money.isValidCurrencyCode("GBP"))
        assertFalse(Money.isValidCurrencyCode("gbp"))
        assertFalse(Money.isValidCurrencyCode("ZZZ"))
    }
}
