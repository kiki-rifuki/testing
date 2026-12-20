package com.example.salestracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salestracker.data.Sale
import com.example.salestracker.data.SaleRepository
import com.example.salestracker.util.ExcelExporter
import android.content.Context
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(private val repository: SaleRepository, private val context: Context) {

    private val _uiState = MutableStateFlow(SalesUiState())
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

    fun setFromDate(date: String) {
        _uiState.update { it.copy(fromDate = date) }
    }

    fun setToDate(date: String) {
        _uiState.update { it.copy(toDate = date) }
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
                _uiState.update { it.copy(recentItems = (it.recentItems + itemName).distinct().takeLast(10)) }
            } catch (e: Throwable) {
                // Insert failure surfaces as a silent no-op
            }
        }
    }

    fun exportSales() {
        _uiState.update { it.copy(exportStatus = ExportStatus.Loading) }
        viewModelScope.launch {
            try {
                val sales = repository.getSalesByDateRange(_uiState.value.fromDate, _uiState.value.toDate).first()
                val total = repository.getTotalByDateRange(_uiState.value.fromDate, _uiState.value.toDate).first()
                val uri = ExcelExporter.exportSales(context, sales, _uiState.value.fromDate, _uiState.value.toDate, total)
                _uiState.update {
                    it.copy(exportStatus = if (uri != null) ExportStatus.Success(uri) else ExportStatus.Error("Failed to export"))
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(exportStatus = ExportStatus.Error("Export failed: ${e.message}"))
                }
            }
        }
    }

    fun finishReset() {
        _uiState.update { it.copy(resetStatus = ResetStatus.Loading) }
        viewModelScope.launch {
            try {
                val sales = repository.allSales.first()
                val total = repository.grandTotal.first()
                val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                val uri = ExcelExporter.exportSales(context, sales, today, today, total)
                if (uri != null) {
                    repository.deleteAll()
                    _uiState.update { it.copy(resetStatus = ResetStatus.Success(uri)) }
                } else {
                    _uiState.update { it.copy(resetStatus = ResetStatus.Error("Failed to save before reset")) }
                }
            } catch (e: Throwable) {
                _uiState.update {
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
        val fromDate: String = LocalDate.now().minusMonths(1).format(DateTimeFormatter.ISO_DATE),
        val toDate: String = LocalDate.now().format(DateTimeFormatter.ISO_DATE),
        val exportStatus: ExportStatus = ExportStatus.Idle,
        val resetStatus: ResetStatus = ResetStatus.Idle,
        val recentItems: List<String> = emptyList()
    )
}
