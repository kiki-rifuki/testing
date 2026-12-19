package com.example.salestracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salestracker.data.Sale
import com.example.salestracker.data.SaleRepository
import com.example.salestracker.util.ExcelExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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

    val filteredSales = combine(
        repository.getSalesByDateRange(_fromDate.value, _toDate.value),
        _fromDate,
        _toDate
    ) { sales, _, _ -> sales }.asStateFlow()

    val filteredTotal = combine(
        repository.getTotalByDateRange(_fromDate.value, _toDate.value),
        _fromDate,
        _toDate
    ) { total, _, _ -> total }.asStateFlow()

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

    fun showFromDatePicker() = _showDatePicker.value = DatePickerType.From
    fun showToDatePicker() = _showDatePicker.value = DatePickerType.To
    fun dismissDatePicker() = _showDatePicker.value = null

    fun addSale(itemName: String, quantity: Int, price: Double) {
        val sale = Sale(
            itemName = itemName,
            quantity = quantity,
            price = price,
            date = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        )
        viewModelScope.launch {
            repository.insert(sale)
        }
    }

    fun exportSales(context: android.content.Context) {
        _exportStatus.value = ExportStatus.Loading
        viewModelScope.launch {
            val sales = repository.getSalesByDateRange(_fromDate.value, _toDate.value).first()
            val total = repository.getTotalByDateRange(_fromDate.value, _toDate.value).first()
            val uri = ExcelExporter.exportSales(context, sales, _fromDate.value, _toDate.value, total)
            _exportStatus.value = if (uri != null) ExportStatus.Success(uri) else ExportStatus.Error("Failed to export")
        }
    }

    fun finishReset(context: android.content.Context) {
        _resetStatus.value = ResetStatus.Loading
        viewModelScope.launch {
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
        object Loading : ExportStatus
        object Idle : ExportStatus
    }

    enum class DatePickerType { From, To }
}