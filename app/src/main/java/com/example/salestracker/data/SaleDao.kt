package com.example.salestracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(sale: Sale): Long

    @Query("SELECT * FROM sales ORDER BY date DESC, id DESC")
    fun getAllSales(): Flow<List<Sale>>

    @Query("SELECT * FROM sales WHERE date BETWEEN :fromDate AND :toDate ORDER BY date DESC, id DESC")
    fun getSalesByDateRange(fromDate: String, toDate: String): Flow<List<Sale>>

    @Query("DELETE FROM sales WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sales")
    suspend fun deleteAll()

    @Query("SELECT SUM(price) FROM sales WHERE date BETWEEN :fromDate AND :toDate")
    fun getTotalByDateRange(fromDate: String, toDate: String): Flow<Double?>

    @Query("SELECT SUM(price) FROM sales")
    fun getGrandTotal(): Flow<Double?>
}