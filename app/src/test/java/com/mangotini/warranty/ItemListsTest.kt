package com.mangotini.warranty

import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.domain.ItemLists
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ItemListsTest {
    private val today = LocalDate.of(2026, 12, 28)

    private fun item(id: String, name: String, end: LocalDate) = WarrantyItem(
        id = id,
        name = name,
        shop = "Shop",
        purchaseDateEpochDay = today.minusMonths(12).toEpochDay(),
        priceMinor = null,
        currencyCode = "GBP",
        warrantyMonths = 12,
        warrantyEndEpochDay = end.toEpochDay(),
        endDateEdited = false,
        modelOrSerial = null,
        note = null,
        receiptPhoto = null,
        itemPhoto = null,
        reminderSentAtEpochMillis = null,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L
    )

    @Test
    fun tabsAreSplitAndSortedSoonestFirst() {
        val items = listOf(
            item("fridge", "Fridge", today.plusDays(60)),
            item("old", "Old toaster", today.minusDays(10)),
            item("laptop", "Laptop", today.plusDays(10)),
            item("toaster", "New toaster", today.minusDays(1)),
            item("today", "Phone", today)
        )
        val active = ItemLists.inWarranty(items, today)
        val expired = ItemLists.expired(items, today)
        assertEquals(listOf("Phone", "Laptop", "Fridge"), active.map { it.name })
        assertEquals(listOf("Old toaster", "New toaster"), expired.map { it.name })
    }

    @Test
    fun endingSoonCountUsesLeadTime() {
        val items = listOf(
            item("a", "A", today.plusDays(7)),
            item("b", "B", today.plusDays(8)),
            item("c", "C", today.plusDays(30)),
            item("d", "D", today.plusDays(31)),
            item("e", "E", today.minusDays(1))
        )
        assertEquals(1, ItemLists.endingSoonCount(items, today, 7))
        assertEquals(3, ItemLists.endingSoonCount(items, today, 30))
        assertEquals(0, ItemLists.endingSoonCount(emptyList(), today, 30))
    }
}
