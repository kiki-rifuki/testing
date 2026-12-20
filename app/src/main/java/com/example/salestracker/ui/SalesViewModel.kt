package com.example.salestracker.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salestracker.data.Sale
import com.example.salestracker.data.SaleRepository
import com.example.salestracker.util.ExcelExporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(private val repository: SaleRepository, private val context: Context) : ViewModel() {

    private val prefs = context.getSharedPreferences("salestracker_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        SalesUiState(
            fromDate = prefs.getString("from_date", null)
                ?: LocalDate.now().minusMonths(1).format(DateTimeFormatter.ISO_DATE),
            toDate = prefs.getString("to_date", null)
                ?: LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        )
    )
    val uiState = _uiState.asStateFlow()

    private val dateRange = combine(
        _uiState.map { it.fromDate },
        _uiState.map { it.toDate }
    ) { from, to -> from to to }

    val filteredSales = dateRange
        .flatMapLatest { (from, to) -> repository.getSalesByDateRange(from, to) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredTotal = dateRange
        .flatMapLatest { (from, to) -> repository.getTotalByDateRange(from, to) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

    val allSales = repository.allSales
    val grandTotal = repository.grandTotal

    private fun updateState(transform: (SalesUiState) -> SalesUiState) {
        _uiState.value = transform(_uiState.value)
    }

    fun setFromDate(date: String) {
        updateState { it.copy(fromDate = date) }
        prefs.edit().putString("from_date", date).apply()
    }

    fun setToDate(date: String) {
        updateState { it.copy(toDate = date) }
        prefs.edit().putString("to_date", date).apply()
    }

    fun addSale(itemName: String, quantity: Int, price: Double) {
        val sale = Sale(
            itemName = itemName,
            quantity = quantity,
            price = price,
            date = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        )
        viewModelScope.launch {
            try {
                repository.insert(sale)
            } catch (e: Throwable) {
                // Insert failure surfaces as a silent no-op
            }
        }
    }

    fun exportSales() {
        updateState { it.copy(exportStatus = ExportStatus.Loading) }
        viewModelScope.launch {
            try {
                val sales = repository.getSalesByDateRange(_uiState.value.fromDate, _uiState.value.toDate).first()
                val total = repository.getTotalByDateRange(_uiState.value.fromDate, _uiState.value.toDate).first()
                val uri = ExcelExporter.exportSales(context, sales, _uiState.value.fromDate, _uiState.value.toDate, total)
                updateState {
                    it.copy(exportStatus = if (uri != null) ExportStatus.Success(uri) else ExportStatus.Error("Failed to export"))
                }
            } catch (e: Throwable) {
                updateState {
                    it.copy(exportStatus = ExportStatus.Error("Export failed: ${e.message}"))
                }
            }
        }
    }

    fun finishReset() {
        updateState { it.copy(resetStatus = ResetStatus.Loading) }
        viewModelScope.launch {
            try {
                val sales = repository.allSales.first()
                val total = repository.grandTotal.first()
                val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                val uri = ExcelExporter.exportSales(context, sales, today, today, total)
                if (uri != null) {
                    repository.deleteAll()
                    updateState { it.copy(resetStatus = ResetStatus.Success(uri)) }
                } else {
                    updateState { it.copy(resetStatus = ResetStatus.Error("Failed to save before reset")) }
                }
            } catch (e: Throwable) {
                updateState {
                    it.copy(resetStatus = ResetStatus.Error("Export failed: ${e.message}"))
                }
            }
        }
    }

    fun deleteSale(id: Long) {
        viewModelScope.launch {
            try {
                repository.deleteById(id)
            } catch (e: Throwable) {
                // Delete failure surfaces as a silent no-op
            }
        }
    }

    fun clearExportStatus() = updateState { it.copy(exportStatus = ExportStatus.Idle) }

    fun clearResetStatus() = updateState { it.copy(resetStatus = ResetStatus.Idle) }

    sealed interface ExportStatus {
        data class Success(val uri: android.net.Uri) : ExportStatus
        data class Error(val message: String) : ExportStatus
        object Loading : ExportStatus
        object Idle : ExportStatus
    }

    sealed interface ResetStatus {
        data class Success(val uri: android.net.Uri) : ResetStatus
        data class Error(val message: String) : ResetStatus
        object Loading : ResetStatus
        object Idle : ResetStatus
    }

    data class SalesUiState(
        val fromDate: String = "",
        val toDate: String = "",
        val exportStatus: ExportStatus = ExportStatus.Idle,
        val resetStatus: ResetStatus = ResetStatus.Idle
    )
}
