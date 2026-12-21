package com.example.salestracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val itemName: String,
    val quantity: Int,
    val amount: Long,
    val note: String = "",
    val source: String = "manual",
    val orderId: String? = null
)
