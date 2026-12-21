package com.example.salestracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Sale::class, SavedName::class], version = 1, exportSchema = false)
abstract class SalesDatabase : RoomDatabase() {
    abstract fun dao(): SalesDao

    companion object {
        @Volatile
        private var instance: SalesDatabase? = null

        fun get(context: Context): SalesDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SalesDatabase::class.java,
                    "sales.db"
                ).build().also { instance = it }
            }
    }
}
