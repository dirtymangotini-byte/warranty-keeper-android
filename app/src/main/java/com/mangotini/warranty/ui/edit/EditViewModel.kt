package com.mangotini.warranty.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.data.WarrantyRepository
import com.mangotini.warranty.domain.Money
import com.mangotini.warranty.domain.WarrantyMath
import com.mangotini.warranty.notifications.ReminderScheduler
import com.mangotini.warranty.photo.PhotoStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Currency
import java.util.UUID

enum class PhotoSlot { RECEIPT, ITEM }

data class EditUiState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val name: String = "",
    val shop: String = "",
    val purchaseDate: LocalDate = LocalDate.now(),
    val price: String = "",
    val currencyCode: String = Money.defaultCurrencyCode(),
    val months: String = "",
    val warrantyEndDate: LocalDate = LocalDate.now(),
    val endDateEdited: Boolean = false,
    val modelOrSerial: String = "",
    val note: String = "",
    val receiptPhoto: String? = null,
    val itemPhoto: String? = null,
    val nameError: String? = null,
    val shopError: String? = null,
    val priceError: String? = null,
    val monthsError: String? = null,
    val endDateError: String? = null,
    val generalError: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

class EditViewModel(
    private val itemId: String?,
    private val repository: WarrantyRepository,
    private val photoStore: PhotoStore,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {
    private val _ui = MutableStateFlow(EditUiState(loading = itemId != null))
    val ui: StateFlow<EditUiState> = _ui.asStateFlow()

    private var loadedItem: WarrantyItem? = null
    private val unsavedNewFiles = LinkedHashSet<String>()
    private var saved = false

    init {
        if (itemId == null) {
            _ui.update { it.copy(loading = false) }
        } else {
            viewModelScope.launch {
                val item = repository.getById(itemId)
                if (item == null) {
                    _ui.update { it.copy(loading = false, notFound = true) }
                } else {
                    loadedItem = item
                    _ui.value = EditUiState(
                        loading = false,
                        name = item.name,
                        shop = item.shop,
                        purchaseDate = item.purchaseDate,
                        price = item.priceMinor?.let { Money.formatPlain(it, item.currencyCode) } ?: "",
                        currencyCode = item.currencyCode,
                        months = item.warrantyMonths.toString(),
                        warrantyEndDate = item.endDate,
                        endDateEdited = item.endDateEdited,
                        modelOrSerial = item.modelOrSerial ?: "",
                        note = item.note ?: "",
                        receiptPhoto = item.receiptPhoto,
                        itemPhoto = item.itemPhoto
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) = _ui.update {
        it.copy(name = value.take(200), nameError = null, generalError = null)
    }

    fun onShopChange(value: String) = _ui.update {
        it.copy(shop = value.take(200), shopError = null, generalError = null)
    }

    fun onPriceChange(value: String) = _ui.update {
        it.copy(price = value.take(20), priceError = null, generalError = null)
    }

    fun onMonthsChange(raw: String) {
        val clean = raw.filter { it.isDigit() }.take(4)
        _ui.update { state ->
            val edited = state.endDateEdited
            val months = clean.toIntOrNull()
            val end = if (!edited && months != null && months in 1..600) {
                WarrantyMath.calculatedEnd(state.purchaseDate, months)
            } else {
                state.warrantyEndDate
            }
            state.copy(
                months = clean,
                warrantyEndDate = end,
                monthsError = null,
                endDateError = null,
                generalError = null
            )
        }
    }

    fun onPurchaseDateChange(date: LocalDate) {
        _ui.update { state ->
            val months = state.months.toIntOrNull()
            val end = if (!state.endDateEdited && months != null && months in 1..600) {
                WarrantyMath.calculatedEnd(date, months)
            } else {
                state.warrantyEndDate
            }
            state.copy(purchaseDate = date, warrantyEndDate = end, endDateError = null)
        }
    }

    fun onEndDateChange(date: LocalDate) = _ui.update {
        it.copy(warrantyEndDate = date, endDateEdited = true, endDateError = null)
    }

    fun resetEndDate() {
        val state = _ui.value
        val months = state.months.toIntOrNull()
        if (months == null || months !in 1..600) {
            _ui.update { it.copy(monthsError = "Enter months from 1 to 600.") }
            return
        }
        _ui.update {
            it.copy(
                warrantyEndDate = WarrantyMath.calculatedEnd(it.purchaseDate, months),
                endDateEdited = false,
                endDateError = null
            )
        }
    }

    fun onModelOrSerialChange(value: String) = _ui.update {
        it.copy(modelOrSerial = value.take(200), generalError = null)
    }

    fun onNoteChange(value: String) = _ui.update {
        it.copy(note = value.take(5000), generalError = null)
    }

    fun onPhotoSaved(slot: PhotoSlot, fileName: String) {
        val state = _ui.value
        val current = if (slot == PhotoSlot.RECEIPT) state.receiptPhoto else state.itemPhoto
        val original = if (slot == PhotoSlot.RECEIPT) loadedItem?.receiptPhoto else loadedItem?.itemPhoto
        if (current != null && current != original) {
            photoStore.delete(current)
            unsavedNewFiles.remove(current)
        }
        unsavedNewFiles += fileName
        _ui.update {
            if (slot == PhotoSlot.RECEIPT) it.copy(receiptPhoto = fileName)
            else it.copy(itemPhoto = fileName)
        }
    }

    fun onPhotoRemoved(slot: PhotoSlot) {
        val state = _ui.value
        val current = if (slot == PhotoSlot.RECEIPT) state.receiptPhoto else state.itemPhoto
        val original = if (slot == PhotoSlot.RECEIPT) loadedItem?.receiptPhoto else loadedItem?.itemPhoto
        if (current != null && current != original) {
            photoStore.delete(current)
            unsavedNewFiles.remove(current)
        }
        _ui.update {
            if (slot == PhotoSlot.RECEIPT) it.copy(receiptPhoto = null) else it.copy(itemPhoto = null)
        }
    }

    fun save() {
        val state = _ui.value
        if (state.saving || state.loading || state.notFound) return
        val name = state.name.trim()
        val shop = state.shop.trim()
        val currency = runCatching { Currency.getInstance(state.currencyCode) }
            .getOrElse { Currency.getInstance(Money.defaultCurrencyCode()) }
        val priceMinor = if (state.price.isBlank()) null else Money.parseToMinor(state.price, currency)
        val months = state.months.toIntOrNull()

        val nameError = if (name.isEmpty()) "Enter a name." else null
        val shopError = if (shop.isEmpty()) "Enter a shop or seller." else null
        val priceError = if (state.price.isNotBlank() && priceMinor == null) {
            "Enter a price like 12.99, or leave it blank."
        } else null
        val monthsError = if (months == null || months !in 1..600) "Enter months from 1 to 600." else null
        val endDateError = if (state.warrantyEndDate.isBefore(state.purchaseDate)) {
            "End date cannot be before the purchase date."
        } else null

        if (nameError != null || shopError != null || priceError != null || monthsError != null || endDateError != null) {
            _ui.update {
                it.copy(
                    nameError = nameError,
                    shopError = shopError,
                    priceError = priceError,
                    monthsError = monthsError,
                    endDateError = endDateError
                )
            }
            return
        }

        _ui.update { it.copy(saving = true, generalError = null) }
        viewModelScope.launch {
            try {
                val existing = loadedItem
                val now = System.currentTimeMillis()
                val item = WarrantyItem(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    name = name,
                    shop = shop,
                    purchaseDateEpochDay = state.purchaseDate.toEpochDay(),
                    priceMinor = priceMinor,
                    currencyCode = currency.currencyCode,
                    warrantyMonths = months!!,
                    warrantyEndEpochDay = state.warrantyEndDate.toEpochDay(),
                    endDateEdited = state.endDateEdited,
                    modelOrSerial = state.modelOrSerial.trim().ifEmpty { null },
                    note = state.note.trim().ifEmpty { null },
                    receiptPhoto = state.receiptPhoto,
                    itemPhoto = state.itemPhoto,
                    reminderSentAtEpochMillis = existing?.reminderSentAtEpochMillis,
                    createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
                    updatedAtEpochMillis = now
                )
                repository.save(item)

                if (existing != null) {
                    existing.receiptPhoto?.takeIf { it != state.receiptPhoto }?.let(photoStore::delete)
                    existing.itemPhoto?.takeIf { it != state.itemPhoto }?.let(photoStore::delete)
                }
                saved = true
                unsavedNewFiles.clear()
                runCatching { reminderScheduler.scheduleFor(item) }
                _ui.update { it.copy(saving = false, saved = true) }
            } catch (error: Exception) {
                _ui.update { it.copy(saving = false, generalError = "Could not save this item. Try again.") }
            }
        }
    }

    override fun onCleared() {
        if (!saved) {
            unsavedNewFiles.forEach { photoStore.delete(it) }
        }
        super.onCleared()
    }
}
