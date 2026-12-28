package com.mangotini.warranty.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class WarrantyRepository(private val database: WarrantyDatabase) {
    private val dao = database.warrantyDao()

    val items: Flow<List<WarrantyItem>> = dao.observeAll()

    fun observeItem(id: String): Flow<WarrantyItem?> = dao.observeById(id)

    suspend fun getById(id: String): WarrantyItem? = dao.getById(id)

    suspend fun getAll(): List<WarrantyItem> = dao.getAll()

    suspend fun save(item: WarrantyItem) = dao.upsert(item)

    suspend fun delete(id: String) = dao.deleteById(id)

    suspend fun deleteAll() = dao.clear()

    suspend fun markReminderSent(id: String, sentAtEpochMs: Long): Int =
        dao.markReminderSent(id, sentAtEpochMs)

    suspend fun clearReminderSent(id: String) = dao.clearReminderSent(id)

    suspend fun replaceAll(items: List<WarrantyItem>) {
        database.withTransaction {
            dao.clear()
            dao.insertAll(items)
        }
    }
}
