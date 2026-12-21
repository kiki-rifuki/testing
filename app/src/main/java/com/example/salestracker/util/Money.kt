package com.example.salestracker.util

import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

private val rupiahLocale = Locale("id", "ID")
private val numberFormatter: NumberFormat = NumberFormat.getIntegerInstance(rupiahLocale)

const val MAX_AMOUNT_DIGITS = 15

fun formatMoney(value: Long): String = "Rp " + numberFormatter.format(value)

fun formatAmount(value: Long): String = numberFormatter.format(value)

fun parseMoney(raw: String): Long? {
    val cleaned = raw.trim().replace("Rp", "", ignoreCase = true).replace(" ", "")
    if (cleaned.isEmpty()) return null
    val normalized = when {
        cleaned.matches(Regex("-?\\d{1,3}(\\.\\d{3})+")) -> cleaned.replace(".", "")
        cleaned.matches(Regex("-?\\d{1,3}(,\\d{3})+")) -> cleaned.replace(",", "")
        cleaned.contains(',') && cleaned.contains('.') ->
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned.replace(".", "").replace(',', '.')
            } else {
                cleaned.replace(",", "")
            }
        cleaned.contains(',') -> cleaned.replace(',', '.')
        else -> cleaned
    }
    return normalized.toBigDecimalOrNull()?.setScale(0, RoundingMode.HALF_UP)?.toLong()
}

fun parseQuantity(raw: String): Int? {
    val value = raw.trim().toDoubleOrNull() ?: return null
    if (value <= 0 || value != Math.floor(value)) return null
    return value.toInt()
}
