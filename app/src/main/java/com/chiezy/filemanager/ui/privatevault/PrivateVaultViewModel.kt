package com.chiezy.filemanager.ui.privatevault

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.SecurityConfig
import com.chiezy.filemanager.data.datastore.SecurityPreferences
import com.chiezy.filemanager.data.datastore.VaultLockType
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.model.SortOrder
import com.chiezy.filemanager.data.model.SortType
import com.chiezy.filemanager.data.repository.VaultItem
import com.chiezy.filemanager.data.repository.VaultRepository
import com.chiezy.filemanager.util.HashUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class SetupPhase {
    CHOOSE_LOCK_TYPE,
    ENTER_PIN,
    CONFIRM_PIN,
    DRAW_PATTERN,
    CONFIRM_PATTERN,
    SECURITY_QUESTION,
    ASK_BIOMETRIC
}

enum class ResetPhase {
    ENTER_ANSWER,
    CHOOSE_NEW_LOCK_TYPE,
    SET_NEW_PIN,
    CONFIRM_NEW_PIN,
    SET_NEW_PATTERN,
    CONFIRM_NEW_PATTERN
}

enum class VaultSortOption(val displayName: String) {
    NAME_ASC("Name (A to Z)"),
    NAME_DESC("Name (Z to A)"),
    DATE_DESC("Date (Newest first)"),
    DATE_ASC("Date (Oldest first)"),
    SIZE_DESC("Size (Largest first)"),
    SIZE_ASC("Size (Smallest first)"),
    TYPE("File Type")
}

data class PrivateVaultUiState(
    val isUnlocked: Boolean = false,
    val isFirstTimeSetup: Boolean = false,
    val setupPhase: SetupPhase = SetupPhase.CHOOSE_LOCK_TYPE,
    val vaultItems: List<VaultItem> = emptyList(),
    val fileItems: List<FileItem> = emptyList(),
    val currentPath: String = "",
    val isGridView: Boolean = false,
    val sortOrder: SortOrder = SortOrder(SortType.NAME, true),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val isSelectMode: Boolean = false,

    // PIN flow
    val enteredPin: String = "",
    val setupPinFirst: String = "",

    // Pattern flow
    val setupPatternFirst: String = "",
    val patternError: Boolean = false,

    val errorMessage: String? = null,

    // Chosen lock type during setup or reset
    val tempLockType: VaultLockType = VaultLockType.PIN,

    // Reset flow
    val isResetActive: Boolean = false,
    val resetPhase: ResetPhase = ResetPhase.ENTER_ANSWER,
    val resetNewPinFirst: String = "",
    val resetNewPatternFirst: String = "",

    // Inside vault dialogs
    val showChangeQuestionDialog: Boolean = false,
    val showChangeLockDialog: Boolean = false
)

class PrivateVaultViewModel(application: Application) : AndroidViewModel(application) {

    private val vaultRepository = VaultRepository(application)
    private val securityPreferences = SecurityPreferences.getInstance(application)

    val securityConfig: StateFlow<SecurityConfig> = securityPreferences.securityConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecurityConfig())

    private val vaultThemePrefs = com.chiezy.filemanager.data.datastore.ThemePreferences.getInstance(application)
    private val _uiState = MutableStateFlow(
        PrivateVaultUiState(
            isGridView = vaultThemePrefs.getViewMode("vault", defaultGrid = false),
            sortOrder = vaultThemePrefs.getSortOrder("vault")
        )
    )
    val uiState: StateFlow<PrivateVaultUiState> = _uiState.asStateFlow()

    val defaultQuestions = listOf(
        "What was your childhood nickname?",
        "What is your mother's maiden name?",
        "What was the name of your first pet?",
        "What city were you born in?",
        "What is your favorite book or movie?"
    )

    init {
        viewModelScope.launch {
            securityPreferences.securityConfigFlow.collect { config ->
                val isFirstTime = !config.isVaultConfigured
                _uiState.value = _uiState.value.copy(
                    isFirstTimeSetup = isFirstTime,
                    setupPhase = if (isFirstTime) SetupPhase.CHOOSE_LOCK_TYPE else _uiState.value.setupPhase
                )
            }
        }
    }

    // ── First-Time Setup Selection ──
    fun selectSetupLockType(type: VaultLockType) {
        _uiState.value = _uiState.value.copy(
            tempLockType = type,
            setupPhase = if (type == VaultLockType.PIN) SetupPhase.ENTER_PIN else SetupPhase.DRAW_PATTERN,
            enteredPin = "",
            setupPinFirst = "",
            setupPatternFirst = "",
            errorMessage = null
        )
    }

    // ── PIN Entry & Handling ──
    fun addPinDigit(digit: String) {
        val current = _uiState.value.enteredPin
        if (current.length < 4) {
            val updated = current + digit
            _uiState.value = _uiState.value.copy(enteredPin = updated, errorMessage = null)
            if (updated.length == 4) {
                if (_uiState.value.isResetActive) {
                    handleResetPin(updated)
                } else if (_uiState.value.isFirstTimeSetup) {
                    handleFirstTimePin(updated)
                } else {
                    verifyPrivatePin(updated)
                }
            }
        }
    }

    fun removeLastPinDigit() {
        if (_uiState.value.enteredPin.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                enteredPin = _uiState.value.enteredPin.dropLast(1),
                errorMessage = null
            )
        }
    }

    private fun handleFirstTimePin(pin: String) {
        when (_uiState.value.setupPhase) {
            SetupPhase.ENTER_PIN -> {
                _uiState.value = _uiState.value.copy(
                    setupPinFirst = pin,
                    enteredPin = "",
                    setupPhase = SetupPhase.CONFIRM_PIN,
                    errorMessage = null
                )
            }
            SetupPhase.CONFIRM_PIN -> {
                if (pin == _uiState.value.setupPinFirst) {
                    _uiState.value = _uiState.value.copy(
                        enteredPin = "",
                        setupPhase = SetupPhase.SECURITY_QUESTION,
                        errorMessage = null
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        setupPinFirst = "",
                        enteredPin = "",
                        setupPhase = SetupPhase.ENTER_PIN,
                        errorMessage = "PINs did not match. Please start over."
                    )
                }
            }
            else -> {}
        }
    }

    // ── Pattern Entry & Handling ──
    fun handlePatternDrawn(pattern: String) {
        if (pattern.length < 4) {
            _uiState.value = _uiState.value.copy(
                patternError = true,
                errorMessage = "Connect at least 4 dots"
            )
            return
        }

        if (_uiState.value.isResetActive) {
            handleResetPattern(pattern)
        } else if (_uiState.value.isFirstTimeSetup) {
            handleFirstTimePattern(pattern)
        } else {
            verifyPrivatePattern(pattern)
        }
    }

    private fun handleFirstTimePattern(pattern: String) {
        when (_uiState.value.setupPhase) {
            SetupPhase.DRAW_PATTERN -> {
                _uiState.value = _uiState.value.copy(
                    setupPatternFirst = pattern,
                    setupPhase = SetupPhase.CONFIRM_PATTERN,
                    patternError = false,
                    errorMessage = null
                )
            }
            SetupPhase.CONFIRM_PATTERN -> {
                if (pattern == _uiState.value.setupPatternFirst) {
                    _uiState.value = _uiState.value.copy(
                        setupPhase = SetupPhase.SECURITY_QUESTION,
                        patternError = false,
                        errorMessage = null
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        setupPatternFirst = "",
                        setupPhase = SetupPhase.DRAW_PATTERN,
                        patternError = true,
                        errorMessage = "Patterns did not match. Please try again."
                    )
                }
            }
            else -> {}
        }
    }

    // ── Security Question Step in First-Time Setup ──
    fun completeSetupWithQuestion(question: String, answer: String, isBiometricSupported: Boolean) {
        if (question.isBlank() || answer.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Please choose a question and provide an answer")
            return
        }

        viewModelScope.launch {
            val answerHash = HashUtils.hashPin(answer.trim().lowercase())
            securityPreferences.setPrivateSecurityQuestion(question.trim(), answerHash)

            if (_uiState.value.tempLockType == VaultLockType.PIN) {
                val pinHash = HashUtils.hashPin(_uiState.value.setupPinFirst)
                securityPreferences.setPrivatePinHash(pinHash)
            } else {
                val patternHash = HashUtils.hashPin(_uiState.value.setupPatternFirst)
                securityPreferences.setPrivatePatternHash(patternHash)
            }

            if (isBiometricSupported) {
                _uiState.value = _uiState.value.copy(setupPhase = SetupPhase.ASK_BIOMETRIC, errorMessage = null)
            } else {
                finishFirstTimeSetup()
            }
        }
    }

    fun completeBiometricSetup(enableBiometric: Boolean) {
        viewModelScope.launch {
            securityPreferences.setPrivateBiometricEnabled(enableBiometric)
            finishFirstTimeSetup()
        }
    }

    private fun finishFirstTimeSetup() {
        _uiState.value = _uiState.value.copy(
            isUnlocked = true,
            isFirstTimeSetup = false,
            enteredPin = "",
            setupPinFirst = "",
            setupPatternFirst = "",
            setupPhase = SetupPhase.CHOOSE_LOCK_TYPE,
            errorMessage = null
        )
        loadVaultItems()
        Toast.makeText(getApplication(), "Private Vault configured securely!", Toast.LENGTH_SHORT).show()
    }

    // ── Normal Unlock Verifications ──
    fun verifyCurrentLock(input: String): Boolean {
        val lockType = securityConfig.value.privateVaultLockType
        val hash = HashUtils.hashPin(input)
        return if (lockType == VaultLockType.PIN) {
            val expected = securityConfig.value.privateStoragePinHash
            expected.isNotEmpty() && hash == expected
        } else {
            val expected = securityConfig.value.privatePatternHash
            expected.isNotEmpty() && hash == expected
        }
    }

    private fun verifyPrivatePin(pin: String) {
        val hash = HashUtils.hashPin(pin)
        val expected = securityConfig.value.privateStoragePinHash
        if (expected.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                isFirstTimeSetup = true,
                setupPhase = SetupPhase.CHOOSE_LOCK_TYPE,
                enteredPin = "",
                errorMessage = null
            )
            return
        }
        if (hash == expected) {
            _uiState.value = _uiState.value.copy(
                isUnlocked = true,
                enteredPin = "",
                errorMessage = null
            )
            loadVaultItems()
        } else {
            _uiState.value = _uiState.value.copy(
                enteredPin = "",
                errorMessage = "Incorrect PIN"
            )
        }
    }

    private fun verifyPrivatePattern(pattern: String) {
        val hash = HashUtils.hashPin(pattern)
        val expected = securityConfig.value.privatePatternHash
        if (expected.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                isFirstTimeSetup = true,
                setupPhase = SetupPhase.CHOOSE_LOCK_TYPE,
                errorMessage = null
            )
            return
        }
        if (hash == expected) {
            _uiState.value = _uiState.value.copy(
                isUnlocked = true,
                patternError = false,
                errorMessage = null
            )
            loadVaultItems()
        } else {
            _uiState.value = _uiState.value.copy(
                patternError = true,
                errorMessage = "Incorrect pattern"
            )
        }
    }

    // ── Forgot Password & Reset Flow ──
    fun startResetFlow() {
        val question = securityConfig.value.privateSecurityQuestion
        if (question.isEmpty()) {
            Toast.makeText(getApplication(), "No security question set. Cannot recover without security question.", Toast.LENGTH_LONG).show()
            return
        }
        _uiState.value = _uiState.value.copy(
            isResetActive = true,
            resetPhase = ResetPhase.ENTER_ANSWER,
            enteredPin = "",
            resetNewPinFirst = "",
            resetNewPatternFirst = "",
            errorMessage = null
        )
    }

    fun cancelResetFlow() {
        _uiState.value = _uiState.value.copy(
            isResetActive = false,
            resetPhase = ResetPhase.ENTER_ANSWER,
            enteredPin = "",
            resetNewPinFirst = "",
            resetNewPatternFirst = "",
            errorMessage = null
        )
    }

    fun verifyResetAnswer(answer: String): Boolean {
        val expectedHash = securityConfig.value.privateSecurityAnswerHash
        val actualHash = HashUtils.hashPin(answer.trim().lowercase())
        return if (actualHash == expectedHash) {
            _uiState.value = _uiState.value.copy(
                resetPhase = ResetPhase.CHOOSE_NEW_LOCK_TYPE,
                enteredPin = "",
                errorMessage = null
            )
            true
        } else {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Incorrect answer. If you forget both your lock and recovery answer, the vault cannot be unlocked."
            )
            false
        }
    }

    fun selectResetLockType(type: VaultLockType) {
        _uiState.value = _uiState.value.copy(
            tempLockType = type,
            resetPhase = if (type == VaultLockType.PIN) ResetPhase.SET_NEW_PIN else ResetPhase.SET_NEW_PATTERN,
            enteredPin = "",
            resetNewPinFirst = "",
            resetNewPatternFirst = "",
            errorMessage = null
        )
    }

    private fun handleResetPin(pin: String) {
        when (_uiState.value.resetPhase) {
            ResetPhase.SET_NEW_PIN -> {
                _uiState.value = _uiState.value.copy(
                    resetNewPinFirst = pin,
                    enteredPin = "",
                    resetPhase = ResetPhase.CONFIRM_NEW_PIN,
                    errorMessage = null
                )
            }
            ResetPhase.CONFIRM_NEW_PIN -> {
                if (pin == _uiState.value.resetNewPinFirst) {
                    viewModelScope.launch {
                        val newHash = HashUtils.hashPin(pin)
                        securityPreferences.setPrivatePinHash(newHash)
                        _uiState.value = _uiState.value.copy(
                            isResetActive = false,
                            isUnlocked = true,
                            enteredPin = "",
                            resetNewPinFirst = "",
                            errorMessage = null
                        )
                        loadVaultItems()
                        Toast.makeText(getApplication(), "PIN reset successfully!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        resetNewPinFirst = "",
                        enteredPin = "",
                        resetPhase = ResetPhase.SET_NEW_PIN,
                        errorMessage = "PINs did not match. Please enter new PIN again."
                    )
                }
            }
            else -> {}
        }
    }

    private fun handleResetPattern(pattern: String) {
        when (_uiState.value.resetPhase) {
            ResetPhase.SET_NEW_PATTERN -> {
                _uiState.value = _uiState.value.copy(
                    resetNewPatternFirst = pattern,
                    resetPhase = ResetPhase.CONFIRM_NEW_PATTERN,
                    patternError = false,
                    errorMessage = null
                )
            }
            ResetPhase.CONFIRM_NEW_PATTERN -> {
                if (pattern == _uiState.value.resetNewPatternFirst) {
                    viewModelScope.launch {
                        val newHash = HashUtils.hashPin(pattern)
                        securityPreferences.setPrivatePatternHash(newHash)
                        _uiState.value = _uiState.value.copy(
                            isResetActive = false,
                            isUnlocked = true,
                            resetNewPatternFirst = "",
                            errorMessage = null
                        )
                        loadVaultItems()
                        Toast.makeText(getApplication(), "Pattern reset successfully!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        resetNewPatternFirst = "",
                        resetPhase = ResetPhase.SET_NEW_PATTERN,
                        patternError = true,
                        errorMessage = "Patterns did not match. Please try again."
                    )
                }
            }
            else -> {}
        }
    }

    // ── In-Vault Settings Actions ──
    fun updateSecurityQuestion(newQuestion: String, newAnswer: String) {
        if (newQuestion.isBlank() || newAnswer.isBlank()) return
        viewModelScope.launch {
            val answerHash = HashUtils.hashPin(newAnswer.trim().lowercase())
            securityPreferences.setPrivateSecurityQuestion(newQuestion.trim(), answerHash)
            _uiState.value = _uiState.value.copy(showChangeQuestionDialog = false)
            Toast.makeText(getApplication(), "Security question updated!", Toast.LENGTH_SHORT).show()
        }
    }

    fun updateVaultLockType(newType: VaultLockType) {
        viewModelScope.launch {
            securityPreferences.setPrivateLockType(newType)
            Toast.makeText(getApplication(), "Lock type set to ${newType.displayName}", Toast.LENGTH_SHORT).show()
        }
    }

    fun updateVaultPin(oldPin: String, newPin: String) {
        val oldHash = HashUtils.hashPin(oldPin)
        if (oldHash != securityConfig.value.privateStoragePinHash) {
            Toast.makeText(getApplication(), "Current PIN is incorrect", Toast.LENGTH_SHORT).show()
            return
        }
        viewModelScope.launch {
            val newHash = HashUtils.hashPin(newPin)
            securityPreferences.setPrivatePinHash(newHash)
            _uiState.value = _uiState.value.copy(showChangeLockDialog = false)
            Toast.makeText(getApplication(), "PIN changed successfully!", Toast.LENGTH_SHORT).show()
        }
    }

    fun updateVaultPattern(oldPattern: String, newPattern: String) {
        val oldHash = HashUtils.hashPin(oldPattern)
        if (oldHash != securityConfig.value.privatePatternHash) {
            Toast.makeText(getApplication(), "Current pattern is incorrect", Toast.LENGTH_SHORT).show()
            return
        }
        viewModelScope.launch {
            val newHash = HashUtils.hashPin(newPattern)
            securityPreferences.setPrivatePatternHash(newHash)
            _uiState.value = _uiState.value.copy(showChangeLockDialog = false)
            Toast.makeText(getApplication(), "Pattern changed successfully!", Toast.LENGTH_SHORT).show()
        }
    }

    fun setShowChangeQuestionDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showChangeQuestionDialog = show)
    }

    fun setShowChangeLockDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showChangeLockDialog = show)
    }

    fun unlockWithBiometric() {
        _uiState.value = _uiState.value.copy(
            isUnlocked = true,
            enteredPin = "",
            errorMessage = null
        )
        loadVaultItems()
    }

    var isViewingMedia = false

    fun loadVaultItems(targetDir: File? = null) {
        viewModelScope.launch {
            val root = vaultRepository.getVaultRootDir()
            val dir = targetDir ?: if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else root
            val activeDir = if (dir.exists()) dir else root
            val allItems = vaultRepository.listVaultItems(activeDir)

            val sorted = sortItems(allItems, _uiState.value.sortOrder)
            val filtered = if (_uiState.value.searchQuery.isNotBlank()) {
                sorted.filter { it.name.contains(_uiState.value.searchQuery, ignoreCase = true) }
            } else sorted

            _uiState.value = _uiState.value.copy(
                currentPath = activeDir.absolutePath,
                fileItems = filtered,
                vaultItems = allItems.map {
                    VaultItem(
                        id = it.path.hashCode().toString(),
                        originalName = it.name,
                        originalPath = it.path,
                        mimeType = it.mimeType,
                        size = it.size,
                        dateHidden = it.lastModified,
                        encryptedFileName = it.name
                    )
                }
            )
        }
    }

    private fun sortItems(items: List<FileItem>, sortOrder: SortOrder): List<FileItem> {
        val (dirs, files) = items.partition { it.isDirectory }
        val sortedDirs = when (sortOrder.type) {
            SortType.NAME -> if (sortOrder.ascending) dirs.sortedBy { it.name.lowercase() } else dirs.sortedByDescending { it.name.lowercase() }
            SortType.DATE -> if (sortOrder.ascending) dirs.sortedBy { it.lastModified } else dirs.sortedByDescending { it.lastModified }
            SortType.SIZE -> if (sortOrder.ascending) dirs.sortedBy { it.size } else dirs.sortedByDescending { it.size }
            SortType.TYPE -> if (sortOrder.ascending) dirs.sortedBy { it.name.lowercase() } else dirs.sortedByDescending { it.name.lowercase() }
        }
        val sortedFiles = when (sortOrder.type) {
            SortType.NAME -> if (sortOrder.ascending) files.sortedBy { it.name.lowercase() } else files.sortedByDescending { it.name.lowercase() }
            SortType.DATE -> if (sortOrder.ascending) files.sortedBy { it.lastModified } else files.sortedByDescending { it.lastModified }
            SortType.SIZE -> if (sortOrder.ascending) files.sortedBy { it.size } else files.sortedByDescending { it.size }
            SortType.TYPE -> if (sortOrder.ascending) files.sortedWith(compareBy({ it.category.name }, { it.name.lowercase() })) else files.sortedWith(compareByDescending<FileItem> { it.category.name }.thenByDescending { it.name.lowercase() })
        }
        return sortedDirs + sortedFiles
    }

    fun navigateToFolder(folder: File) {
        if (folder.isDirectory) {
            clearSelection()
            loadVaultItems(folder)
        }
    }

    fun navigateUp(): Boolean {
        val root = vaultRepository.getVaultRootDir()
        val current = File(_uiState.value.currentPath)
        return if (current.absolutePath != root.absolutePath && current.parentFile != null && current.parentFile!!.absolutePath.startsWith(root.absolutePath)) {
            clearSelection()
            loadVaultItems(current.parentFile)
            true
        } else {
            false
        }
    }

    fun updateSortOrder(order: SortOrder) {
        vaultThemePrefs.setSortOrder("vault", order)
        _uiState.value = _uiState.value.copy(sortOrder = order)
        val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
        loadVaultItems(dir)
    }

    fun setSortOption(option: VaultSortOption) {
        val order = when (option) {
            VaultSortOption.NAME_ASC -> SortOrder(SortType.NAME, true)
            VaultSortOption.NAME_DESC -> SortOrder(SortType.NAME, false)
            VaultSortOption.DATE_DESC -> SortOrder(SortType.DATE, false)
            VaultSortOption.DATE_ASC -> SortOrder(SortType.DATE, true)
            VaultSortOption.SIZE_DESC -> SortOrder(SortType.SIZE, false)
            VaultSortOption.SIZE_ASC -> SortOrder(SortType.SIZE, true)
            VaultSortOption.TYPE -> SortOrder(SortType.TYPE, true)
        }
        updateSortOrder(order)
    }

    fun toggleViewMode() {
        val newMode = !_uiState.value.isGridView
        vaultThemePrefs.setViewMode("vault", newMode)
        _uiState.value = _uiState.value.copy(isGridView = newMode)
    }

    fun setSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
        loadVaultItems(dir)
    }

    fun toggleSearch(active: Boolean) {
        _uiState.value = _uiState.value.copy(isSearching = active, searchQuery = if (!active) "" else _uiState.value.searchQuery)
        val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
        loadVaultItems(dir)
    }

    fun createFolder(name: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val root = vaultRepository.getVaultRootDir()
            val currentDir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else root
            val res = vaultRepository.createFolder(currentDir, name)
            if (res.isSuccess) {
                Toast.makeText(getApplication(), "Folder created in Vault", Toast.LENGTH_SHORT).show()
                loadVaultItems(currentDir)
                onDone(true)
            } else {
                Toast.makeText(getApplication(), res.exceptionOrNull()?.localizedMessage ?: "Failed to create folder", Toast.LENGTH_SHORT).show()
                onDone(false)
            }
        }
    }

    fun createFile(name: String, content: String = "", onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val root = vaultRepository.getVaultRootDir()
            val currentDir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else root
            val res = vaultRepository.createFile(currentDir, name, content)
            if (res.isSuccess) {
                Toast.makeText(getApplication(), "File created in Vault", Toast.LENGTH_SHORT).show()
                loadVaultItems(currentDir)
                onDone(true)
            } else {
                Toast.makeText(getApplication(), res.exceptionOrNull()?.localizedMessage ?: "Failed to create file", Toast.LENGTH_SHORT).show()
                onDone(false)
            }
        }
    }

    fun toggleSelect(path: String) {
        val current = _uiState.value.selectedPaths.toMutableSet()
        if (current.contains(path)) current.remove(path) else current.add(path)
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
        val all = _uiState.value.fileItems.map { it.path }.toSet()
        _uiState.value = _uiState.value.copy(selectedPaths = all, isSelectMode = all.isNotEmpty())
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedPaths = emptySet(), isSelectMode = false)
    }

    fun deleteSelected() {
        viewModelScope.launch {
            var count = 0
            _uiState.value.selectedPaths.forEach { path ->
                if (vaultRepository.deletePermanently(File(path))) count++
            }
            clearSelection()
            val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
            loadVaultItems(dir)
            Toast.makeText(getApplication(), "Deleted $count item(s) permanently", Toast.LENGTH_SHORT).show()
        }
    }

    fun getVaultRootDir(): File = vaultRepository.getVaultRootDir()

    fun getFirstSelectedOriginalLocation(): String? {
        val firstPath = _uiState.value.selectedPaths.firstOrNull() ?: return null
        val fileName = File(firstPath).name
        return vaultRepository.getOriginalLocation(fileName)
    }

    fun restoreSelected(targetDir: File? = null) {
        viewModelScope.launch {
            var count = 0
            _uiState.value.selectedPaths.forEach { path ->
                val res = vaultRepository.restoreFile(File(path), targetDir)
                if (res.isSuccess) count++
            }
            clearSelection()
            val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
            loadVaultItems(dir)
            val destLabel = if (targetDir != null) targetDir.name else "original location"
            Toast.makeText(getApplication(), "Restored $count item(s) to $destLabel", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun getAllVaultFolders(): List<File> {
        return vaultRepository.getAllVaultFolders()
    }

    fun moveSelectedTo(targetFolder: File) {
        viewModelScope.launch {
            var count = 0
            var errorMsg: String? = null
            _uiState.value.selectedPaths.forEach { path ->
                val file = File(path)
                val res = vaultRepository.moveVaultItem(file, targetFolder)
                if (res.isSuccess) {
                    count++
                } else {
                    errorMsg = res.exceptionOrNull()?.localizedMessage
                }
            }
            clearSelection()
            val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
            loadVaultItems(dir)
            if (count > 0) {
                val targetName = if (targetFolder.absolutePath == vaultRepository.getVaultRootDir().absolutePath) "Vault Root" else targetFolder.name
                Toast.makeText(getApplication(), "Moved $count item(s) to $targetName", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(getApplication(), errorMsg ?: "Move failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun triggerExtractZipInVault(zipFile: File, destinationDir: File, onPasswordRequired: () -> Unit) {
        viewModelScope.launch {
            val zipRepo = com.chiezy.filemanager.data.repository.ZipRepository()
            val isEncrypted = zipRepo.isZipEncrypted(zipFile)
            if (isEncrypted) {
                onPasswordRequired()
            } else {
                extractZipInVault(zipFile, destinationDir, password = null)
            }
        }
    }

    fun extractZipInVault(zipFile: File, destinationDir: File, password: String? = null) {
        viewModelScope.launch {
            val zipRepo = com.chiezy.filemanager.data.repository.ZipRepository()
            val res = zipRepo.extractAll(zipFile, destinationDir, password)
            res.onSuccess {
                Toast.makeText(getApplication(), "Extracted to ${destinationDir.name}", Toast.LENGTH_SHORT).show()
                clearSelection()
                val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
                loadVaultItems(dir)
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Extraction failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun renameItem(file: File, newName: String) {
        viewModelScope.launch {
            val res = vaultRepository.renameVaultItem(file, newName)
            if (res.isSuccess) {
                Toast.makeText(getApplication(), "Renamed successfully", Toast.LENGTH_SHORT).show()
                val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
                loadVaultItems(dir)
            } else {
                Toast.makeText(getApplication(), "Rename failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun importUris(uris: List<Uri>) {
        viewModelScope.launch {
            var count = 0
            val root = vaultRepository.getVaultRootDir()
            val currentDir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else root
            uris.forEach { uri ->
                val res = vaultRepository.importUriToVault(uri, currentDir)
                if (res.isSuccess) count++
            }
            loadVaultItems(currentDir)
            Toast.makeText(getApplication(), "Imported $count files to Vault", Toast.LENGTH_SHORT).show()
        }
    }

    fun hideFile(file: File) {
        viewModelScope.launch {
            val root = vaultRepository.getVaultRootDir()
            val currentDir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else root
            val result = vaultRepository.hideFile(file, currentDir)
            result.onSuccess {
                Toast.makeText(getApplication(), "Moved to Private Vault", Toast.LENGTH_SHORT).show()
                loadVaultItems(currentDir)
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Failed to move: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun restoreFile(item: VaultItem) {
        viewModelScope.launch {
            val result = vaultRepository.restoreFile(item)
            result.onSuccess { restored ->
                Toast.makeText(getApplication(), "Restored to ${restored.name}", Toast.LENGTH_SHORT).show()
                val dir = if (_uiState.value.currentPath.isNotEmpty()) File(_uiState.value.currentPath) else null
                loadVaultItems(dir)
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Failed to restore: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun openVaultFile(item: VaultItem, onReady: (File) -> Unit) {
        viewModelScope.launch {
            val result = vaultRepository.decryptFileToCache(item)
            result.onSuccess { cached ->
                onReady(cached)
            }.onFailure { err ->
                Toast.makeText(getApplication(), "Failed to open: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun setPrivateVaultHiddenFromHome(hidden: Boolean) {
        viewModelScope.launch {
            securityPreferences.setPrivateVaultHiddenFromHome(hidden)
        }
    }

    fun lockVault() {
        _uiState.value = _uiState.value.copy(
            isUnlocked = false,
            enteredPin = "",
            isResetActive = false,
            selectedPaths = emptySet(),
            isSelectMode = false
        )
    }
}
