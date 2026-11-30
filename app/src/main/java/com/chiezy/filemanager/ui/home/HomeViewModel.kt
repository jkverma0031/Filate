package com.chiezy.filemanager.ui.home

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.SecurityConfig
import com.chiezy.filemanager.data.datastore.SecurityPreferences
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.CategoryCount
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.model.StorageInfo
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import com.chiezy.filemanager.data.repository.MediaStoreRepository
import com.chiezy.filemanager.data.repository.StorageDevice
import com.chiezy.filemanager.data.repository.StorageRepository
import com.chiezy.filemanager.util.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HomeUiState(
    val isLoading: Boolean = true,
    val storageInfo: StorageInfo = StorageInfo(),
    val devices: List<StorageDevice> = emptyList(),
    val categoryCounts: Map<FileCategory, CategoryCount> = emptyMap(),
    val recentFiles: List<FileItem> = emptyList()
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val storageRepository = StorageRepository(application)
    private val mediaStoreRepository = MediaStoreRepository(application)
    private val themePreferences = ThemePreferences.getInstance(application)
    private val securityPreferences = SecurityPreferences.getInstance(application)

    val themeConfig: StateFlow<ThemeConfig> = themePreferences.themeConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeConfig())

    val securityConfig: StateFlow<SecurityConfig> = securityPreferences.securityConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecurityConfig())

    val pinnedItems: StateFlow<List<FileItem>> = themePreferences.pinnedPathsFlow
        .map { paths ->
            withContext(Dispatchers.IO) {
                paths.mapNotNull { path ->
                    val f = File(path)
                    if (f.exists()) FileItem.fromFile(f) else null
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun unpinItem(path: String) {
        viewModelScope.launch {
            themePreferences.unpin(path)
        }
    }

    fun clearAllPinned() {
        viewModelScope.launch {
            themePreferences.clearAllPinned()
        }
    }

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var lastLoadedAtMs: Long = 0L

    init {
        loadData()
    }

    fun loadData(forceRefresh: Boolean = false) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (!forceRefresh && _uiState.value.storageInfo.totalBytes > 0L && (now - lastLoadedAtMs) < 8_000L) {
            return
        }
        viewModelScope.launch {
            if (_uiState.value.storageInfo.totalBytes == 0L || forceRefresh) {
                _uiState.value = _uiState.value.copy(isLoading = true)
            }

            val (info, devices, categories, recent) = coroutineScope {
                val infoDeferred = async(Dispatchers.IO) { storageRepository.getInternalStorageInfo() }
                val devicesDeferred = async(Dispatchers.IO) { storageRepository.getStorageDevices() }
                val categoriesDeferred = async(Dispatchers.IO) { mediaStoreRepository.getCategoryCounts() }
                val recentDeferred = async(Dispatchers.IO) { mediaStoreRepository.getRecentFiles(6) }
                listOf(
                    infoDeferred.await(),
                    devicesDeferred.await(),
                    categoriesDeferred.await(),
                    recentDeferred.await()
                )
            }

            lastLoadedAtMs = android.os.SystemClock.elapsedRealtime()
            @Suppress("UNCHECKED_CAST")
            _uiState.value = HomeUiState(
                isLoading = false,
                storageInfo = info as StorageInfo,
                devices = devices as List<StorageDevice>,
                categoryCounts = categories as Map<FileCategory, CategoryCount>,
                recentFiles = recent as List<FileItem>
            )
        }
    }

    fun toggleTheme(isSystemDark: Boolean = false) {
        cycleTheme(isSystemDark)
    }

    fun cycleTheme(isSystemDark: Boolean = false) {
        viewModelScope.launch {
            val current = themeConfig.value.themeMode
            val next = when (current) {
                ThemeMode.LIGHT -> ThemeMode.DARK
                ThemeMode.DARK -> ThemeMode.SYSTEM
                ThemeMode.SYSTEM -> if (isSystemDark) ThemeMode.LIGHT else ThemeMode.DARK
            }
            themePreferences.updateThemeMode(next)
        }
    }

    fun getInternalStoragePath(): String {
        return Environment.getExternalStorageDirectory().absolutePath
    }

    fun getDownloadsPath(): String {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
    }
}
