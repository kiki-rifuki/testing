package com.example.salestracker.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.salestracker.R
import com.example.salestracker.data.Sale
import com.example.salestracker.data.SavedName
import com.example.salestracker.data.SalesDatabase
import com.example.salestracker.util.Backup
import com.example.salestracker.util.ImportMapping
import com.example.salestracker.util.ImportTable
import com.example.salestracker.util.ParsedSale
import com.example.salestracker.util.XlsxExporter
import com.example.salestracker.util.buildSales
import com.example.salestracker.util.duplicateNameGroups
import com.example.salestracker.util.guessMapping
import com.example.salestracker.util.parseCsv
import com.example.salestracker.util.parseXlsx
import com.example.salestracker.util.withoutExistingOrders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

data class ImportState(
    val fileName: String = "",
    val table: ImportTable? = null,
    val mapping: ImportMapping? = null,
    val busy: Boolean = false
)

data class PendingRestore(val sales: List<Sale>, val names: List<SavedName>)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val database = SalesDatabase.get(application)
    private val dao = database.dao()

    private val _from = MutableStateFlow(LocalDate.now().minusDays(29).toString())
    private val _to = MutableStateFlow(LocalDate.now().toString())
    val from = _from.asStateFlow()
    val to = _to.asStateFlow()

    private val refresh = MutableStateFlow(0)
    private val range = combine(_from, _to, refresh) { f, t, _ -> f to t }

    val sales = range.flatMapLatest { (f, t) -> dao.salesInRange(f, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val filteredTotal = range.flatMapLatest { (f, t) -> dao.totalInRange(f, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val grandTotal = dao.grandTotal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val savedNames = dao.savedNames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    private val _exporting = MutableStateFlow(false)
    val exporting = _exporting.asStateFlow()
    private val _exportUri = MutableStateFlow<Uri?>(null)
    val exportUri = _exportUri.asStateFlow()

    val _importState = MutableStateFlow(ImportState())
    val importState = _importState.asStateFlow()

    private val _restorePending = MutableStateFlow<PendingRestore?>(null)
    val restorePending = _restorePending.asStateFlow()

    fun setFromDate(value: String) {
        if (value > _to.value) _to.value = value
        _from.value = value
    }

    fun setToDate(value: String) {
        if (value < _from.value) _from.value = value
        _to.value = value
    }

    fun setLastDays(days: Long) {
        val today = LocalDate.now()
        _to.value = today.toString()
        _from.value = today.minusDays(days - 1).toString()
    }

    fun setThisMonth() {
        val today = LocalDate.now()
        _to.value = today.toString()
        _from.value = today.withDayOfMonth(1).toString()
    }

    fun reload() {
        refresh.value++
    }

    fun clearMessage() {
        _message.value = null
    }

    fun saveSale(existing: Sale?, date: String, itemName: String, quantity: Int, amount: Long, note: String) {
        val cleanName = itemName.trim()
        if (cleanName.isEmpty() || quantity <= 0 || amount <= 0) return
        viewModelScope.launch(Dispatchers.IO) {
            database.withTransaction {
                if (existing == null) {
                    dao.insertSale(
                        Sale(
                            date = date,
                            itemName = cleanName,
                            quantity = quantity,
                            amount = amount,
                            note = note.trim(),
                            source = "manual"
                        )
                    )
                } else {
                    dao.updateSale(
                        existing.copy(
                            date = date,
                            itemName = cleanName,
                            quantity = quantity,
                            amount = amount,
                            note = note.trim()
                        )
                    )
                }
                recordName(cleanName, amount)
            }
        }
    }

    private suspend fun recordName(name: String, amount: Long) {
        val now = System.currentTimeMillis()
        val existing = dao.findSavedName(name)
        if (existing == null) {
            dao.insertSavedName(SavedName(name = name, lastUsedAmount = amount, useCount = 1, lastUsedAt = now))
        } else {
            dao.updateSavedName(existing.copy(lastUsedAmount = amount, useCount = existing.useCount + 1, lastUsedAt = now))
        }
    }

    fun deleteSale(sale: Sale) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteSale(sale) }
    }

    fun restoreSale(sale: Sale) {
        viewModelScope.launch(Dispatchers.IO) { dao.restoreSale(sale) }
    }

    fun exportSales() {
        if (_exporting.value) return
        _exporting.value = true
        viewModelScope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    val f = _from.value
                    val t = _to.value
                    val list = dao.salesInRange(f, t).first()
                    if (list.isEmpty()) return@withContext null
                    XlsxExporter.export(getApplication(), list, f, t, list.sumOf { it.amount })
                }
                if (uri == null) {
                    say(R.string.no_sales_in_range)
                } else {
                    _exportUri.value = uri
                }
            } catch (e: Exception) {
                Log.e("AppViewModel", "Export failed", e)
                say(R.string.export_failed)
            } finally {
                _exporting.value = false
            }
        }
    }

    fun clearExportUri() {
        _exportUri.value = null
    }

    fun renameSavedName(id: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) {
            say(R.string.name_blank)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val all = dao.savedNamesNow()
            val target = all.find { it.id == id } ?: return@launch
            if (all.any { it.id != id && it.name.equals(clean, ignoreCase = true) }) {
                say(R.string.name_exists)
                return@launch
            }
            dao.updateSavedName(target.copy(name = clean))
        }
    }

    fun deleteSavedName(name: SavedName) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteSavedName(name) }
    }

    fun mergeDuplicates() {
        viewModelScope.launch(Dispatchers.IO) {
            val merged = database.withTransaction {
                val groups = duplicateNameGroups(dao.savedNamesNow())
                var count = 0
                groups.forEach { group ->
                    val keep = group.maxWith(compareBy<SavedName> { it.useCount }.thenBy { it.lastUsedAt })
                    val totalUses = group.sumOf { it.useCount }
                    val lastUsed = group.maxOf { it.lastUsedAt }
                    dao.updateSavedName(keep.copy(useCount = totalUses, lastUsedAt = lastUsed))
                    group.filter { it.id != keep.id }.forEach { dao.deleteSavedName(it) }
                    count += group.size - 1
                }
                count
            }
            if (merged == 0) say(R.string.no_duplicates) else say(R.string.duplicates_merged, merged)
        }
    }

    fun loadImportFile(uri: Uri, fileName: String, mimeType: String?) {
        _importState.value = ImportState(fileName = fileName, busy = true)
        viewModelScope.launch {
            try {
                val table = withContext(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    val stream = app.contentResolver.openInputStream(uri) ?: error("stream")
                    stream.use { input ->
                        val isXlsx = fileName.lowercase(Locale.ROOT).endsWith(".xlsx") ||
                            mimeType.orEmpty().contains("spreadsheet")
                        if (isXlsx) {
                            parseXlsx(input)
                        } else {
                            parseCsv(input.readBytes().toString(Charsets.UTF_8))
                        }
                    }
                }
                if (table.headers.isEmpty()) {
                    _importState.value = ImportState()
                    say(R.string.import_parse_failed)
                } else {
                    _importState.value = ImportState(fileName, table, guessMapping(table.headers))
                }
            } catch (_: Throwable) {
                _importState.value = ImportState()
                say(R.string.import_parse_failed)
            }
        }
    }

    fun updateImportMapping(mapping: ImportMapping) {
        _importState.value = _importState.value.copy(mapping = mapping)
    }

    fun commitImport() {
        val state = _importState.value
        val table = state.table ?: return
        val mapping = state.mapping ?: return
        if (state.busy) return
        _importState.value = state.copy(busy = true)
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val (parsed, invalid) = buildSales(table, mapping)
                    val existing = dao.existingOrderIds().toSet()
                    val fresh = withoutExistingOrders(parsed, existing)
                    val skipped = invalid + (parsed.size - fresh.size)
                    database.withTransaction {
                        dao.insertSales(
                            fresh.map {
                                Sale(
                                    date = it.date,
                                    itemName = it.itemName,
                                    quantity = it.quantity,
                                    amount = it.amount,
                                    note = it.note,
                                    source = "imported",
                                    orderId = it.orderId
                                )
                            }
                        )
                        fresh.groupBy { it.itemName }.forEach { (name, rows) ->
                            val last = rows.maxBy { it.date }
                            recordName(name, last.amount)
                        }
                    }
                    fresh.size to skipped
                }
                _importState.value = ImportState()
                if (result.first == 0) say(R.string.import_empty) else say(R.string.import_complete, result.first, result.second)
            } catch (_: Throwable) {
                _importState.value = state.copy(busy = false)
                say(R.string.import_parse_failed)
            }
        }
    }

    fun backup(uri: Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val text = Backup.encode(dao.allSalesNow(), dao.savedNamesNow())
                    val app = getApplication<Application>()
                    app.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                        ?: error("stream")
                }
                say(R.string.backup_success)
            } catch (_: Throwable) {
                say(R.string.backup_failed)
            }
        }
    }

    fun stageRestore(uri: Uri) {
        viewModelScope.launch {
            try {
                val decoded = withContext(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("stream")
                    Backup.decode(text)
                }
                _restorePending.value = PendingRestore(decoded.first, decoded.second)
            } catch (_: Throwable) {
                say(R.string.restore_failed)
            }
        }
    }

    fun cancelRestore() {
        _restorePending.value = null
    }

    fun confirmRestore() {
        val pending = _restorePending.value ?: return
        _restorePending.value = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    database.withTransaction {
                        dao.clearSales()
                        dao.clearSavedNames()
                        dao.insertSales(pending.sales)
                        dao.insertSavedNames(pending.names)
                    }
                }
                say(R.string.restore_success, pending.sales.size)
            } catch (_: Throwable) {
                say(R.string.restore_failed)
            }
        }
    }

    private fun say(resId: Int, vararg args: Any) {
        _message.value = getApplication<Application>().getString(resId, *args)
    }
}
