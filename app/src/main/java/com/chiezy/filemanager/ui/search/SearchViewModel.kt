package com.chiezy.filemanager.ui.search

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.repository.ClipboardRepository
import com.chiezy.filemanager.data.repository.FileRepository
import com.chiezy.filemanager.data.repository.RecycleBinRepository
import com.chiezy.filemanager.data.repository.SearchRepository
import com.chiezy.filemanager.data.repository.ZipRepository
import com.chiezy.filemanager.util.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(FlowPreview::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val searchRepository = SearchRepository(application)
    private val themePreferences = ThemePreferences.getInstance(application)
    private val fileRepository = FileRepository()
    private val recycleBinRepository = RecycleBinRepository(application)
    private val zipRepository = ZipRepository()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<FileCategory?>(null)
    val selectedCategory: StateFlow<FileCategory?> = _selectedCategory.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FileItem>>(emptyList())
    val searchResults: StateFlow<List<FileItem>> = _searchResults.asStateFlow()

    val searchHistory: StateFlow<List<String>> = themePreferences.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedPaths: StateFlow<Set<String>> = themePreferences.pinnedPathsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // Selection State
    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths.asStateFlow()

    private val _isSelectMode = MutableStateFlow(false)
    val isSelectMode: StateFlow<Boolean> = _isSelectMode.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                _searchQuery.debounce(250).distinctUntilChanged(),
                _selectedCategory
            ) { query, category ->
                Pair(query, category)
            }.collect { (query, category) ->
                if (query.isBlank()) {
                    _searchResults.value = emptyList()
                    _isSearching.value = false
                    clearSelection()
                } else {
                    _isSearching.value = true
                    val results = searchRepository.searchFiles(query, category)
                    _searchResults.value = results
                    _isSearching.value = false
                    // Filter selection if items were removed
                    val validPaths = results.map { it.path }.toSet()
                    _selectedPaths.value = _selectedPaths.value.intersect(validPaths)
                    if (_selectedPaths.value.isEmpty()) {
                        _isSelectMode.value = false
                    }

                    if (query.length >= 2) {
                        themePreferences.addSearchQuery(query)
                    }
                }
            }
        }
    }

    fun updateQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearQuery() {
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        clearSelection()
    }

    fun selectCategory(category: FileCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun removeHistoryItem(query: String) {
        viewModelScope.launch {
            themePreferences.removeSearchQuery(query)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            themePreferences.clearSearchHistory()
        }
    }

    // ── Selection Operations ──

    fun toggleSelection(path: String) {
        val current = _selectedPaths.value.toMutableSet()
        if (current.contains(path)) {
            current.remove(path)
        } else {
            current.add(path)
        }
        _selectedPaths.value = current
        _isSelectMode.value = current.isNotEmpty()
    }

    fun selectAll() {
        _selectedPaths.value = _searchResults.value.map { it.path }.toSet()
        _isSelectMode.value = _selectedPaths.value.isNotEmpty()
    }

    fun clearSelection() {
        _selectedPaths.value = emptySet()
        _isSelectMode.value = false
    }

    fun startCopy() {
        val selectedFiles = _selectedPaths.value.map { File(it) }
        ClipboardRepository.copy(selectedFiles)
        clearSelection()
        Toast.makeText(getApplication(), "Copied ${selectedFiles.size} items. Choose folder in Storage and tap Paste Here.", Toast.LENGTH_SHORT).show()
    }

    fun startMove() {
        val selectedFiles = _selectedPaths.value.map { File(it) }
        ClipboardRepository.move(selectedFiles)
        clearSelection()
        Toast.makeText(getApplication(), "Moved ${selectedFiles.size} items. Choose folder in Storage and tap Paste Here.", Toast.LENGTH_SHORT).show()
    }

    fun deleteSelected(onComplete: (Int) -> Unit = {}) {
        val paths = _selectedPaths.value.toList()
        viewModelScope.launch {
            var count = 0
            withContext(Dispatchers.IO) {
                paths.forEach { path ->
                    val file = File(path)
                    val result = recycleBinRepository.moveToTrash(file)
                    if (result.isSuccess) count++
                }
            }
            // Remove deleted files from search results
            val deletedSet = paths.toSet()
            _searchResults.value = _searchResults.value.filterNot { deletedSet.contains(it.path) }
            clearSelection()
            Toast.makeText(getApplication(), "Moved $count item(s) to Trash", Toast.LENGTH_SHORT).show()
            onComplete(count)
        }
    }

    fun renameFile(oldFile: File, newName: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = fileRepository.renameFile(oldFile, newName)
            result.onSuccess { newFile ->
                _searchResults.value = _searchResults.value.map {
                    if (it.path == oldFile.absolutePath) {
                        it.copy(name = newFile.name, path = newFile.absolutePath)
                    } else it
                }
                clearSelection()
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
        val paths = _selectedPaths.value.toList()
        if (paths.isEmpty()) return
        val currentPinned = pinnedPaths.value
        val allPinned = paths.all { ThemePreferences.isPathPinned(it, currentPinned) }
        viewModelScope.launch {
            themePreferences.setPinned(paths, pinned = !allPinned)
            clearSelection()
            val msg = if (allPinned) "Unpinned from Home" else "Pinned to Home"
            Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerExtractZip(zipFile: File, onPasswordRequired: (File) -> Unit) {
        viewModelScope.launch {
            val isEncrypted = zipRepository.isZipEncrypted(zipFile)
            if (isEncrypted) {
                onPasswordRequired(zipFile)
            } else {
                extractZipDirectly(zipFile, null)
            }
        }
    }

    fun extractZipDirectly(zipFile: File, password: String?) {
        val destDir = File(zipFile.parentFile ?: getApplication<Application>().cacheDir, zipFile.nameWithoutExtension)
        viewModelScope.launch {
            val result = zipRepository.extractAll(zipFile, destDir, password)
            result.onSuccess {
                Toast.makeText(getApplication(), "Extracted to ${destDir.name}", Toast.LENGTH_LONG).show()
                clearSelection()
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Extraction failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
