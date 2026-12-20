package com.example.salestracker.ui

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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(private val repository: SaleRepository) : ViewModel() {

    private val _fromDate = MutableStateFlow(LocalDate.now().minusMonths(1).format(DateTimeFormatter.ISO_DATE))
    private val _toDate = MutableStateFlow(LocalDate.now().format(DateTimeFormatter.ISO_DATE))
    private val _exportStatus = MutableStateFlow<ExportStatus>(ExportStatus.Idle)
    private val _resetStatus = MutableStateFlow<ResetStatus>(ResetStatus.Idle)
    private val _showDatePicker = MutableStateFlow<DatePickerType?>(null)

    val fromDate = _fromDate.asStateFlow()
    val toDate = _toDate.asStateFlow()
    val exportStatus = _exportStatus.asStateFlow()
    val resetStatus = _resetStatus.asStateFlow()
    val showDatePicker = _showDatePicker.asStateFlow()

    private val dateRange = combine(_fromDate, _toDate) { from, to -> from to to }

    val filteredSales = dateRange
        .flatMapLatest { (from, to) -> repository.getSalesByDateRange(from, to) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredTotal = dateRange
        .flatMapLatest { (from, to) -> repository.getTotalByDateRange(from, to) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

    val allSales = repository.allSales
    val grandTotal = repository.grandTotal

    fun setFromDate(date: String) {
        _fromDate.value = date
        _showDatePicker.value = null
    }

    fun setToDate(date: String) {
        _toDate.value = date
        _showDatePicker.value = null
    }

    fun showFromDatePicker() { _showDatePicker.value = DatePickerType.From }
    fun showToDatePicker() { _showDatePicker.value = DatePickerType.To }
    fun dismissDatePicker() { _showDatePicker.value = null }

    fun clearExportStatus() { _exportStatus.value = ExportStatus.Idle }
    fun clearResetStatus() { _resetStatus.value = ResetStatus.Idle }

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
                // Insert failure surfaces as a silent no-op; no UI status to report here,
                // so the sale is simply not saved. Callers can check allSales if needed.
            }
        }
    }

    fun exportSales(context: android.content.Context) {
        _exportStatus.value = ExportStatus.Loading
        viewModelScope.launch {
            try {
                val sales = repository.getSalesByDateRange(_fromDate.value, _toDate.value).first()
                val total = repository.getTotalByDateRange(_fromDate.value, _toDate.value).first()
                val uri = ExcelExporter.exportSales(context, sales, _fromDate.value, _toDate.value, total)
                _exportStatus.value = if (uri != null) ExportStatus.Success(uri) else ExportStatus.Error("Failed to export")
            } catch (e: Throwable) {
                val stack = e.stackTrace.joinToString("\n") { it.toString() }
                _exportStatus.value = ExportStatus.Error("Export failed: ${e.message}\n$stack")
            }
        }
    }

    fun finishReset(context: android.content.Context) {
        _resetStatus.value = ResetStatus.Loading
        viewModelScope.launch {
            try {
                val sales = repository.allSales.first()
                val total = repository.grandTotal.first()
                val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                val uri = ExcelExporter.exportSales(context, sales, today, today, total)
                if (uri != null) {
                    repository.deleteAll()
                    _resetStatus.value = ResetStatus.Success(uri)
                } else {
                    _resetStatus.value = ResetStatus.Error("Failed to save before reset")
                }
            } catch (e: Throwable) {
                val stack = e.stackTrace.joinToString("\n") { it.toString() }
                _resetStatus.value = ResetStatus.Error("Export failed: ${e.message}\n$stack")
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

    enum class DatePickerType { From, To }
}