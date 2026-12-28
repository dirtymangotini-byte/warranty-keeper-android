package com.mangotini.warranty.domain

import com.mangotini.warranty.data.WarrantyItem
import java.time.LocalDate

/** Home list rules: split by warranty state, always soonest end date first. */
object ItemLists {
    fun sorted(items: List<WarrantyItem>): List<WarrantyItem> =
        items.sortedWith(
            compareBy<WarrantyItem> { it.warrantyEndEpochDay }
                .thenBy { it.name.lowercase() }
                .thenBy { it.id }
        )

    fun inWarranty(items: List<WarrantyItem>, today: LocalDate): List<WarrantyItem> =
        sorted(items.filter { WarrantyMath.isInWarranty(it.endDate, today) })

    fun expired(items: List<WarrantyItem>, today: LocalDate): List<WarrantyItem> =
        sorted(items.filter { !WarrantyMath.isInWarranty(it.endDate, today) })

    fun endingSoonCount(items: List<WarrantyItem>, today: LocalDate, leadDays: Int): Int =
        items.count { WarrantyMath.isEndingSoon(it.endDate, today, leadDays) }
}
