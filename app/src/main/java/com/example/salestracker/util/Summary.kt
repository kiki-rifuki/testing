package com.example.salestracker.util

import com.example.salestracker.data.Sale

data class DayTotal(val date: String, val total: Long)

data class ItemTotal(val name: String, val quantity: Int, val revenue: Long)

data class SalesSummary(
    val days: List<DayTotal>,
    val topByQuantity: List<ItemTotal>,
    val topByRevenue: List<ItemTotal>
)

fun summarize(sales: List<Sale>, topCount: Int = 5): SalesSummary {
    val days = sales
        .groupBy { it.date }
        .map { (date, list) -> DayTotal(date, list.sumOf { it.amount }) }
        .sortedByDescending { it.date }

    val items = sales
        .groupBy { it.itemName }
        .map { (name, list) -> ItemTotal(name, list.sumOf { it.quantity }, list.sumOf { it.amount }) }

    return SalesSummary(
        days = days,
        topByQuantity = items.sortedWith(compareByDescending<ItemTotal> { it.quantity }.thenByDescending { it.revenue }).take(topCount),
        topByRevenue = items.sortedWith(compareByDescending<ItemTotal> { it.revenue }.thenByDescending { it.quantity }).take(topCount)
    )
}
