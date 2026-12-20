package com.example.salestracker.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.fastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Fill
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.lazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Chip
import androidx.compose.material3.ChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.salestracker.R
import com.example.salestracker.data.SaleRepositoryProvider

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
        return SalesViewModel(repository, context) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(viewModel: SalesViewModel) {
    val context = LocalContext.current
    val prefs: SharedPreferences = context.getSharedPreferences("salestracker_prefs", Context.MODE_PRIVATE)
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()

    // Load saved date range on first composition
    val savedFromDate by remember { mutableStateOf(prefs.getString("from_date", "") ?: "") }
    val savedToDate by remember { mutableStateOf(prefs.getString("to_date", "") ?: "") }

    LaunchedEffect(savedFromDate, savedToDate) {
        if (savedFromDate.isNotEmpty()) viewModel.setFromDate(savedFromDate)
        if (savedToDate.isNotEmpty()) viewModel.setToDate(savedToDate)
    }

    // Save dates whenever they change
    LaunchedEffect(viewModel.uiState) {
        prefs.edit()
            .putString("from_date", viewModel.uiState.value.fromDate)
            .putString("to_date", viewModel.uiState.value.toDate)
            .apply()
    }

    val uiState by viewModel.uiState.collectAsState()
    val filteredSales by viewModel.filteredSales.collectAsState(initial = emptyList())
    val filteredTotal by viewModel.filteredTotal.collectAsState(initial = 0.0)
    val grandTotal by viewModel.grandTotal.collectAsState(initial = 0.0)

    LaunchedEffect(viewModel.uiState.exportStatus) {
        when (val status = viewModel.uiState.exportStatus) {
            is SalesViewModel.ExportStatus.Success -> {
                val result = snackbarHostState.showSnackbar(
                    message = stringResource(R.string.export_success),
                    actionLabel = stringResource(R.string.open),
                    duration = androidx.compose.material3.SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) openXlsx(context, status.uri)
                viewModel.uiState.value = viewModel.uiState.value.copy(exportStatus = SalesViewModel.ExportStatus.Idle)
            }
            is SalesViewModel.ExportStatus.Error -> {
                snackbarHostState.showSnackbar(message = status.message)
                viewModel.uiState.value = viewModel.uiState.value.copy(exportStatus = SalesViewModel.ExportStatus.Idle)
            }
            else -> {}
        }
    }

    LaunchedEffect(viewModel.uiState.resetStatus) {
        when (val status = viewModel.uiState.resetStatus) {
            is SalesViewModel.ResetStatus.Success -> {
                val result = snackbarHostState.showSnackbar(
                    message = stringResource(R.string.reset_complete),
                    actionLabel = stringResource(R.string.open),
                    duration = androidx.compose.material3.SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) openXlsx(context, status.uri)
                viewModel.uiState.value = viewModel.uiState.value.copy(resetStatus = SalesViewModel.ResetStatus.Idle)
            }
            is SalesViewModel.ResetStatus.Error -> {
                snackbarHostState.showSnackbar(message = status.message)
                viewModel.uiState.value = viewModel.uiState.value.copy(resetStatus = SalesViewModel.ResetStatus.Idle)
            }
            else -> {}
        }
    }

    val recentItems = viewModel.uiState.recentItems
    var showAddSaleSheet by remember { mutableStateOf(false) }
    var newItemName by remember { mutableStateOf("") }
    var newQuantity by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("") }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                colors = TopAppBarDefaults.smallTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                actions = {
                    IconButton(
                        onClick = { viewModel.exportSales() },
                        enabled = viewModel.uiState.exportStatus !is SalesViewModel.ExportStatus.Loading
                    ) {
                        if (viewModel.uiState.exportStatus is SalesViewModel.ExportStatus.Loading) {
                            CircularProgressIndicator(modifier = androidx.compose.foundation.layout.size(20.dp))
                        } else {
                            Icon(Icons.Default.Share, contentDescription = "Export")
                        }
                    }
                    IconButton(
                        onClick = { viewModel.finishReset() },
                        enabled = viewModel.uiState.resetStatus !is SalesViewModel.ResetStatus.Loading,
                        colors = IconButtonDefaults.colors(
                            contentColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        if (viewModel.uiState.resetStatus is SalesViewModel.ResetStatus.Loading) {
                            CircularProgressIndicator(modifier = androidx.compose.foundation.layout.size(20.dp))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Finish / Reset")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = lazyListState.firstVisibleItemIndex <= 1,
                enter = fadeIn(animationSpec = tween(150)),
                exit = fadeOut(animationSpec = tween(150))
            ) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSaleSheet = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Add Sale") },
                    text = { Text(stringResource(R.string.add_sale)) },
                    colors = FloatingActionButtonDefaults.extendedFloatingActionButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .fillMaxSize()
        ) {
            // Date filter group (connected)
            DateFilterGroup(
                fromDate = uiState.fromDate,
                toDate = uiState.toDate,
                onFromDateClick = { viewModel.showFromDatePicker() },
                onToDateClick = { viewModel.showToDatePicker() }
            )

            // Filter chips row
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(text = "7 days", selected = false, onClick = {})
                FilterChip(text = "30 days", selected = false, onClick = {})
                FilterChip(text = "This month", selected = false, onClick = {})
            }

            Spacer(Modifier.height(16.dp))

            // Summary group (connected cards)
            SummaryGroup(
                totalLabel = stringResource(R.string.total_obtained),
                totalAmount = formatRupiah(filteredTotal),
                grandTotalLabel = stringResource(R.string.grand_total),
                grandTotalAmount = formatRupiah(grandTotal)
            )

            Spacer(Modifier.height(16.dp))

            // Sales section title
            Text(
                text = stringResource(R.string.sales_list),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            // Sales list
            if (filteredSales.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 88.dp + innerPadding.bottom),
                    state = lazyListState,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = filteredSales,
                        key = { it.id.toString() }
                    ) { sale ->
                        SaleItemRow(
                            sale = sale,
                            onDelete = { id ->
                                viewModel.deleteSale(id)
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun DateFilterGroup(
    fromDate: String,
    toDate: String,
    onFromDateClick: () -> Unit,
    onToDateClick: () -> Unit
) {
    ConnectedGroup(
        leftCorner = RoundedCornerShape(32.dp),
        rightCorner = RoundedCornerShape(32.dp),
        touchCornerLeft = RoundedCornerShape(8.dp),
        touchCornerRight = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DateField(
                label = stringResource(R.string.from_date),
                value = fromDate,
                onClick = onFromDateClick,
                weight = 1f
            )
            DateField(
                label = stringResource(R.string.to_date),
                value = toDate,
                onClick = onToDateClick,
                weight = 1f
            )
        }
    }
}

@Composable
fun DateField(
    label: String,
    value: String,
    onClick: () -> Unit,
    weight: Float = 1f
) {
    Column(
        modifier = Modifier
            .weight(weight)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(12.dp)
        )
    }
}

@Composable
fun FilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Chip(
        onClick = onClick,
        selected = selected,
        colors = ChipDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        label = { Text(text) }
    )
}

@Composable
fun SummaryGroup(
    totalLabel: String,
    totalAmount: String,
    grandTotalLabel: String,
    grandTotalAmount: String
) {
    ConnectedGroup(
        leftCorner = RoundedCornerShape(32.dp),
        rightCorner = RoundedCornerShape(32.dp),
        touchCornerLeft = RoundedCornerShape(8.dp),
        touchCornerRight = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Hero card - Total Obtained
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(28.dp),
                elevation = 0.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = totalLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = totalAmount,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            // Grand Total card - smaller
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                shape = RoundedCornerShape(28.dp),
                elevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.foundation.layout.Alignment.CenterVertically
                ) {
                    Text(
                        text = grandTotalLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = grandTotalAmount,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.RemoveShoppingCart,
            contentDescription = null,
            modifier = androidx.compose.foundation.layout.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.no_sales),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.no_sales_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SaleItemRow(sale: com.example.salestracker.data.Sale, onDelete: (Long) -> Unit) {
    ConnectedGroup(
        leftCorner = RoundedCornerShape(32.dp),
        rightCorner = RoundedCornerShape(32.dp),
        touchCornerLeft = RoundedCornerShape(8.dp),
        touchCornerRight = RoundedCornerShape(8.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(vertical = 4.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            shape = RoundedCornerShape(28.dp),
            elevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clickable(onClick = {}),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.foundation.layout.Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = sale.itemName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "Qty: ${sale.quantity}  •  ${sale.date}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = formatRupiah(sale.total),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { onDelete(sale.id) },
                        colors = IconButtonDefaults.colors(
                            contentColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                    }
                }
            }
        }
    }
}

@Composable
fun AddSaleSheet(
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Double) -> Unit,
    itemName: String,
    onItemNameChange: (String) -> Unit,
    quantity: String,
    onQuantityChange: (String) -> Unit,
    price: String,
    onPriceChange: (String) -> Unit,
    recentItems: List<String>,
    onRecentItemClick: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .heightIn(min = 400.dp)
        ) {
            Text(
                text = stringResource(R.string.add_sale),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = itemName,
                onValueChange = onItemNameChange,
                label = { Text(stringResource(R.string.item_name)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            Spacer(Modifier.height(12.dp))

            if (recentItems.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.recent_items),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recentItems.forEach { item ->
                        TextButton(
                            onClick = { onRecentItemClick(item) },
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Text(item)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = quantity,
                    onValueChange = onQuantityChange,
                    label = { Text(stringResource(R.string.quantity)) },
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = onPriceChange,
                    label = { Text(stringResource(R.string.price)) },
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { onDismiss() },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (itemName.isBlank()) return@Button
                        onConfirm(itemName, quantity.toIntOrNull() ?: 0, price.toDoubleOrNull() ?: 0.0)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

private fun openXlsx(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (intent.resolveActivity(context.packageManager) != null) {
        context.startActivity(intent)
    }
}

private fun formatRupiah(amount: Double): String {
    val rounded = Math.ceil(amount)
    val nf = java.text.NumberFormat.getIntegerInstance(java.util.Locale("id", "ID"))
    return "Rp ${nf.format(rounded.toLong())}"
}

@Composable
fun ConnectedGroup(
    modifier: Modifier = Modifier,
    leftCorner: Shape = RoundedCornerShape(32.dp),
    rightCorner: Shape = RoundedCornerShape(32.dp),
    touchCornerLeft: Shape = RoundedCornerShape(8.dp),
    touchCornerRight: Shape = RoundedCornerShape(8.dp),
    gap: Dp = 4.dp,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        content()
    }
}

