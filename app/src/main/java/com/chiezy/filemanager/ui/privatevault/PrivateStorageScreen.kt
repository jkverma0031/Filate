package com.chiezy.filemanager.ui.privatevault

import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.chiezy.filemanager.ui.components.dragSelectGrid
import com.chiezy.filemanager.ui.components.dragSelectList
import com.chiezy.filemanager.ui.theme.shortListStretch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.core.content.FileProvider
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.ui.components.FileItemGrid
import com.chiezy.filemanager.ui.components.FileItemRow
import com.chiezy.filemanager.ui.components.SelectionTopBar
import com.chiezy.filemanager.ui.components.SortMenu
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.SecureScreenEffect
import java.io.File
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.data.datastore.VaultLockType
import com.chiezy.filemanager.data.repository.VaultItem
import com.chiezy.filemanager.ui.components.PatternLockView
import com.chiezy.filemanager.ui.components.PinKeypad
import com.chiezy.filemanager.util.PermissionUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateStorageScreen(
    onNavigateBack: () -> Unit,
    onNavigateToImageViewer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToVideoPlayer: (String) -> Unit = {},
    onNavigateToPdfViewer: (String) -> Unit = {},
    onNavigateToAudioPlayer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToPrivateVaultSettings: () -> Unit = {},
    viewModel: PrivateVaultViewModel = viewModel()
) {
    val context = LocalContext.current
    SecureScreenEffect()
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val securityConfig by viewModel.securityConfig.collectAsStateWithLifecycle()
    val isBiometricHardwarePresent = remember(context) { PermissionUtils.canAuthenticateBiometric(context) }

    val isFirstTime = !securityConfig.isVaultConfigured || uiState.isFirstTimeSetup

    var showMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    var newFileContent by remember { mutableStateOf("") }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showExtractDialog by remember { mutableStateOf(false) }
    var extractZipTargetFile by remember { mutableStateOf<File?>(null) }
    var extractZipPassword by remember { mutableStateOf("") }
    var viewingTextFile by remember { mutableStateOf<File?>(null) }
    var textFileContent by remember { mutableStateOf("") }

    // Dialog state for Question Setup
    var selectedQuestion by remember { mutableStateOf(viewModel.defaultQuestions[0]) }
    var securityAnswerInput by remember { mutableStateOf("") }

    // Dialog state for Reset
    var resetAnswerInput by remember { mutableStateOf("") }

    // Auto re-lock when app moves to background or leaves screen, but not when viewing media in-app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !viewModel.isViewingMedia) {
                viewModel.lockVault()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!viewModel.isViewingMedia) {
                viewModel.lockVault()
            } else {
                viewModel.isViewingMedia = false
            }
        }
    }

    BackHandler(enabled = true) {
        if (uiState.isUnlocked) {
            if (uiState.isSelectMode) {
                viewModel.clearSelection()
            } else if (uiState.isSearching) {
                viewModel.toggleSearch(false)
            } else if (viewModel.navigateUp()) {
                // navigated up inside vault
            } else {
                viewModel.lockVault()
                onNavigateBack()
            }
        } else {
            onNavigateBack()
        }
    }

    fun handleItemClick(item: FileItem) {
        val file = File(item.path)
        if (item.isDirectory) {
            viewModel.navigateToFolder(file)
        } else {
            when {
                FileUtils.isImage(file) -> {
                    viewModel.isViewingMedia = true
                    onNavigateToImageViewer(file.absolutePath, 0)
                }
                FileUtils.isVideo(file) -> {
                    viewModel.isViewingMedia = true
                    onNavigateToVideoPlayer(file.absolutePath)
                }
                FileUtils.isPdf(file) -> {
                    viewModel.isViewingMedia = true
                    onNavigateToPdfViewer(file.absolutePath)
                }
                FileUtils.isAudio(file) -> {
                    viewModel.isViewingMedia = true
                    onNavigateToAudioPlayer(file.parent ?: "", 0)
                }
                FileUtils.isZipFile(file) -> {
                    val dest = File(file.parentFile ?: viewModel.getVaultRootDir(), file.nameWithoutExtension)
                    extractZipTargetFile = file
                    viewModel.triggerExtractZipInVault(file, dest) {
                        extractZipPassword = ""
                        showExtractDialog = true
                    }
                }
                FileUtils.isText(file) -> {
                    try {
                        textFileContent = file.readText()
                        viewingTextFile = file
                    } catch (e: Exception) {
                        Toast.makeText(context, "Cannot read text: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
                else -> {
                    FileUtils.openFile(context, file)
                }
            }
        }
    }

    fun launchBiometric() {
        if (activity == null || !securityConfig.privateBiometricEnabled) return
        val biometricManager = BiometricManager.from(context)
        val canAuth = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) return

        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    viewModel.unlockWithBiometric()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Private Vault")
            .setSubtitle("Confirm your fingerprint or face to view encrypted files")
            .setNegativeButtonText(if (securityConfig.privateVaultLockType == VaultLockType.PIN) "Use PIN" else "Use Pattern")
            .build()
        prompt.authenticate(promptInfo)
    }

    // Automatically trigger biometric unlock on entering vault
    LaunchedEffect(uiState.isUnlocked, isFirstTime, securityConfig.isVaultConfigured) {
        if (!uiState.isUnlocked && !isFirstTime && securityConfig.isVaultConfigured && securityConfig.privateBiometricEnabled && isBiometricHardwarePresent) {
            launchBiometric()
        }
    }

    val selectedZip = remember(uiState.selectedPaths) {
        if (uiState.selectedPaths.size == 1) {
            val f = File(uiState.selectedPaths.first())
            if (FileUtils.isZipFile(f)) f else null
        } else null
    }

    Scaffold(
        topBar = {
            if (uiState.isUnlocked && uiState.isSelectMode) {
                SelectionTopBar(
                    selectedCount = uiState.selectedPaths.size,
                    isAllSelected = uiState.selectedPaths.size == uiState.fileItems.size && uiState.fileItems.isNotEmpty(),
                    onSelectAllClick = {
                        if (uiState.selectedPaths.size == uiState.fileItems.size) {
                            viewModel.clearSelection()
                        } else {
                            uiState.fileItems.forEach { if (!uiState.selectedPaths.contains(it.path)) viewModel.toggleSelect(it.path) }
                        }
                    },
                    onCloseClick = { viewModel.clearSelection() },
                    onExtractClick = if (selectedZip != null) {
                        {
                            val dest = File(selectedZip.parentFile ?: viewModel.getVaultRootDir(), selectedZip.nameWithoutExtension)
                            extractZipTargetFile = selectedZip
                            viewModel.triggerExtractZipInVault(selectedZip, dest) {
                                extractZipPassword = ""
                                showExtractDialog = true
                            }
                        }
                    } else null
                )
            } else {
                TopAppBar(
                    title = {
                        if (uiState.isUnlocked && uiState.isSearching) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = { Text("Search vault...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                trailingIcon = {
                                    IconButton(onClick = { viewModel.toggleSearch(false) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close search")
                                    }
                                }
                            )
                        } else if (uiState.isUnlocked) {
                            val folderName = if (uiState.currentPath.isEmpty()) "Private Vault" else {
                                val f = File(uiState.currentPath)
                                if (f.name == "vault_space" || f.name.isEmpty()) "Private Vault" else f.name
                            }
                            Column {
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Private Storage Space",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text("Private Vault", fontWeight = FontWeight.Bold)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (uiState.isUnlocked) {
                                if (uiState.isSelectMode) {
                                    viewModel.clearSelection()
                                } else if (uiState.isSearching) {
                                    viewModel.toggleSearch(false)
                                } else if (!viewModel.navigateUp()) {
                                    viewModel.lockVault()
                                    onNavigateBack()
                                }
                            } else {
                                onNavigateBack()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        if (uiState.isUnlocked) {
                            // Search action
                            IconButton(onClick = { viewModel.toggleSearch(!uiState.isSearching) }) {
                                Icon(Icons.Default.Search, contentDescription = "Search")
                            }

                            // Grid / List View Toggle
                            IconButton(onClick = { viewModel.toggleViewMode() }) {
                                Icon(
                                    imageVector = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                    contentDescription = "Toggle View"
                                )
                            }

                            // Sort Menu matching outside vault
                            SortMenu(
                                currentSort = uiState.sortOrder,
                                onSortChange = { viewModel.updateSortOrder(it) }
                            )

                            // More options
                            Box {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Vault Options")
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                                        text = { Text("New Folder") },
                                        onClick = {
                                            showMenu = false
                                            newFolderName = ""
                                            showCreateFolderDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null) },
                                        text = { Text("New File") },
                                        onClick = {
                                            showMenu = false
                                            newFileName = ""
                                            newFileContent = ""
                                            showCreateFileDialog = true
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                        text = { Text("Vault Settings") },
                                        onClick = {
                                            showMenu = false
                                            onNavigateToPrivateVaultSettings()
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                        text = { Text("Lock Vault Now") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.lockVault()
                                        }
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        },
        floatingActionButton = {
            if (uiState.isUnlocked && !uiState.isSelectMode) {
                FloatingActionButton(
                    onClick = {
                        newFolderName = ""
                        showCreateFolderDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add to Vault")
                }
            }
        },
        bottomBar = {
            if (uiState.isUnlocked && uiState.isSelectMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VaultBottomAction(
                                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                label = "Move",
                                onClick = { showMoveDialog = true }
                            )
                            if (selectedZip != null) {
                                VaultBottomAction(
                                    icon = Icons.Default.Unarchive,
                                    label = "Extract",
                                    onClick = {
                                        val dest = File(selectedZip.parentFile ?: viewModel.getVaultRootDir(), selectedZip.nameWithoutExtension)
                                        viewModel.triggerExtractZipInVault(selectedZip, dest) {
                                            extractZipPassword = ""
                                            showExtractDialog = true
                                        }
                                    }
                                )
                            }
                            VaultBottomAction(
                                icon = Icons.Default.Restore,
                                label = "Restore",
                                onClick = { showRestoreDialog = true }
                            )
                            VaultBottomAction(
                                icon = Icons.Default.Delete,
                                label = "Delete",
                                onClick = { showDeleteConfirmDialog = true },
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                // ── CASE 1: First-Time Setup Flow ──
                isFirstTime -> {
                    when (uiState.setupPhase) {
                        // Step 1: Choose Lock Type (PIN vs Pattern)
                        SetupPhase.CHOOSE_LOCK_TYPE -> {
                            FirstTimeChooseLockTypeView(
                                onSelectType = { viewModel.selectSetupLockType(it) }
                            )
                        }

                        // Step 2A: Set PIN
                        SetupPhase.ENTER_PIN, SetupPhase.CONFIRM_PIN -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Pin,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Text(
                                        text = if (uiState.setupPhase == SetupPhase.CONFIRM_PIN) "Confirm 4-Digit PIN" else "Set 4-Digit Vault PIN",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = if (uiState.setupPhase == SetupPhase.CONFIRM_PIN) {
                                            "Re-enter your 4-digit PIN to confirm"
                                        } else {
                                            "Choose a 4-digit PIN to secure your private vault"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (uiState.errorMessage != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = uiState.errorMessage!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                PinKeypad(
                                    pinLength = 4,
                                    currentPinLength = uiState.enteredPin.length,
                                    showBiometric = false,
                                    onDigitClick = { viewModel.addPinDigit(it) },
                                    onBackspaceClick = { viewModel.removeLastPinDigit() }
                                )

                                TextButton(onClick = { viewModel.selectSetupLockType(VaultLockType.PIN) }) {
                                    Text("Start Over")
                                }
                            }
                        }

                        // Step 2B: Set Pattern
                        SetupPhase.DRAW_PATTERN, SetupPhase.CONFIRM_PATTERN -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Pattern,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Text(
                                        text = if (uiState.setupPhase == SetupPhase.CONFIRM_PATTERN) "Confirm Pattern" else "Draw Your Pattern",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = if (uiState.setupPhase == SetupPhase.CONFIRM_PATTERN) {
                                            "Draw the pattern again to confirm"
                                        } else {
                                            "Connect at least 4 dots to create your pattern"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (uiState.errorMessage != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = uiState.errorMessage!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                PatternLockView(
                                    isError = uiState.patternError,
                                    clearTrigger = uiState.setupPhase,
                                    onPatternComplete = { viewModel.handlePatternDrawn(it) }
                                )

                                TextButton(onClick = { viewModel.selectSetupLockType(VaultLockType.PATTERN) }) {
                                    Text("Start Over")
                                }
                            }
                        }

                        // Step 3: Security Recovery Question
                        SetupPhase.SECURITY_QUESTION -> {
                            FirstTimeSecurityQuestionView(
                                defaultQuestions = viewModel.defaultQuestions,
                                selectedQuestion = selectedQuestion,
                                onSelectQuestion = { selectedQuestion = it },
                                answerInput = securityAnswerInput,
                                onAnswerChange = { securityAnswerInput = it },
                                errorMessage = uiState.errorMessage,
                                onSave = {
                                    viewModel.completeSetupWithQuestion(
                                        selectedQuestion,
                                        securityAnswerInput,
                                        isBiometricHardwarePresent
                                    )
                                }
                            )
                        }

                        // Step 4: Ask for Fingerprint / Biometric
                        SetupPhase.ASK_BIOMETRIC -> {
                            FirstTimeBiometricPromptView(
                                onEnable = { viewModel.completeBiometricSetup(true) },
                                onSkip = { viewModel.completeBiometricSetup(false) }
                            )
                        }
                    }
                }

                // ── CASE 2: Reset PIN / Pattern Flow ──
                uiState.isResetActive -> {
                    when (uiState.resetPhase) {
                        ResetPhase.ENTER_ANSWER -> {
                            ResetAnswerView(
                                question = securityConfig.privateSecurityQuestion,
                                answerInput = resetAnswerInput,
                                onAnswerChange = { resetAnswerInput = it },
                                errorMessage = uiState.errorMessage,
                                onVerify = { viewModel.verifyResetAnswer(resetAnswerInput) },
                                onCancel = { viewModel.cancelResetFlow() }
                            )
                        }

                        ResetPhase.CHOOSE_NEW_LOCK_TYPE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Choose New Lock Method",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Select whether you want to secure the vault with a PIN or Pattern:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(24.dp))

                                Button(
                                    onClick = { viewModel.selectResetLockType(VaultLockType.PIN) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Pin, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Set 4-Digit PIN")
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = { viewModel.selectResetLockType(VaultLockType.PATTERN) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Pattern, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Set Pattern Lock")
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                TextButton(onClick = { viewModel.cancelResetFlow() }) {
                                    Text("Cancel")
                                }
                            }
                        }

                        ResetPhase.SET_NEW_PIN, ResetPhase.CONFIRM_NEW_PIN -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (uiState.resetPhase == ResetPhase.SET_NEW_PIN) "Enter New 4-Digit PIN" else "Confirm New 4-Digit PIN",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (uiState.errorMessage != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = uiState.errorMessage!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                PinKeypad(
                                    pinLength = 4,
                                    currentPinLength = uiState.enteredPin.length,
                                    showBiometric = false,
                                    onDigitClick = { viewModel.addPinDigit(it) },
                                    onBackspaceClick = { viewModel.removeLastPinDigit() }
                                )

                                TextButton(onClick = { viewModel.cancelResetFlow() }) {
                                    Text("Cancel")
                                }
                            }
                        }

                        ResetPhase.SET_NEW_PATTERN, ResetPhase.CONFIRM_NEW_PATTERN -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (uiState.resetPhase == ResetPhase.SET_NEW_PATTERN) "Draw New Pattern" else "Confirm New Pattern",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (uiState.errorMessage != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = uiState.errorMessage!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                PatternLockView(
                                    isError = uiState.patternError,
                                    clearTrigger = uiState.setupPhase,
                                    onPatternComplete = { viewModel.handlePatternDrawn(it) }
                                )

                                TextButton(onClick = { viewModel.cancelResetFlow() }) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }

                // ── CASE 3: Locked Screen (PIN or Pattern + Biometric + Forgot) ──
                !uiState.isUnlocked -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "Private Vault Locked",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (securityConfig.privateVaultLockType == VaultLockType.PIN) {
                                    "Enter your PIN or use fingerprint to unlock"
                                } else {
                                    "Draw your pattern or use fingerprint to unlock"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (uiState.errorMessage != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = uiState.errorMessage!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        // Either PIN keypad or Pattern Lock
                        if (securityConfig.privateVaultLockType == VaultLockType.PIN) {
                            PinKeypad(
                                pinLength = 4,
                                currentPinLength = uiState.enteredPin.length,
                                showBiometric = securityConfig.privateBiometricEnabled && isBiometricHardwarePresent,
                                isBiometricSupported = securityConfig.privateBiometricEnabled && isBiometricHardwarePresent,
                                onDigitClick = { viewModel.addPinDigit(it) },
                                onBackspaceClick = { viewModel.removeLastPinDigit() },
                                onBiometricClick = { launchBiometric() }
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PatternLockView(
                                    isError = uiState.patternError,
                                    clearTrigger = uiState.setupPhase,
                                    onPatternComplete = { viewModel.handlePatternDrawn(it) }
                                )

                                if (securityConfig.privateBiometricEnabled && isBiometricHardwarePresent) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    IconButton(
                                        onClick = { launchBiometric() },
                                        modifier = Modifier
                                            .size(54.dp)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = "Unlock with Fingerprint",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Forgot Password Button
                        TextButton(
                            onClick = {
                                resetAnswerInput = ""
                                viewModel.startResetFlow()
                            }
                        ) {
                            Text(
                                text = if (securityConfig.privateVaultLockType == VaultLockType.PIN) "Forgot PIN? Reset Lock" else "Forgot Pattern? Reset Lock",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // ── CASE 4: Vault Unlocked - Full Secure File Space ──
                else -> {
                    if (uiState.fileItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "This vault folder is empty",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Create folders or secure files from the File Manager to keep them safe behind your vault lock.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(onClick = {
                                newFolderName = ""
                                showCreateFolderDialog = true
                            }) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Folder")
                            }
                        }
                    } else if (uiState.isGridView) {
                        val gridState = rememberLazyGridState()
                        val itemKeys = remember(uiState.fileItems) { uiState.fileItems.map { it.path } }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(4),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .shortListStretch { gridState.canScrollForward || gridState.canScrollBackward }
                                .dragSelectGrid(
                                    gridState = gridState,
                                    itemKeys = itemKeys,
                                    selectedKeys = uiState.selectedPaths,
                                    isSelectMode = uiState.isSelectMode,
                                    onSelectionChange = { viewModel.setSelection(it) }
                                )
                        ) {
                            items(uiState.fileItems, key = { it.path }) { item ->
                                val isSelected = uiState.selectedPaths.contains(item.path)
                                FileItemGrid(
                                    item = item,
                                    isSelectMode = uiState.isSelectMode,
                                    isSelected = isSelected,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (uiState.isSelectMode) {
                                            viewModel.toggleSelect(item.path)
                                        } else {
                                            handleItemClick(item)
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        val listState = rememberLazyListState()
                        val itemKeys = remember(uiState.fileItems) { uiState.fileItems.map { it.path } }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .shortListStretch { listState.canScrollForward || listState.canScrollBackward }
                                .dragSelectList(
                                    listState = listState,
                                    itemKeys = itemKeys,
                                    selectedKeys = uiState.selectedPaths,
                                    onSelectionChange = { viewModel.setSelection(it) }
                                ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(uiState.fileItems, key = { it.path }) { item ->
                                val isSelected = uiState.selectedPaths.contains(item.path)
                                FileItemRow(
                                    item = item,
                                    isSelectMode = uiState.isSelectMode,
                                    isSelected = isSelected,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (uiState.isSelectMode) {
                                            viewModel.toggleSelect(item.path)
                                        } else {
                                            handleItemClick(item)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ──────────────── In-Vault Dialogs ────────────────

    // 1. Create Folder Dialog
    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("New Vault Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            viewModel.createFolder(newFolderName) { success ->
                                if (success) showCreateFolderDialog = false
                            }
                        }
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. Create File Dialog
    if (showCreateFileDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            title = { Text("New Vault File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newFileName,
                        onValueChange = { newFileName = it },
                        label = { Text("File Name (e.g. secret.txt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newFileContent,
                        onValueChange = { newFileContent = it },
                        label = { Text("Content (optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFileName.isNotBlank()) {
                            viewModel.createFile(newFileName, newFileContent) { success ->
                                if (success) showCreateFileDialog = false
                            }
                        }
                    },
                    enabled = newFileName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Text Viewer / Editor Dialog (stays in Vault)
    if (viewingTextFile != null) {
        var isEditing by remember { mutableStateOf(false) }
        var editableText by remember(viewingTextFile) { mutableStateOf(textFileContent) }
        AlertDialog(
            onDismissRequest = { viewingTextFile = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = viewingTextFile?.name ?: "Text Document",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { isEditing = !isEditing }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                if (isEditing) {
                    OutlinedTextField(
                        value = editableText,
                        onValueChange = { editableText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = editableText.ifEmpty { "(Empty file)" },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                if (isEditing) {
                    Button(onClick = {
                        try {
                            viewingTextFile?.writeText(editableText)
                            textFileContent = editableText
                            isEditing = false
                            Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Failed to save: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("Save")
                    }
                } else {
                    TextButton(onClick = { viewingTextFile = null }) {
                        Text("Close")
                    }
                }
            },
            dismissButton = {
                if (isEditing) {
                    TextButton(onClick = {
                        editableText = textFileContent
                        isEditing = false
                    }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    // 4. Delete Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Permanently?") },
            text = {
                Text("Are you sure you want to permanently delete ${uiState.selectedPaths.size} item(s) from your private vault? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deleteSelected()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 5. Move Items Inside Vault Dialog
    if (showMoveDialog) {
        var vaultFolders by remember { mutableStateOf<List<File>>(emptyList()) }
        var selectedFolder by remember { mutableStateOf<File?>(null) }
        val rootDir = remember { viewModel.getVaultRootDir() }

        LaunchedEffect(showMoveDialog) {
            val list = viewModel.getAllVaultFolders()
            vaultFolders = list
            selectedFolder = list.firstOrNull()
        }

        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = { Text("Move inside Vault") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Choose target folder inside your Private Vault:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    ) {
                        items(vaultFolders) { folder ->
                            val isRoot = folder.absolutePath == rootDir.absolutePath
                            val label = if (isRoot) "Vault Root (/)" else folder.name
                            val isSelected = selectedFolder?.absolutePath == folder.absolutePath
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedFolder = folder }
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFF5A623),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedFolder?.let { target ->
                            viewModel.moveSelectedTo(target)
                        }
                        showMoveDialog = false
                    },
                    enabled = selectedFolder != null
                ) {
                    Text("Move Here")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMoveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 6. Restore Destination Dialog (Original Location or Custom Storage Folder Picker)
    if (showRestoreDialog) {
        var restoreOption by remember { mutableStateOf(0) }
        var customRestoreDir by remember {
            mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
        }
        var showRestoreFolderPicker by remember { mutableStateOf(false) }
        val originalLoc = remember { viewModel.getFirstSelectedOriginalLocation() }
        val customDisplay = customRestoreDir.absolutePath
            .replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")

        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = { Text("Restore File(s)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose where to restore ${uiState.selectedPaths.size} item(s):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Option 0: Original Location
                    Surface(
                        onClick = { restoreOption = 0 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (restoreOption == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (restoreOption == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = restoreOption == 0, onClick = { restoreOption = 0 })
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Original Location", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (!originalLoc.isNullOrEmpty()) originalLoc else "Where file was hidden from",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Option 1: Custom Storage Folder
                    Surface(
                        onClick = {
                            restoreOption = 1
                            showRestoreFolderPicker = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (restoreOption == 1) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (restoreOption == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = restoreOption == 1, onClick = {
                                restoreOption = 1
                                showRestoreFolderPicker = true
                            })
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Choose Folder in Storage", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = customDisplay,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = {
                                restoreOption = 1
                                showRestoreFolderPicker = true
                            }) {
                                Text("Browse")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreDialog = false
                        val targetDir: File? = if (restoreOption == 0) null else customRestoreDir
                        viewModel.restoreSelected(targetDir)
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("Cancel")
                }
            }
        )

        if (showRestoreFolderPicker) {
            com.chiezy.filemanager.ui.components.StorageFolderPickerDialog(
                title = "Select Restore Destination",
                initialPath = Environment.getExternalStorageDirectory().absolutePath,
                onDismiss = { showRestoreFolderPicker = false },
                onFolderSelected = { picked ->
                    customRestoreDir = picked
                    restoreOption = 1
                    showRestoreFolderPicker = false
                }
            )
        }
    }

    // 7. Extract ZIP in Vault Dialog
    val activeZipTarget = extractZipTargetFile ?: selectedZip
    if (showExtractDialog && activeZipTarget != null) {
        var folderNameInput by remember(activeZipTarget) { mutableStateOf(activeZipTarget.nameWithoutExtension) }
        AlertDialog(
            onDismissRequest = {
                showExtractDialog = false
                extractZipTargetFile = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Unarchive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = { Text("Extract ZIP in Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Extract \"${activeZipTarget.name}\" inside your Private Vault:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = folderNameInput,
                        onValueChange = { folderNameInput = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = extractZipPassword,
                        onValueChange = { extractZipPassword = it },
                        label = { Text("Password (if encrypted)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExtractDialog = false
                        val pwd = extractZipPassword.ifBlank { null }
                        val destFolder = File(
                            activeZipTarget.parentFile ?: viewModel.getVaultRootDir(),
                            folderNameInput.trim().ifEmpty { activeZipTarget.nameWithoutExtension }
                        )
                        viewModel.extractZipInVault(activeZipTarget, destFolder, pwd)
                        extractZipTargetFile = null
                        viewModel.clearSelection()
                    }
                ) {
                    Text("Extract Here")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExtractDialog = false
                    extractZipTargetFile = null
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ──────────────── First-Time Sub-Views ────────────────

@Composable
private fun FirstTimeChooseLockTypeView(
    onSelectType: (VaultLockType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Set Up Private Vault",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Select how you would like to secure and lock your private vault:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Option 1: PIN
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onSelectType(VaultLockType.PIN) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("4-Digit PIN", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Fast unlock with numeric keypad", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Option 2: Pattern
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onSelectType(VaultLockType.PATTERN) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(Color(0xFFE91E63).copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Pattern, contentDescription = null, tint = Color(0xFFE91E63))
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pattern Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Connect dots across a 3x3 grid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun FirstTimeSecurityQuestionView(
    defaultQuestions: List<String>,
    selectedQuestion: String,
    onSelectQuestion: (String) -> Unit,
    answerInput: String,
    onAnswerChange: (String) -> Unit,
    errorMessage: String?,
    onSave: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Security,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Set Recovery Question",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "If you forget your lock, this question is the only way to recover access.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Warning banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "If you forget both your lock and this answer, the private vault cannot be opened.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Question selector dropdown
        Box(modifier = Modifier.fillMaxWidth()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = true },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Text(
                    text = selectedQuestion,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
            DropdownMenu(
                expanded = isExpanded,
                onDismissRequest = { isExpanded = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
            ) {
                defaultQuestions.forEach { q ->
                    DropdownMenuItem(
                        text = { Text(q) },
                        onClick = {
                            onSelectQuestion(q)
                            isExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = answerInput,
            onValueChange = onAnswerChange,
            label = { Text("Your Secret Answer") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onSave,
            enabled = answerInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Save & Continue")
        }
    }
}

@Composable
private fun FirstTimeBiometricPromptView(
    onEnable: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Enable Fingerprint Unlock?",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Would you like to use your fingerprint for instant, secure access to your Private Vault?",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onEnable,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Enable Fingerprint")
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(onClick = onSkip) {
            Text("Skip for Now")
        }
    }
}

// ──────────────── Reset Answer View ────────────────

@Composable
private fun ResetAnswerView(
    question: String,
    answerInput: String,
    onAnswerChange: (String) -> Unit,
    errorMessage: String?,
    onVerify: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Security,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Reset Vault Password",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = question,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = answerInput,
            onValueChange = onAnswerChange,
            label = { Text("Enter Secret Answer") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Button(
                onClick = onVerify,
                enabled = answerInput.isNotBlank(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Verify Answer")
            }
        }
    }
}

// ──────────────── Vault Item Row & Empty View ────────────────

@Composable
private fun VaultItemRow(
    item: VaultItem,
    onClick: () -> Unit,
    onRestore: () -> Unit
) {
    val ext = item.originalName.substringAfterLast('.', "").lowercase()
    val (icon, iconTint) = when {
        item.mimeType.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") ->
            Icons.Default.Image to Color(0xFF4CAF50)
        item.mimeType.startsWith("video/") || ext in com.chiezy.filemanager.util.FileUtils.videoExtensions ->
            Icons.Default.Videocam to Color(0xFFE91E63)
        item.mimeType.startsWith("audio/") || ext in com.chiezy.filemanager.util.FileUtils.audioExtensions ->
            Icons.Default.AudioFile to Color(0xFF9C27B0)
        ext == "pdf" ->
            Icons.Default.PictureAsPdf to Color(0xFFE53935)
        ext in setOf("zip", "rar", "7z", "tar", "gz") ->
            Icons.Default.FolderZip to Color(0xFFFF9800)
        else ->
            Icons.AutoMirrored.Filled.InsertDriveFile to MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(iconTint.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.originalName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.formattedSize}  ·  Tap to view",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRestore) {
                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = "Restore to original location",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun EmptyVaultView() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Private Vault is Empty",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Files moved here are AES-256 encrypted and hidden from other apps.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun VaultBottomAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}
