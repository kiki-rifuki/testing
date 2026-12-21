package com.example.salestracker.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.salestracker.R
import com.example.salestracker.util.ImportMapping

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.importState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = displayName(context, uri)
            val mime = context.contentResolver.getType(uri)
            viewModel.loadImportFile(uri, name, mime)
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.import_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    picker.launch(
                        arrayOf(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "text/csv",
                            "text/comma-separated-values",
                            "application/octet-stream"
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(stringResource(R.string.choose_file))
            }
            if (state.busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            val table = state.table
            val mapping = state.mapping
            if (table == null) {
                Text(
                    stringResource(R.string.no_file_chosen),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (mapping != null) {
                if (state.fileName.isNotEmpty()) {
                    Text(state.fileName, style = MaterialTheme.typography.titleSmall)
                }
                val headers = table.headers
                ColumnPicker(stringResource(R.string.map_date), headers, mapping.date, false) {
                    viewModel.updateImportMapping(mapping.copy(date = it))
                }
                ColumnPicker(stringResource(R.string.map_item), headers, mapping.item, false) {
                    viewModel.updateImportMapping(mapping.copy(item = it))
                }
                ColumnPicker(stringResource(R.string.map_quantity), headers, mapping.quantity, false) {
                    viewModel.updateImportMapping(mapping.copy(quantity = it))
                }
                ColumnPicker(stringResource(R.string.map_price), headers, mapping.price, false) {
                    viewModel.updateImportMapping(mapping.copy(price = it))
                }
                ColumnPicker(stringResource(R.string.map_total), headers, mapping.total ?: -1, true) {
                    viewModel.updateImportMapping(mapping.copy(total = it.takeIf { c -> c >= 0 }))
                }
                ColumnPicker(stringResource(R.string.map_order_id), headers, mapping.orderId ?: -1, true) {
                    viewModel.updateImportMapping(mapping.copy(orderId = it.takeIf { c -> c >= 0 }))
                }
                ColumnPicker(stringResource(R.string.map_note), headers, mapping.note ?: -1, true) {
                    viewModel.updateImportMapping(mapping.copy(note = it.takeIf { c -> c >= 0 }))
                }
                val valid = mapping.date >= 0 && mapping.item >= 0 && mapping.quantity >= 0 && mapping.price >= 0
                if (!valid) {
                    Text(
                        stringResource(R.string.mapping_required),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (table.rows.isNotEmpty()) {
                    Text(
                        stringResource(R.string.preview),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val previewRows = listOf(headers) + table.rows.take(5)
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        previewRows.forEachIndexed { rowIndex, row ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                headers.indices.forEach { column ->
                                    Text(
                                        text = row.getOrNull(column).orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (rowIndex == 0) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = { viewModel.commitImport() },
                    enabled = valid && !state.busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.import_action))
                }
            }
        }
    }
}

private fun displayName(context: Context, uri: Uri): String {
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) {
                val value = cursor.getString(index)
                if (!value.isNullOrBlank()) return value
            }
        }
    }
    return uri.lastPathSegment.orEmpty()
}

@Composable
private fun ColumnPicker(
    label: String,
    headers: List<String>,
    selected: Int,
    allowNone: Boolean,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val current = if (selected >= 0) headers.getOrNull(selected) ?: stringResource(R.string.none) else stringResource(R.string.none)
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(
                text = "$label: $current",
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text("▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (allowNone) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.none)) },
                    onClick = {
                        expanded = false
                        onSelect(-1)
                    }
                )
            }
            headers.forEachIndexed { index, header ->
                DropdownMenuItem(
                    text = { Text(header.ifBlank { "#${index + 1}" }) },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    }
                )
            }
        }
    }
}
