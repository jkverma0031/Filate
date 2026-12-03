package com.chiezy.filemanager.ui.recent

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.repository.ClipboardRepository
import com.chiezy.filemanager.data.repository.FileRepository
import com.chiezy.filemanager.data.repository.MediaStoreRepository
import com.chiezy.filemanager.data.repository.RecycleBinRepository
import com.chiezy.filemanager.util.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class RecentFilesUiState(
    val files: List<FileItem> = emptyList(),
    val selectedCategory: FileCategory? = null,
    val isGridView: Boolean = false,
    val isLoading: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val isSelectMode: Boolean = false,
    val pinnedPaths: Set<String> = emptySet()
)

class RecentFilesViewModel(application: Application) : AndroidViewModel(application) {

    private val mediaStoreRepository = MediaStoreRepository(application)
    private val fileRepository = FileRepository()
    private val recycleBinRepository = RecycleBinRepository(application)
    private val themePreferences = ThemePreferences.getInstance(application)
    private var allFiles: List<FileItem> = emptyList()

    private val themePrefs = com.chiezy.filemanager.data.datastore.ThemePreferences.getInstance(application)
    private val _uiState = MutableStateFlow(
        RecentFilesUiState(
            isLoading = true,
            isGridView = themePrefs.getViewMode("recent", defaultGrid = false)
        )
    )
    val uiState: StateFlow<RecentFilesUiState> = _uiState.asStateFlow()

    init {
        loadRecentFiles()
        viewModelScope.launch {
            themePreferences.pinnedPathsFlow.collect { pinned ->
                _uiState.value = _uiState.value.copy(pinnedPaths = pinned)
            }
        }
    }

    fun loadRecentFiles() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            allFiles = mediaStoreRepository.getRecentFiles(limit = 100)
            applyFilter(_uiState.value.selectedCategory)
        }
    }

    fun selectCategory(category: FileCategory?) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
        applyFilter(category)
    }

    fun toggleViewMode() {
        val newMode = !_uiState.value.isGridView
        themePrefs.setViewMode("recent", newMode)
        _uiState.value = _uiState.value.copy(isGridView = newMode)
    }

    fun toggleSelection(path: String) {
        val current = _uiState.value.selectedPaths.toMutableSet()
        if (current.contains(path)) {
            current.remove(path)
        } else {
            current.add(path)
        }
        _uiState.value = _uiState.value.copy(
            selectedPaths = current,
            isSelectMode = current.isNotEmpty()
        )
    }

    fun setSelection(paths: Set<String>) {
        _uiState.value = _uiState.value.copy(
            selectedPaths = paths,
            isSelectMode = paths.isNotEmpty()
        )
    }

    fun selectAll() {
        val all = _uiState.value.files.map { it.path }.toSet()
        _uiState.value = _uiState.value.copy(
            selectedPaths = all,
            isSelectMode = all.isNotEmpty()
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedPaths = emptySet(),
            isSelectMode = false
        )
    }

    fun startCopy() {
        val selectedFiles = _uiState.value.selectedPaths.map { File(it) }
        ClipboardRepository.copy(selectedFiles)
        clearSelection()
        Toast.makeText(getApplication(), "Copied ${selectedFiles.size} item(s). Choose folder and tap Paste Here.", Toast.LENGTH_SHORT).show()
    }

    fun startMove() {
        val selectedFiles = _uiState.value.selectedPaths.map { File(it) }
        ClipboardRepository.move(selectedFiles)
        clearSelection()
        Toast.makeText(getApplication(), "Moving ${selectedFiles.size} item(s). Choose folder and tap Paste Here.", Toast.LENGTH_SHORT).show()
    }

    fun deleteSelected(onComplete: (Int) -> Unit = {}) {
        val paths = _uiState.value.selectedPaths.toList()
        viewModelScope.launch {
            var count = 0
            withContext(Dispatchers.IO) {
                paths.forEach { path ->
                    val result = recycleBinRepository.moveToTrash(File(path))
                    if (result.isSuccess) count++
                }
            }
            val deletedSet = paths.toSet()
            allFiles = allFiles.filterNot { deletedSet.contains(it.path) }
            clearSelection()
            applyFilter(_uiState.value.selectedCategory)
            Toast.makeText(getApplication(), "Moved $count item(s) to Trash", Toast.LENGTH_SHORT).show()
            onComplete(count)
        }
    }

    fun renameFile(oldFile: File, newName: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = fileRepository.renameFile(oldFile, newName)
            result.onSuccess { newFile ->
                allFiles = allFiles.map {
                    if (it.path == oldFile.absolutePath) {
                        it.copy(name = newFile.name, path = newFile.absolutePath)
                    } else it
                }
                clearSelection()
                applyFilter(_uiState.value.selectedCategory)
                Toast.makeText(getApplication(), "Renamed successfully", Toast.LENGTH_SHORT).show()
                onComplete()
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Rename failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    suspend fun getProperties(file: File): Map<String, String> {
        return fileRepository.getProperties(file)
    }

    fun togglePinSelected() {
        val paths = _uiState.value.selectedPaths.toList()
        if (paths.isEmpty()) return
        val currentPinned = _uiState.value.pinnedPaths
        val allPinned = paths.all { ThemePreferences.isPathPinned(it, currentPinned) }
        viewModelScope.launch {
            themePreferences.setPinned(paths, pinned = !allPinned)
            clearSelection()
            val msg = if (allPinned) "Unpinned from Home" else "Pinned to Home"
            Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyFilter(category: FileCategory?) {
        val filtered = if (category == null) {
            allFiles
        } else {
            allFiles.filter { it.category == category }
        }
        _uiState.value = _uiState.value.copy(files = filtered, isLoading = false)
    }
}
