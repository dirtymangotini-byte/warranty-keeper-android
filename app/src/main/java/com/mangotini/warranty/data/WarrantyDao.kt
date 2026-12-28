package com.mangotini.warranty.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WarrantyDao {
    @Query("SELECT * FROM items ORDER BY warrantyEndEpochDay ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<WarrantyItem>>

    @Query("SELECT * FROM items WHERE id = :id")
    fun observeById(id: String): Flow<WarrantyItem?>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun getById(id: String): WarrantyItem?

    @Query("SELECT * FROM items")
    suspend fun getAll(): List<WarrantyItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WarrantyItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WarrantyItem>)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM items")
    suspend fun clear()

    @Query("UPDATE items SET reminderSentAtEpochMillis = :sentAt WHERE id = :id AND reminderSentAtEpochMillis IS NULL")
    suspend fun markReminderSent(id: String, sentAt: Long): Int

    @Query("UPDATE items SET reminderSentAtEpochMillis = NULL WHERE id = :id")
    suspend fun clearReminderSent(id: String)
}
