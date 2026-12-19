package com.example.salestracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemName: String,
    val quantity: Int,
    val price: Double,
    val date: String, // Stored as ISO string: yyyy-MM-dd
) {
    val total: Double
        get() = quantity * price
}