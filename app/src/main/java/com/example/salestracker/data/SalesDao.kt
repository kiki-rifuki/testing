package com.example.salestracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SalesDao {
    @Query("SELECT * FROM sales WHERE date BETWEEN :from AND :to ORDER BY date DESC, id DESC")
    fun salesInRange(from: String, to: String): Flow<List<Sale>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM sales WHERE date BETWEEN :from AND :to")
    fun totalInRange(from: String, to: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM sales")
    fun grandTotal(): Flow<Long>

    @Query("SELECT * FROM sales")
    suspend fun allSalesNow(): List<Sale>

    @Query("SELECT orderId FROM sales WHERE orderId IS NOT NULL")
    suspend fun existingOrderIds(): List<String>

    @Insert
    suspend fun insertSale(sale: Sale): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(sales: List<Sale>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreSale(sale: Sale): Long

    @Update
    suspend fun updateSale(sale: Sale)

    @Delete
    suspend fun deleteSale(sale: Sale)

    @Query("DELETE FROM sales")
    suspend fun clearSales()

    @Query("SELECT * FROM saved_names ORDER BY useCount DESC, lastUsedAt DESC")
    fun savedNames(): Flow<List<SavedName>>

    @Query("SELECT * FROM saved_names ORDER BY useCount DESC, lastUsedAt DESC")
    suspend fun savedNamesNow(): List<SavedName>

    @Query("SELECT * FROM saved_names WHERE name = :name LIMIT 1")
    suspend fun findSavedName(name: String): SavedName?

    @Insert
    suspend fun insertSavedName(name: SavedName): Long

    @Update
    suspend fun updateSavedName(name: SavedName)

    @Delete
    suspend fun deleteSavedName(name: SavedName)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedNames(names: List<SavedName>)

    @Query("DELETE FROM saved_names")
    suspend fun clearSavedNames()
}
