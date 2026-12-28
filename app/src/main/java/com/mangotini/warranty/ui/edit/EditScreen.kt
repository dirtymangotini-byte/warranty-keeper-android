package com.mangotini.warranty.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mangotini.warranty.AppGraph
import com.mangotini.warranty.domain.WarrantyMath
import com.mangotini.warranty.photo.PhotoHandler
import com.mangotini.warranty.photo.PhotoOutcome
import com.mangotini.warranty.ui.PhotoImage
import com.mangotini.warranty.ui.simpleViewModelFactory
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Currency
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    itemId: String?,
    photoHandler: PhotoHandler,
    onDone: () -> Unit
) {
    val container = AppGraph.container
    val viewModel: EditViewModel = viewModel(
        key = "edit-${itemId ?: "new"}",
        factory = simpleViewModelFactory {
            EditViewModel(itemId, container.repository, container.photoStore, container.reminderScheduler)
        }
    )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showPurchasePicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    LaunchedEffect(ui.saved) {
        if (ui.saved) onDone()
    }

    fun useOutcome(slot: PhotoSlot, outcome: PhotoOutcome) {
        when (outcome) {
            is PhotoOutcome.Saved -> viewModel.onPhotoSaved(slot, outcome.fileName)
            PhotoOutcome.Cancelled -> Unit
            is PhotoOutcome.Failed -> scope.launch { snackbarHostState.showSnackbar(outcome.message) }
        }
    }

    if (showPurchasePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = ui.purchaseDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPurchasePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        viewModel.onPurchaseDateChange(
                            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        )
                    }
                    showPurchasePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showPurchasePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showEndPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = ui.warrantyEndDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        viewModel.onEndDateChange(
                            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        )
                    }
                    showEndPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (itemId == null) "Add item" else "Edit item") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!ui.loading && !ui.notFound) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Button(
                        onClick = viewModel::save,
                        enabled = !ui.saving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("saveItemButton")
                    ) {
                        if (ui.saving) CircularProgressIndicator(
                            modifier = Modifier.height(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        ) else Text("Save item")
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            ui.loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            ui.notFound -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("This item was deleted.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDone) { Text("Go back") }
            }

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ui.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text("Name") },
                    singleLine = true,
                    isError = ui.nameError != null,
                    supportingText = ui.nameError?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nameField")
                )
                OutlinedTextField(
                    value = ui.shop,
                    onValueChange = viewModel::onShopChange,
                    label = { Text("Shop or seller") },
                    singleLine = true,
                    isError = ui.shopError != null,
                    supportingText = ui.shopError?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopField")
                )

                DateButton(
                    label = "Purchase date",
                    date = ui.purchaseDate,
                    onClick = { showPurchasePicker = true },
                    modifier = Modifier.testTag("purchaseDateButton")
                )

                val symbol = runCatching { Currency.getInstance(ui.currencyCode).getSymbol(Locale.getDefault()) }
                    .getOrDefault(ui.currencyCode)
                OutlinedTextField(
                    value = ui.price,
                    onValueChange = viewModel::onPriceChange,
                    label = { Text("Price (optional)") },
                    prefix = { Text(symbol) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = ui.priceError != null,
                    supportingText = ui.priceError?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("priceField")
                )
                OutlinedTextField(
                    value = ui.months,
                    onValueChange = viewModel::onMonthsChange,
                    label = { Text("Warranty length (months)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = ui.monthsError != null,
                    supportingText = ui.monthsError?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monthsField")
                )

                DateButton(
                    label = "Warranty end date",
                    date = ui.warrantyEndDate,
                    onClick = { showEndPicker = true },
                    modifier = Modifier.testTag("endDateButton")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (ui.endDateEdited) "Set by hand." else "Calculated from the purchase date and length.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (ui.endDateEdited) {
                        TextButton(onClick = viewModel::resetEndDate) { Text("Reset to calculated") }
                    }
                }
                if (ui.endDateError != null) {
                    Text(
                        text = ui.endDateError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = ui.modelOrSerial,
                    onValueChange = viewModel::onModelOrSerialChange,
                    label = { Text("Model or serial (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("modelField")
                )
                OutlinedTextField(
                    value = ui.note,
                    onValueChange = viewModel::onNoteChange,
                    label = { Text("Note (optional)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("noteField")
                )

                Text(
                    text = "Photos (optional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                PhotoSlotCard(
                    title = "Receipt photo",
                    fileName = ui.receiptPhoto,
                    imageTag = "receiptPhotoImage",
                    takeTag = "takeReceiptPhoto",
                    pickTag = "pickReceiptPhoto",
                    onTake = { photoHandler.takePhoto { useOutcome(PhotoSlot.RECEIPT, it) } },
                    onPick = { photoHandler.pickPhoto { useOutcome(PhotoSlot.RECEIPT, it) } },
                    onRemove = { viewModel.onPhotoRemoved(PhotoSlot.RECEIPT) }
                )
                PhotoSlotCard(
                    title = "Item or label photo",
                    fileName = ui.itemPhoto,
                    imageTag = "itemPhotoImage",
                    takeTag = "takeItemPhoto",
                    pickTag = "pickItemPhoto",
                    onTake = { photoHandler.takePhoto { useOutcome(PhotoSlot.ITEM, it) } },
                    onPick = { photoHandler.pickPhoto { useOutcome(PhotoSlot.ITEM, it) } },
                    onRemove = { viewModel.onPhotoRemoved(PhotoSlot.ITEM) }
                )
                if (ui.generalError != null) {
                    Text(
                        text = ui.generalError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun DateButton(
    label: String,
    date: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = WarrantyMath.formatDate(date),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun PhotoSlotCard(
    title: String,
    fileName: String?,
    imageTag: String,
    takeTag: String,
    pickTag: String,
    onTake: () -> Unit,
    onPick: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (fileName != null) {
                PhotoImage(
                    fileName = fileName,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .testTag(imageTag)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No photo",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTake,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(takeTag)
                ) { Text("Take photo") }
                OutlinedButton(
                    onClick = onPick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(pickTag)
                ) { Text("Choose photo") }
            }
            if (fileName != null) {
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove${title.replace(" ", "")}")
                ) { Text("Remove photo") }
            }
        }
    }
}
