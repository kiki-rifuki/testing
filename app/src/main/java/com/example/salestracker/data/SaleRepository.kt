package com.example.salestracker.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SaleRepository(private val dao: SaleDao) {
    val allSales: Flow<List<Sale>> = dao.getAllSales()

    suspend fun insert(sale: Sale) = dao.insert(sale)

    fun getSalesByDateRange(fromDate: String, toDate: String): Flow<List<Sale>> =
        dao.getSalesByDateRange(fromDate, toDate)

    fun getTotalByDateRange(fromDate: String, toDate: String): Flow<Double> =
        dao.getTotalByDateRange(fromDate, toDate).map { it ?: 0.0 }

    val grandTotal: Flow<Double> = dao.getGrandTotal().map { it ?: 0.0 }

    suspend fun deleteAll() = dao.deleteAll()

    suspend fun deleteById(id: Long) = dao.deleteById(id)
}

class SaleRepositoryProvider {
    @Volatile private var INSTANCE: SaleRepository? = null

    fun getRepository(context: Context): SaleRepository {
        return INSTANCE ?: synchronized(this) {
            val database = SalesDatabase.getDatabase(context)
            val repository = SaleRepository(database.saleDao())
            INSTANCE = repository
            repository
        }
    }
}