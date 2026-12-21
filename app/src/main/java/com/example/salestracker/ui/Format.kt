package com.example.salestracker.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateLocale = Locale("id", "ID")

fun formatDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy", dateLocale)) }
        .getOrDefault(iso)

fun formatDateShort(iso: String): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yy", dateLocale)) }
        .getOrDefault(iso)
