package com.example.salestracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Sale::class, SavedName::class], version = 2, exportSchema = false)
abstract class SalesDatabase : RoomDatabase() {
    abstract fun dao(): SalesDao

    companion object {
        @Volatile
        private var instance: SalesDatabase? = null

        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sales_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `itemName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `note` TEXT NOT NULL, `source` TEXT NOT NULL, `orderId` TEXT)"
                )
                db.execSQL(
                    "INSERT INTO `sales_new` (`id`, `date`, `itemName`, `quantity`, `amount`, `note`, `source`, `orderId`) SELECT `id`, `date`, `itemName`, `quantity`, `total`, `note`, `source`, `orderId` FROM `sales`"
                )
                db.execSQL("DROP TABLE `sales`")
                db.execSQL("ALTER TABLE `sales_new` RENAME TO `sales`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_names_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `lastUsedAmount` INTEGER, `useCount` INTEGER NOT NULL, `lastUsedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO `saved_names_new` (`id`, `name`, `lastUsedAmount`, `useCount`, `lastUsedAt`) SELECT `id`, `name`, `lastUsedPrice`, `useCount`, `lastUsedAt` FROM `saved_names`"
                )
                db.execSQL("DROP TABLE `saved_names`")
                db.execSQL("ALTER TABLE `saved_names_new` RENAME TO `saved_names`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_names_name` ON `saved_names` (`name`)")
            }
        }

        fun get(context: Context): SalesDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SalesDatabase::class.java,
                    "sales.db"
                ).addMigrations(migration1To2).build().also { instance = it }
            }
    }
}
