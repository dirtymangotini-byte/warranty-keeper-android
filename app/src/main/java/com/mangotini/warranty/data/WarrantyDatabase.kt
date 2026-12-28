package com.mangotini.warranty.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [WarrantyItem::class], version = 1, exportSchema = false)
abstract class WarrantyDatabase : RoomDatabase() {
    abstract fun warrantyDao(): WarrantyDao

    companion object {
        @Volatile
        private var instance: WarrantyDatabase? = null

        fun getInstance(context: Context): WarrantyDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WarrantyDatabase::class.java,
                    "warranty-keeper.db"
                ).build().also { instance = it }
            }
    }
}
