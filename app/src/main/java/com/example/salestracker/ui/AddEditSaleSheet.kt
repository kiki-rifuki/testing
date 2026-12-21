package com.example.salestracker.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.salestracker.R
import com.example.salestracker.data.Sale
import com.example.salestracker.data.SavedName
import com.example.salestracker.util.MAX_AMOUNT_DIGITS
import com.example.salestracker.util.formatAmount
import com.example.salestracker.util.formatMoney
import com.example.salestracker.util.parseQuantity
import java.time.LocalDate

fun pickDate(context: Context, initial: String, onPicked: (String) -> Unit) {
    val date = runCatching { LocalDate.parse(initial) }.getOrDefault(LocalDate.now())
    DatePickerDialog(
        context,
        { _, year, month, day -> onPicked(LocalDate.of(year, month + 1, day).toString()) },
        date.year,
        date.monthValue - 1,
        date.dayOfMonth
    ).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSaleSheet(
    existing: Sale?,
    savedNames: List<SavedName>,
    onDismiss: () -> Unit,
    onSave: (date: String, itemName: String, quantity: Int, amount: Long, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.itemName.orEmpty()) }
    var quantity by remember { mutableStateOf(existing?.quantity?.toString().orEmpty()) }
    var amount by remember { mutableStateOf(existing?.amount) }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var showSuggestions by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val matches = remember(name, savedNames, showSuggestions) {
        if (!showSuggestions || name.isBlank()) {
            emptyList()
        } else {
            savedNames.filter { it.name.contains(name.trim(), ignoreCase = true) && it.name != name.trim() }.take(5)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(if (existing == null) R.string.add_sale else R.string.edit_sale),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    showSuggestions = true
                },
                label = { Text(stringResource(R.string.item_name)) },
                isError = submitted && name.isBlank(),
                supportingText = if (submitted && name.isBlank()) {
                    { Text(stringResource(R.string.name_required)) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (matches.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        matches.forEach { saved ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        name = saved.name
                                        saved.lastUsedAmount?.let { amount = it }
                                        showSuggestions = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(saved.name, modifier = Modifier.weight(1f))
                                saved.lastUsedAmount?.let {
                                    Text(
                                        formatMoney(it),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.quantity)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && parseQuantity(quantity) == null,
                    supportingText = if (submitted && parseQuantity(quantity) == null) {
                        { Text(stringResource(R.string.quantity_invalid)) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                val amountText = amount?.let(::formatAmount).orEmpty()
                // shortcut: caret is locked to the end, so the user cannot edit digits in the middle. Upgrade only if requested.
                OutlinedTextField(
                    value = TextFieldValue(text = amountText, selection = TextRange(amountText.length)),
                    onValueChange = { input ->
                        val digits = input.text.filter(Char::isDigit).take(MAX_AMOUNT_DIGITS)
                        amount = digits.toLongOrNull()
                    },
                    prefix = { Text(stringResource(R.string.currency_prefix)) },
                    label = { Text(stringResource(R.string.amount_received)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && amount.let { it == null || it <= 0 },
                    supportingText = if (submitted && amount.let { it == null || it <= 0 }) {
                        { Text(stringResource(R.string.amount_invalid)) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Surface(
                onClick = { pickDate(context, date) { date = it } },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(stringResource(R.string.date), style = MaterialTheme.typography.labelSmall)
                    Text(formatDate(date), style = MaterialTheme.typography.bodyLarge)
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.note)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    submitted = true
                    val qty = parseQuantity(quantity)
                    if (name.isNotBlank() && qty != null && amount != null && amount!! > 0) {
                        onSave(date, name, qty, amount!!, note)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
