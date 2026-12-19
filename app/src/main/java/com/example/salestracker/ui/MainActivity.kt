package com.example.salestracker.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.icons.Icons
import androidx.compose.material3.icons.filled.Add
import androidx.compose.material3.icons.filled.FileDownload
import androidx.compose.material3.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private val viewModel: SalesViewModel by viewModels(
        factoryProducer = { SalesViewModelFactory(this) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                SalesScreen(viewModel = viewModel)
            }
        }
    }
}

class SalesViewModelFactory(private val context: Context) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        val repository = SaleRepositoryProvider().getRepository(context)
        return SalesViewModel(repository) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(viewModel: SalesViewModel) {
    var showAddSaleDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var newItemName by remember { mutableStateOf("") }
    var newQuantity by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }

    val filteredSales by viewModel.filteredSales.collectAsStateWithLifecycle()
    val filteredTotal by viewModel.filteredTotal.collectAsStateWithLifecycle()
    val grandTotal by viewModel.grandTotal.collectAsStateWithLifecycle()
    val exportStatus by viewModel.exportStatus.collectAsStateWithLifecycle()
    val resetStatus by viewModel.resetStatus.collectAsStateWithLifecycle()
    val showDatePicker by viewModel.showDatePicker.collectAsStateWithLifecycle()
    val fromDate by viewModel.fromDate.collectAsStateWithLifecycle()
    val toDate by viewModel.toDate.collectAsStateWithLifecycle()

    // Handle export status
    androidx.compose.runtime.LaunchedEffect(exportStatus) {
        when (exportStatus) {
            is SalesViewModel.ExportStatus.Success -> {
                snackbarHostState.showSnackbar(
                    message = "Exported successfully",
                    actionLabel = "Open",
                    duration = androidx.compose.material3.SnackbarDuration.Long
                ) {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(exportStatus.uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    (androidx.compose.ui.platform.LocalContext.current as ComponentActivity).startActivity(intent)
                }
                viewModel._exportStatus.value = SalesViewModel.ExportStatus.Idle
            }
            is SalesViewModel.ExportStatus.Error -> {
                snackbarHostState.showSnackbar(message = exportStatus.message)
                viewModel._exportStatus.value = SalesViewModel.ExportStatus.Idle
            }
            else -> {}
        }
    }

    // Handle reset status
    androidx.compose.runtime.LaunchedEffect(resetStatus) {
        when (resetStatus) {
            is SalesViewModel.ResetStatus.Success -> {
                snackbarHostState.showSnackbar(
                    message = "Reset complete. Data saved as XLSX.",
                    actionLabel = "Open",
                    duration = androidx.compose.material3.SnackbarDuration.Long
                ) {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(resetStatus.uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    (androidx.compose.ui.platform.LocalContext.current as ComponentActivity).startActivity(intent)
                }
                viewModel._resetStatus.value = SalesViewModel.ResetStatus.Idle
                showResetDialog = false
            }
            is SalesViewModel.ResetStatus.Error -> {
                snackbarHostState.showSnackbar(message = resetStatus.message)
                viewModel._resetStatus.value = SalesViewModel.ResetStatus.Idle
            }
            else -> {}
        }
    }

    // Date picker dialog
    showDatePicker?.let { pickerType ->
        val currentDate = if (pickerType == SalesViewModel.DatePickerType.From) fromDate else toDate
        val (year, month, day) = currentDate.split("-").map { it.toInt() }
        DatePickerDialog(
            onDateSet = { _, y, m, d ->
                val selected = String.format("%04d-%02d-%02d", y, m + 1, d)
                if (pickerType == SalesViewModel.DatePickerType.From) viewModel.setFromDate(selected)
                else viewModel.setToDate(selected)
            },
            year = year,
            month = month - 1,
            dayOfMonth = day
        ).show()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSaleDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Sale") }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            // Date range selector
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(text = stringResource(R.string.from_date), fontWeight = FontWeight.Medium)
                        Text(
                            text = fromDate,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp)
                                .clickable { viewModel.showFromDatePicker() }
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(12.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(text = stringResource(R.string.to_date), fontWeight = FontWeight.Medium)
                        Text(
                            text = toDate,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp)
                                .clickable { viewModel.showToDatePicker() }
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(12.dp)
                        )
                    }
                }
            }

            // Total for date range
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.total_obtained)}: ",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = String.format("%.2f", filteredTotal),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Sales list
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                if (filteredSales.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_sales),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 16.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.padding(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSales) { sale ->
                            SaleItemRow(sale = sale)
                        }
                    }
                }
            }

            // Grand total
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Grand Total: ",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = String.format("%.2f", grandTotal),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { viewModel.exportSales(androidx.compose.ui.platform.LocalContext.current) },
                    modifier = Modifier.weight(1f),
                    enabled = exportStatus is! SalesViewModel.ExportStatus.Loading
                ) {
                    if (exportStatus is SalesViewModel.ExportStatus.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.export))
                    }
                }
                Button(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    enabled = resetStatus is! SalesViewModel.ResetStatus.Loading
                ) {
                    if (resetStatus is SalesViewModel.ResetStatus.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.finish_reset))
                    }
                }
            }
        }
    }

    // Add Sale Dialog
    if (showAddSaleDialog) {
        AddSaleDialog(
            onDismiss = { showAddSaleDialog = false },
            onConfirm = {
                viewModel.addSale(newItemName, newQuantity.toIntOrNull() ?: 0, newPrice.toDoubleOrNull() ?: 0.0)
                newItemName = ""
                newQuantity = ""
                newPrice = ""
                showAddSaleDialog = false
            },
            itemName = newItemName,
            onItemNameChange = { newItemName = it },
            quantity = newQuantity,
            onQuantityChange = { newQuantity = it },
            price = newPrice,
            onPriceChange = { newPrice = it }
        )
    }

    // Reset Confirmation Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.finish_reset)) },
            text = { Text(stringResource(R.string.reset_confirmation)) },
            confirmButton = {
                TextButton(onClick = { viewModel.finishReset(androidx.compose.ui.platform.LocalContext.current) }) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun SaleItemRow(sale: com.example.salestracker.data.Sale) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = sale.itemName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Qty: ${sale.quantity} × ${String.format("%.2f", sale.price)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = sale.date,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = String.format("%.2f", sale.total),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun AddSaleDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    itemName: String,
    onItemNameChange: (String) -> Unit,
    quantity: String,
    onQuantityChange: (String) -> Unit,
    price: String,
    onPriceChange: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Sale") },
        text = {
            Column(modifier = Modifier.padding(16.dp).width(300.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = itemName,
                    onValueChange = onItemNameChange,
                    label = { Text("Item Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.OutlinedTextField(
                        value = quantity,
                        onValueChange = onQuantityChange,
                        label = { Text("Quantity") },
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        singleLine = true,
                        keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = price,
                        onValueChange = onPriceChange,
                        label = { Text("Price") },
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        singleLine = true,
                        keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}