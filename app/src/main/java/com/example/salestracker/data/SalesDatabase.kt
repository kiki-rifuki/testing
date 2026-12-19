package com.example.salestracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Sale::class], version = 1, exportSchema = false)
abstract class SalesDatabase : RoomDatabase() {
    abstract fun saleDao(): SaleDao

    companion object {
        @Volatile private var INSTANCE: SalesDatabase? = null

        fun getDatabase(context: Context): SalesDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SalesDatabase::class.java,
                    "salestracker.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}