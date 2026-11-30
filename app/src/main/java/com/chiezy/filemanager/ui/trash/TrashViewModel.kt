package com.chiezy.filemanager.ui.trash

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.repository.RecycleBinRepository
import com.chiezy.filemanager.data.repository.TrashItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class TrashUiState(
    val items: List<TrashItem> = emptyList(),
    val isLoading: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val isSelectMode: Boolean = false
)

class TrashViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RecycleBinRepository(application)

    private val _uiState = MutableStateFlow(TrashUiState(isLoading = true))
    val uiState: StateFlow<TrashUiState> = _uiState.asStateFlow()

    init {
        loadItems()
    }

    fun getTrashFile(item: TrashItem): File {
        return File(File(getApplication<Application>().filesDir, "trash"), item.trashFileName)
    }

    fun loadItems() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val list = repository.getTrashItems()
            val validIds = list.map { it.id }.toSet()
            val keptSelection = _uiState.value.selectedIds.intersect(validIds)
            _uiState.value = _uiState.value.copy(
                items = list,
                isLoading = false,
                selectedIds = keptSelection,
                isSelectMode = keptSelection.isNotEmpty()
            )
        }
    }

    fun toggleSelection(id: String) {
        val next = _uiState.value.selectedIds.toMutableSet()
        if (next.contains(id)) next.remove(id) else next.add(id)
        _uiState.value = _uiState.value.copy(
            selectedIds = next,
            isSelectMode = next.isNotEmpty()
        )
    }

    fun setSelection(ids: Set<String>) {
        _uiState.value = _uiState.value.copy(
            selectedIds = ids,
            isSelectMode = ids.isNotEmpty()
        )
    }

    fun selectAll() {
        val all = _uiState.value.items.map { it.id }.toSet()
        _uiState.value = _uiState.value.copy(
            selectedIds = all,
            isSelectMode = all.isNotEmpty()
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedIds = emptySet(),
            isSelectMode = false
        )
    }

    fun restore(item: TrashItem) {
        viewModelScope.launch {
            val res = repository.restoreItem(item)
            res.onSuccess {
                Toast.makeText(getApplication(), "Restored to ${it.name}", Toast.LENGTH_SHORT).show()
                loadItems()
            }.onFailure {
                Toast.makeText(getApplication(), "Failed to restore: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun restoreSelected() {
        val selected = _uiState.value.items.filter { _uiState.value.selectedIds.contains(it.id) }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            selected.forEach { item ->
                if (repository.restoreItem(item).isSuccess) count++
            }
            clearSelection()
            Toast.makeText(getApplication(), "Restored $count item(s)", Toast.LENGTH_SHORT).show()
            loadItems()
        }
    }

    fun deletePermanently(item: TrashItem) {
        viewModelScope.launch {
            val res = repository.deletePermanently(item)
            res.onSuccess {
                Toast.makeText(getApplication(), "Deleted permanently", Toast.LENGTH_SHORT).show()
                loadItems()
            }.onFailure {
                Toast.makeText(getApplication(), "Failed to delete: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteSelectedPermanently() {
        val selected = _uiState.value.items.filter { _uiState.value.selectedIds.contains(it.id) }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            selected.forEach { item ->
                if (repository.deletePermanently(item).isSuccess) count++
            }
            clearSelection()
            Toast.makeText(getApplication(), "Permanently deleted $count item(s)", Toast.LENGTH_SHORT).show()
            loadItems()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val res = repository.emptyTrash()
            res.onSuccess { count ->
                clearSelection()
                Toast.makeText(getApplication(), "Emptied $count items", Toast.LENGTH_SHORT).show()
                loadItems()
            }.onFailure {
                Toast.makeText(getApplication(), "Failed to empty trash", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
