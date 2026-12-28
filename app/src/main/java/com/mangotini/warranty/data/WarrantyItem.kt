package com.mangotini.warranty.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "items")
data class WarrantyItem(
    @PrimaryKey val id: String,
    val name: String,
    val shop: String,
    val purchaseDateEpochDay: Long,
    val priceMinor: Long?,
    val currencyCode: String,
    val warrantyMonths: Int,
    val warrantyEndEpochDay: Long,
    val endDateEdited: Boolean,
    val modelOrSerial: String?,
    val note: String?,
    val receiptPhoto: String?,
    val itemPhoto: String?,
    val reminderSentAtEpochMillis: Long?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
) {
    val purchaseDate: LocalDate get() = LocalDate.ofEpochDay(purchaseDateEpochDay)
    val endDate: LocalDate get() = LocalDate.ofEpochDay(warrantyEndEpochDay)
}
