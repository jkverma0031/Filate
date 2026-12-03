package com.chiezy.filemanager.ui.browser

import android.app.Application
import android.os.Environment
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.ClipboardMode
import com.chiezy.filemanager.data.model.ClipboardState
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.model.SortOrder
import com.chiezy.filemanager.data.model.SortType
import com.chiezy.filemanager.data.model.ZipArchiveInfo
import com.chiezy.filemanager.data.model.ZipEntryItem
import com.chiezy.filemanager.data.repository.FileRepository
import com.chiezy.filemanager.data.repository.ClipboardRepository
import com.chiezy.filemanager.data.repository.MediaStoreRepository
import com.chiezy.filemanager.data.repository.ZipRepository
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class BrowserUiState(
    val currentPath: String = "",
    val files: List<FileItem> = emptyList(),
    val isLoading: Boolean = true,
    val isGridView: Boolean = false,
    val sortOrder: SortOrder = SortOrder(type = SortType.NAME, ascending = true),
    val showHiddenFiles: Boolean = false,
    val errorMessage: String? = null,
    val isRestricted: Boolean = false,

    // Multi-Select
    val isSelectMode: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),

    // Clipboard (Copy / Move)
    val clipboardState: ClipboardState? = null,

    // Virtual ZIP Mode
    val isZipMode: Boolean = false,
    val zipFile: File? = null,
    val zipVirtualPath: String = "",
    val zipEntries: List<ZipEntryItem> = emptyList(),
    val zipArchiveInfo: ZipArchiveInfo? = null,
    val zipPasswordRequired: Boolean = false,

    // Category Mode
    val category: FileCategory? = null,
    val categoryFolderName: String? = null,
    val allCategoryFiles: List<FileItem> = emptyList()
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val fileRepository = FileRepository()
    private val zipRepository = ZipRepository()
    private val mediaStoreRepository = MediaStoreRepository(application)
    private val themePreferences = ThemePreferences.getInstance(application)

    private var rootBoundaryPath: String? = null

    fun setRootBoundary(path: String) {
        rootBoundaryPath = path.ifEmpty { null }
    }

    private val userOverriddenPathViewMode = mutableMapOf<String, Boolean>()

    private val _uiState = MutableStateFlow(
        BrowserUiState(
            isGridView = themePreferences.getViewMode("browser", defaultGrid = false),
            sortOrder = themePreferences.getSortOrder("browser")
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val pinnedPaths: StateFlow<Set<String>> = themePreferences.pinnedPathsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        viewModelScope.launch {
            themePreferences.showHiddenFilesFlow.collect { showHidden ->
                if (_uiState.value.showHiddenFiles != showHidden) {
                    _uiState.value = _uiState.value.copy(showHiddenFiles = showHidden)
                    if (_uiState.value.currentPath.isNotEmpty() && !_uiState.value.isZipMode && _uiState.value.category == null) {
                        loadDirectory(_uiState.value.currentPath)
                    }
                }
            }
        }
        viewModelScope.launch {
            ClipboardRepository.clipboardState.collect { clip ->
                _uiState.value = _uiState.value.copy(clipboardState = clip)
            }
        }
    }

    private fun determineViewModeForPath(path: String, items: List<FileItem>): Boolean {
        return userOverriddenPathViewMode[path]
            ?: themePreferences.getViewMode("path_${path.hashCode()}", defaultGrid = false)
    }

    private fun determineViewModeForZip(key: String, entries: List<ZipEntryItem>): Boolean {
        return userOverriddenPathViewMode[key]
            ?: themePreferences.getViewMode("path_${key.hashCode()}", defaultGrid = false)
    }

    private fun determineViewModeForCategory(cat: FileCategory, folderName: String?, defaultGrid: Boolean): Boolean {
        val key = "category::${cat.name}::$folderName"
        return userOverriddenPathViewMode[key]
            ?: themePreferences.getViewMode("path_${key.hashCode()}", defaultGrid = defaultGrid)
    }

    fun loadDirectory(path: String) {
        val targetPath = path.ifEmpty { Environment.getExternalStorageDirectory().absolutePath }

        // Exit zip mode and category mode if loading a real directory
        _uiState.value = _uiState.value.copy(
            isZipMode = false,
            zipFile = null,
            zipVirtualPath = "",
            zipEntries = emptyList(),
            zipArchiveInfo = null,
            category = null,
            categoryFolderName = null,
            allCategoryFiles = emptyList()
        )

        if (FileUtils.isRestrictedPath(targetPath)) {
            _uiState.value = _uiState.value.copy(
                currentPath = targetPath,
                files = emptyList(),
                isLoading = false,
                isRestricted = true,
                errorMessage = "Restricted by Android OS"
            )
            Toast.makeText(getApplication(), "Restricted by Android OS", Toast.LENGTH_SHORT).show()
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                currentPath = targetPath,
                isLoading = true,
                isRestricted = false,
                errorMessage = null,
                selectedPaths = emptySet(),
                isSelectMode = false
            )

            val dir = File(targetPath)
            val result = fileRepository.listFiles(
                directory = dir,
                showHidden = _uiState.value.showHiddenFiles,
                sortOrder = _uiState.value.sortOrder
            )

            result.onSuccess { list ->
                val gridMode = determineViewModeForPath(targetPath, list)
                _uiState.value = _uiState.value.copy(
                    files = list,
                    isGridView = gridMode,
                    isLoading = false
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    files = emptyList(),
                    isLoading = false,
                    errorMessage = err.localizedMessage
                )
            }
        }
    }

    // ──────────────── Category Mode (Photos, Videos, Audio, Docs, Archives) ────────────────

    fun loadCategory(cat: FileCategory) {
        viewModelScope.launch {
            val allFiles = mediaStoreRepository.getFilesForCategory(cat)

            if (cat == FileCategory.IMAGES) {
                val folderItems = withContext(Dispatchers.IO) {
                    val folderMap = allFiles.groupBy { File(it.path).parentFile?.name ?: "Storage" }
                    folderMap.map { (folderName, filesInFolder) ->
                        val sample = filesInFolder.first()
                        val parentDir = File(sample.path).parentFile?.absolutePath ?: ""
                        var firstPreview = filesInFolder.firstOrNull { it.path.isNotBlank() }?.path
                        if (firstPreview == null && parentDir.isNotBlank()) {
                            try {
                                firstPreview = File(parentDir).listFiles()
                                    ?.firstOrNull { FileUtils.isImage(it) && it.isFile && !FileUtils.isHiddenFile(it) }
                                    ?.absolutePath
                            } catch (_: Exception) {}
                        }
                        FileItem(
                            name = folderName,
                            path = parentDir,
                            size = filesInFolder.sumOf { it.size },
                            lastModified = filesInFolder.maxOfOrNull { it.lastModified } ?: 0L,
                            isDirectory = true,
                            mimeType = "resource/folder",
                            category = cat,
                            childCount = filesInFolder.size,
                            previewThumbnailPath = firstPreview
                        )
                    }.sortedBy { it.name }
                }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    category = cat,
                    categoryFolderName = null,
                    isZipMode = false,
                    isGridView = determineViewModeForCategory(FileCategory.IMAGES, null, defaultGrid = true),
                    currentPath = "",
                    files = folderItems,
                    allCategoryFiles = allFiles,
                    errorMessage = null,
                    selectedPaths = emptySet(),
                    isSelectMode = false
                )
            } else {
                val sortedDirectFiles = withContext(Dispatchers.Default) {
                    allFiles.sortedWith(
                        compareBy({ File(it.path).parentFile?.name?.lowercase() ?: "" }, { it.name.lowercase() })
                    )
                }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    category = cat,
                    categoryFolderName = null,
                    isZipMode = false,
                    isGridView = determineViewModeForCategory(cat, null, defaultGrid = (cat == FileCategory.VIDEOS)),
                    currentPath = "",
                    files = sortedDirectFiles,
                    allCategoryFiles = allFiles,
                    errorMessage = null,
                    selectedPaths = emptySet(),
                    isSelectMode = false
                )
            }
        }
    }

    fun refreshCategory(cat: FileCategory, currentFolder: String? = null) {
        viewModelScope.launch {
            val allFiles = mediaStoreRepository.getFilesForCategory(cat)
            if (currentFolder != null) {
                val isMedia = cat == FileCategory.IMAGES || cat == FileCategory.VIDEOS
                val filtered = allFiles.filter {
                    (File(it.path).parentFile?.name ?: "Storage") == currentFolder
                }
                _uiState.value = _uiState.value.copy(
                    allCategoryFiles = allFiles,
                    files = filtered,
                    categoryFolderName = currentFolder,
                    isGridView = determineViewModeForCategory(cat, currentFolder, defaultGrid = isMedia)
                )
            } else {
                loadCategory(cat)
            }
        }
    }

    fun openCategoryFolder(folderName: String) {
        val cat = _uiState.value.category ?: return
        val isMedia = cat == FileCategory.IMAGES || cat == FileCategory.VIDEOS
        val filtered = _uiState.value.allCategoryFiles.filter {
            (File(it.path).parentFile?.name ?: "Storage") == folderName
        }
        _uiState.value = _uiState.value.copy(
            categoryFolderName = folderName,
            files = filtered,
            isGridView = determineViewModeForCategory(cat, folderName, defaultGrid = isMedia)
        )
    }

    fun navigateUpCategory(): Boolean {
        if (_uiState.value.category == null) return false
        if (_uiState.value.category == FileCategory.IMAGES && _uiState.value.categoryFolderName != null) {
            val folderMap = _uiState.value.allCategoryFiles.groupBy { File(it.path).parentFile?.name ?: "Storage" }
            val folderItems = folderMap.map { (folderName, filesInFolder) ->
                val sample = filesInFolder.first()
                val parentDir = File(sample.path).parentFile?.absolutePath ?: ""
                val firstPreview = filesInFolder.firstOrNull { FileUtils.isImage(File(it.path)) && it.size > 0 }?.path
                FileItem(
                    name = folderName,
                    path = parentDir,
                    size = filesInFolder.sumOf { it.size },
                    lastModified = filesInFolder.maxOfOrNull { it.lastModified } ?: 0L,
                    isDirectory = true,
                    mimeType = "resource/folder",
                    category = FileCategory.IMAGES,
                    childCount = filesInFolder.size,
                    previewThumbnailPath = firstPreview
                )
            }.sortedBy { it.name }

            _uiState.value = _uiState.value.copy(
                categoryFolderName = null,
                files = folderItems,
                isGridView = determineViewModeForCategory(FileCategory.IMAGES, null, defaultGrid = true)
            )
            return true
        }
        return false
    }

    // ──────────────── Virtual ZIP Mode ────────────────

    fun openZipArchive(zipFile: File, virtualPath: String = "", password: String? = null) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                isZipMode = true,
                category = null,
                categoryFolderName = null,
                zipFile = zipFile,
                zipVirtualPath = virtualPath,
                errorMessage = null,
                selectedPaths = emptySet(),
                isSelectMode = false
            )

            val archiveInfoResult = zipRepository.getArchiveInfo(zipFile, password)
            val entriesResult = zipRepository.listVirtualDirectory(zipFile, virtualPath, password)

            if (entriesResult.isSuccess) {
                val entries = entriesResult.getOrDefault(emptyList())
                val zipKey = "${zipFile.absolutePath}::$virtualPath"
                val gridMode = determineViewModeForZip(zipKey, entries)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    zipArchiveInfo = archiveInfoResult.getOrNull(),
                    zipEntries = entries,
                    isGridView = gridMode,
                    zipPasswordRequired = false
                )
            } else {
                val err = entriesResult.exceptionOrNull()
                val isEncrypted = archiveInfoResult.getOrNull()?.isEncrypted == true ||
                        err?.message?.contains("password", ignoreCase = true) == true

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    zipPasswordRequired = isEncrypted,
                    errorMessage = if (isEncrypted) "Password required" else err?.localizedMessage
                )
            }
        }
    }

    fun navigateUpZip(): Boolean {
        if (!_uiState.value.isZipMode) return false
        val currentVirtual = _uiState.value.zipVirtualPath.trimEnd('/')
        return if (currentVirtual.isEmpty()) {
            val activeCategory = _uiState.value.category
            if (activeCategory != null) {
                _uiState.value = _uiState.value.copy(
                    isZipMode = false,
                    zipFile = null,
                    zipVirtualPath = "",
                    zipEntries = emptyList(),
                    zipArchiveInfo = null
                )
                refreshCategory(activeCategory, _uiState.value.categoryFolderName)
                true
            } else {
                _uiState.value = _uiState.value.copy(
                    isZipMode = false,
                    zipFile = null,
                    zipVirtualPath = "",
                    zipEntries = emptyList(),
                    zipArchiveInfo = null
                )
                false
            }
        } else {
            val parentVirtual = currentVirtual.substringBeforeLast('/', "")
            openZipArchive(_uiState.value.zipFile!!, parentVirtual)
            true
        }
    }

    fun extractAllZip(destination: File, password: String? = null) {
        val zip = _uiState.value.zipFile ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = zipRepository.extractAll(zip, destination, password)
            result.onSuccess {
                Toast.makeText(getApplication(), "Extracted to ${destination.name}", Toast.LENGTH_SHORT).show()
                loadDirectory(destination.absolutePath)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = err.localizedMessage)
                Toast.makeText(getApplication(), "Extraction failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun extractSelectedZipEntries(selectedEntryPaths: List<String>, destination: File, password: String? = null) {
        val zip = _uiState.value.zipFile ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = zipRepository.extractEntries(zip, selectedEntryPaths, destination, password)
            result.onSuccess {
                Toast.makeText(getApplication(), "Extracted ${selectedEntryPaths.size} items", Toast.LENGTH_SHORT).show()
                loadDirectory(destination.absolutePath)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = err.localizedMessage)
                Toast.makeText(getApplication(), "Extraction failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    suspend fun isZipEncrypted(zipFile: File): Boolean {
        return zipRepository.isZipEncrypted(zipFile)
    }

    fun triggerExtractZip(
        zipFile: File,
        destinationDir: File? = null,
        onPasswordRequired: (File) -> Unit,
        onExtracted: (File) -> Unit = {}
    ) {
        viewModelScope.launch {
            val isEncrypted = zipRepository.isZipEncrypted(zipFile)
            if (isEncrypted) {
                onPasswordRequired(zipFile)
            } else {
                extractZipFile(zipFile, destinationDir, password = null, onExtracted = onExtracted)
            }
        }
    }

    fun extractZipFile(
        zipFile: File,
        destinationDir: File? = null,
        password: String? = null,
        onExtracted: (File) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val targetDir = destinationDir ?: File(zipFile.parentFile ?: Environment.getExternalStorageDirectory(), zipFile.nameWithoutExtension)
            val result = zipRepository.extractAll(zipFile, targetDir, password)
            result.onSuccess {
                _uiState.value = _uiState.value.copy(isLoading = false)
                if (_uiState.value.category != null) {
                    refreshCategory(_uiState.value.category!!, _uiState.value.categoryFolderName)
                } else if (_uiState.value.currentPath.isNotEmpty() && !_uiState.value.isZipMode) {
                    loadDirectory(_uiState.value.currentPath)
                }
                onExtracted(targetDir)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = err.localizedMessage)
                Toast.makeText(getApplication(), "Extraction failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ──────────────── Multi-Selection ────────────────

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
        val allPaths = if (_uiState.value.isZipMode) {
            _uiState.value.zipEntries.map { it.entryPath }.toSet()
        } else {
            _uiState.value.files.map { it.path }.toSet()
        }
        _uiState.value = _uiState.value.copy(
            selectedPaths = allPaths,
            isSelectMode = true
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedPaths = emptySet(),
            isSelectMode = false
        )
    }

    // ──────────────── Clipboard & File Operations ────────────────

    fun startCopy() {
        val selectedFiles = _uiState.value.selectedPaths.map { File(it) }
        ClipboardRepository.copy(selectedFiles)
        clearSelection()
        // Open Storage window (root of internal storage) for paste navigation
        val rootStorage = Environment.getExternalStorageDirectory().absolutePath
        loadDirectory(rootStorage)
        Toast.makeText(getApplication(), "Copied ${selectedFiles.size} items. Select destination in Storage and tap Paste Here.", Toast.LENGTH_SHORT).show()
    }

    fun startMove() {
        val selectedFiles = _uiState.value.selectedPaths.map { File(it) }
        ClipboardRepository.move(selectedFiles)
        clearSelection()
        // Open Storage window (root of internal storage) for paste navigation
        val rootStorage = Environment.getExternalStorageDirectory().absolutePath
        loadDirectory(rootStorage)
        Toast.makeText(getApplication(), "Moved ${selectedFiles.size} items. Select destination in Storage and tap Paste Here.", Toast.LENGTH_SHORT).show()
    }

    fun cancelClipboard() {
        ClipboardRepository.clear()
    }

    fun executePaste() {
        val clipboard = ClipboardRepository.current ?: _uiState.value.clipboardState ?: return
        val destination = File(_uiState.value.currentPath)
        if (!destination.exists() || !destination.isDirectory) {
            Toast.makeText(getApplication(), "Please navigate to a valid storage folder first.", Toast.LENGTH_SHORT).show()
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = if (clipboard.mode == ClipboardMode.COPY) {
                fileRepository.copyFiles(clipboard.items, destination)
            } else {
                fileRepository.moveFiles(clipboard.items, destination)
            }

            result.onSuccess { count ->
                Toast.makeText(getApplication(), "Completed $count files", Toast.LENGTH_SHORT).show()
                ClipboardRepository.clear()
                loadDirectory(_uiState.value.currentPath)
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Operation failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                loadDirectory(_uiState.value.currentPath)
            }
        }
    }

    fun deleteSelectedFiles(onComplete: () -> Unit = {}) {
        val filesToDelete = _uiState.value.selectedPaths.map { File(it) }
        viewModelScope.launch {
            val result = fileRepository.deleteFiles(filesToDelete)
            result.onSuccess {
                Toast.makeText(getApplication(), "Deleted ${filesToDelete.size} items", Toast.LENGTH_SHORT).show()
                clearSelection()
                if (_uiState.value.category != null) {
                    refreshCategory(_uiState.value.category!!, _uiState.value.categoryFolderName)
                } else {
                    loadDirectory(_uiState.value.currentPath)
                }
                onComplete()
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Failed to delete: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteSelected(onComplete: () -> Unit = {}) = deleteSelectedFiles(onComplete)

    fun moveSelectedToTrash(onComplete: () -> Unit = {}) {
        val bin = com.chiezy.filemanager.data.repository.RecycleBinRepository(getApplication())
        val paths = _uiState.value.selectedPaths.toList()
        viewModelScope.launch {
            var count = 0
            paths.forEach { p ->
                val res = bin.moveToTrash(File(p))
                if (res.isSuccess) count++
            }
            clearSelection()
            if (_uiState.value.category != null) {
                refreshCategory(_uiState.value.category!!, _uiState.value.categoryFolderName)
            } else {
                loadDirectory(_uiState.value.currentPath)
            }
            Toast.makeText(getApplication(), "Moved $count item(s) to Recently Deleted", Toast.LENGTH_SHORT).show()
            onComplete()
        }
    }

    fun renameFile(file: File, newName: String) {
        viewModelScope.launch {
            val result = fileRepository.renameFile(file, newName)
            result.onSuccess { renamed ->
                Toast.makeText(getApplication(), "Renamed to ${renamed.name}", Toast.LENGTH_SHORT).show()
                clearSelection()
                if (_uiState.value.category != null) {
                    refreshCategory(_uiState.value.category!!, _uiState.value.categoryFolderName)
                } else {
                    loadDirectory(_uiState.value.currentPath)
                }
            }.onFailure { err ->
                Toast.makeText(getApplication(), err.localizedMessage ?: "Rename failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun compressSelectedToZip(zipName: String, destinationDir: File? = null, password: String? = null) {
        val files = _uiState.value.selectedPaths.map { File(it) }
        compressFiles(files, zipName, destinationDir, password)
    }

    fun compressFiles(files: List<File>, zipName: String, destinationDir: File? = null, password: String? = null) {
        val targetFolder = destinationDir ?: File(_uiState.value.currentPath.ifEmpty { Environment.getExternalStorageDirectory().absolutePath })
        val finalName = if (zipName.endsWith(".zip", ignoreCase = true)) zipName else "$zipName.zip"
        val destination = File(targetFolder, finalName)
        viewModelScope.launch {
            val result = zipRepository.compressFiles(files, destination, password = password?.takeIf { it.isNotEmpty() })
            result.onSuccess {
                Toast.makeText(getApplication(), "ZIP created: ${destination.name}", Toast.LENGTH_SHORT).show()
                clearSelection()
                if (_uiState.value.category != null) {
                    refreshCategory(_uiState.value.category!!, _uiState.value.categoryFolderName)
                } else if (_uiState.value.currentPath.isNotEmpty()) {
                    loadDirectory(_uiState.value.currentPath)
                }
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Compression failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    suspend fun getProperties(file: File): Map<String, String> {
        return fileRepository.getProperties(file)
    }

    // ──────────────── Standard Controls ────────────────

    fun toggleViewMode() {
        val newMode = !_uiState.value.isGridView
        val key = when {
            _uiState.value.isZipMode -> "${_uiState.value.zipFile?.absolutePath}::${_uiState.value.zipVirtualPath}"
            _uiState.value.category != null -> "category::${_uiState.value.category?.name}::${_uiState.value.categoryFolderName}"
            else -> _uiState.value.currentPath
        }
        userOverriddenPathViewMode[key] = newMode
        themePreferences.setViewMode("path_${key.hashCode()}", newMode)
        themePreferences.setViewMode("browser", newMode)
        _uiState.value = _uiState.value.copy(isGridView = newMode)
    }

    fun updateSortOrder(order: SortOrder) {
        themePreferences.setSortOrder("browser", order)
        _uiState.value = _uiState.value.copy(sortOrder = order)
        if (_uiState.value.category != null) {
            refreshCategory(_uiState.value.category!!, _uiState.value.categoryFolderName)
        } else {
            loadDirectory(_uiState.value.currentPath)
        }
    }

    fun createFolder(name: String) {
        if (name.isBlank() || _uiState.value.currentPath.isEmpty()) return
        viewModelScope.launch {
            val parent = File(_uiState.value.currentPath)
            val result = fileRepository.createNewFolder(parent, name.trim())
            result.onSuccess {
                Toast.makeText(getApplication(), "Folder created: $name", Toast.LENGTH_SHORT).show()
                loadDirectory(_uiState.value.currentPath)
            }.onFailure { err ->
                Toast.makeText(getApplication(), err.localizedMessage ?: "Failed to create folder", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun createTextFile(name: String, content: String = "") {
        if (name.isBlank() || _uiState.value.currentPath.isEmpty()) return
        val finalName = if (!name.contains('.')) "$name.txt" else name
        viewModelScope.launch {
            val parent = File(_uiState.value.currentPath)
            val result = fileRepository.createNewFile(parent, finalName.trim(), content)
            result.onSuccess { created ->
                Toast.makeText(getApplication(), "File created: ${created.name}", Toast.LENGTH_SHORT).show()
                loadDirectory(_uiState.value.currentPath)
            }.onFailure { err ->
                Toast.makeText(getApplication(), err.localizedMessage ?: "Failed to create file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun canNavigateUp(): Boolean {
        if (_uiState.value.isZipMode) return true
        if (_uiState.value.category != null) {
            return _uiState.value.categoryFolderName != null
        }
        val current = File(_uiState.value.currentPath)
        // If we entered at a specific root (like Downloads), stop when reaching that root
        if (!rootBoundaryPath.isNullOrEmpty() && current.absolutePath == rootBoundaryPath) {
            return false
        }
        val parent = current.parentFile ?: return false
        val root = Environment.getExternalStorageDirectory()
        if (current.absolutePath == root.absolutePath) return false
        if (parent.absolutePath == "/storage" || parent.absolutePath == "/") return false
        return parent.exists() && parent.canRead()
    }

    fun getParentPath(): String? {
        val current = File(_uiState.value.currentPath)
        return current.parent
    }

    fun togglePin(path: String) {
        viewModelScope.launch {
            themePreferences.togglePin(path)
            Toast.makeText(getApplication(), "Updated pinned items", Toast.LENGTH_SHORT).show()
        }
    }

    fun togglePinSelected() {
        val paths = _uiState.value.selectedPaths.toList()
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
}
