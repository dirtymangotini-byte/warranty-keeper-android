package com.mangotini.warranty.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.data.WarrantyRepository
import com.mangotini.warranty.notifications.ReminderScheduler
import com.mangotini.warranty.photo.PhotoStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val loading: Boolean = true,
    val item: WarrantyItem? = null,
    val deleting: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null
)

class DetailViewModel(
    private val itemId: String,
    private val repository: WarrantyRepository,
    private val photoStore: PhotoStore,
    private val scheduler: ReminderScheduler
) : ViewModel() {
    private val _ui = MutableStateFlow(DetailUiState())
    val ui: StateFlow<DetailUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeItem(itemId).collect { item ->
                _ui.update { it.copy(loading = false, item = item) }
            }
        }
    }

    fun delete() {
        val item = _ui.value.item ?: return
        if (_ui.value.deleting) return
        _ui.update { it.copy(deleting = true, error = null) }
        viewModelScope.launch {
            try {
                repository.delete(item.id)
                item.receiptPhoto?.let(photoStore::delete)
                item.itemPhoto?.let(photoStore::delete)
                scheduler.cancel(item.id)
                _ui.update { it.copy(deleting = false, deleted = true) }
            } catch (error: Exception) {
                _ui.update { it.copy(deleting = false, error = "Could not delete this item. Try again.") }
            }
        }
    }

    fun clearError() = _ui.update { it.copy(error = null) }
}
