package com.example.salestracker.util

import com.example.salestracker.data.SavedName
import java.util.Locale

fun duplicateNameGroups(names: List<SavedName>): List<List<SavedName>> =
    names.groupBy { it.name.trim().lowercase(Locale.ROOT) }
        .values
        .filter { it.size > 1 }
