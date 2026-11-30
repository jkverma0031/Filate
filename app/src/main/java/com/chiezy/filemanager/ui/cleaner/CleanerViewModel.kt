package com.chiezy.filemanager.ui.cleaner

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.model.CleanerCategoryType
import com.chiezy.filemanager.data.model.CleanerItem
import com.chiezy.filemanager.data.model.CleanerScanResult
import com.chiezy.filemanager.data.model.DuplicateGroup
import com.chiezy.filemanager.data.repository.CleanerRepository
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class CleanerViewModel(application: Application) : AndroidViewModel(application) {

    private val cleanerRepository = CleanerRepository()

    private val _scanResult = MutableStateFlow(CleanerScanResult(isScanning = true))
    val scanResult: StateFlow<CleanerScanResult> = _scanResult.asStateFlow()

    private val _selectedFiles = MutableStateFlow<Set<File>>(emptySet())
    val selectedFiles: StateFlow<Set<File>> = _selectedFiles.asStateFlow()

    init {
        startScan()
    }

    fun startScan() {
        viewModelScope.launch {
            _scanResult.value = CleanerScanResult(isScanning = true)
            val result = cleanerRepository.performScan()
            _scanResult.value = result

            // Default selections: Junk files, Duplicate extra copies, Empty folders
            val initialSelected = mutableSetOf<File>()
            result.junkFiles.forEach { initialSelected.add(it.file) }
            result.duplicateGroups.forEach { group ->
                initialSelected.addAll(group.duplicates)
            }
            result.emptyFolders.forEach { initialSelected.add(it.file) }
            _selectedFiles.value = initialSelected
        }
    }

    fun toggleFileSelection(file: File) {
        val current = _selectedFiles.value.toMutableSet()
        if (current.contains(file)) {
            current.remove(file)
        } else {
            current.add(file)
        }
        _selectedFiles.value = current
    }

    fun toggleCategorySelection(type: CleanerCategoryType, selectAll: Boolean) {
        val current = _selectedFiles.value.toMutableSet()
        val result = _scanResult.value

        when (type) {
            CleanerCategoryType.JUNK -> {
                result.junkFiles.forEach {
                    if (selectAll) current.add(it.file) else current.remove(it.file)
                }
            }
            CleanerCategoryType.DUPLICATES -> {
                result.duplicateGroups.forEach { group ->
                    group.duplicates.forEach {
                        if (selectAll) current.add(it) else current.remove(it)
                    }
                }
            }
            CleanerCategoryType.LARGE_FILES -> {
                result.largeFiles.forEach {
                    if (selectAll) current.add(it.file) else current.remove(it.file)
                }
            }
            CleanerCategoryType.EMPTY_FOLDERS -> {
                result.emptyFolders.forEach {
                    if (selectAll) current.add(it.file) else current.remove(it.file)
                }
            }
        }
        _selectedFiles.value = current
    }

    val selectedBytesToClean: Long
        get() {
            val selected = _selectedFiles.value
            return selected.filter { it.isFile }.sumOf { it.length() }
        }

    val formattedSelectedBytes: String
        get() = FormatUtils.formatBytes(selectedBytesToClean)

    fun cleanSelected(onSuccess: (Long) -> Unit) {
        val files = _selectedFiles.value.toList()
        viewModelScope.launch {
            val bytesCleaned = cleanerRepository.cleanItems(files)
            Toast.makeText(
                getApplication(),
                "Cleaned ${FormatUtils.formatBytes(bytesCleaned)}",
                Toast.LENGTH_LONG
            ).show()
            onSuccess(bytesCleaned)
            startScan()
        }
    }
}
