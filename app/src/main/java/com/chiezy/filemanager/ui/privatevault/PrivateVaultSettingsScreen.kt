package com.chiezy.filemanager.ui.privatevault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.data.datastore.VaultLockType
import com.chiezy.filemanager.ui.components.PatternLockView
import com.chiezy.filemanager.util.PermissionUtils
import com.chiezy.filemanager.util.SecureScreenEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToVault: () -> Unit = {},
    viewModel: PrivateVaultViewModel = viewModel()
) {
    SecureScreenEffect()
    val securityConfig by viewModel.securityConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isBiometricSupported = remember(context) { PermissionUtils.isBiometricSupported(context) }

    var showChangeQuestionDialog by remember { mutableStateOf(false) }
    var showVerifyLockBeforeQuestionDialog by remember { mutableStateOf(false) }
    var verifyPinInput by remember { mutableStateOf("") }
    var verifyLockError by remember { mutableStateOf(false) }
    var verifyErrorMessage by remember { mutableStateOf("") }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showChangePatternDialog by remember { mutableStateOf(false) }

    var selectedQuestion by remember { mutableStateOf(viewModel.defaultQuestions[0]) }
    var answerInput by remember { mutableStateOf("") }

    var oldPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }

    var patternStep by remember { mutableStateOf(1) } // 1: Old pattern, 2: New pattern, 3: Confirm new
    var oldPatternString by remember { mutableStateOf("") }
    var newPatternString by remember { mutableStateOf("") }
    var patternPromptText by remember { mutableStateOf("Draw current pattern") }
    var patternError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Private Vault Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // ── Shortcut: Open Private Vault ──
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onNavigateToVault),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Open Private Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Access your encrypted private files and folders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }

            // ── Section 1: Lock Type (PIN or Pattern) ──
            item {
                SectionHeader(title = "Lock Method", icon = Icons.Default.Lock)
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = "Choose your preferred lock type for unlocking the Private Vault:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // PIN Option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (securityConfig.privateVaultLockType != VaultLockType.PIN) {
                                    viewModel.updateVaultLockType(VaultLockType.PIN)
                                    if (securityConfig.privateStoragePinHash.isEmpty()) {
                                        showChangePinDialog = true
                                    }
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = securityConfig.privateVaultLockType == VaultLockType.PIN,
                            onClick = {
                                viewModel.updateVaultLockType(VaultLockType.PIN)
                                if (securityConfig.privateStoragePinHash.isEmpty()) {
                                    showChangePinDialog = true
                                }
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Pin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PIN Code",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "4-digit numeric code",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Pattern Option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (securityConfig.privateVaultLockType != VaultLockType.PATTERN) {
                                    viewModel.updateVaultLockType(VaultLockType.PATTERN)
                                    if (securityConfig.privatePatternHash.isEmpty()) {
                                        patternStep = 2 // Direct to set new pattern
                                        patternPromptText = "Draw a new pattern"
                                        showChangePatternDialog = true
                                    }
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = securityConfig.privateVaultLockType == VaultLockType.PATTERN,
                            onClick = {
                                viewModel.updateVaultLockType(VaultLockType.PATTERN)
                                if (securityConfig.privatePatternHash.isEmpty()) {
                                    patternStep = 2
                                    patternPromptText = "Draw a new pattern"
                                    showChangePatternDialog = true
                                }
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Pattern,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Pattern Lock",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Connect 4 or more dots",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Change Lock Button
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (securityConfig.privateVaultLockType == VaultLockType.PIN) {
                                    oldPinInput = ""
                                    newPinInput = ""
                                    showChangePinDialog = true
                                } else {
                                    patternStep = if (securityConfig.privatePatternHash.isNotEmpty()) 1 else 2
                                    patternPromptText = if (securityConfig.privatePatternHash.isNotEmpty()) "Draw current pattern" else "Draw a new pattern"
                                    showChangePatternDialog = true
                                }
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (securityConfig.privateVaultLockType == VaultLockType.PIN) "Change PIN" else "Change Pattern",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            }

            // ── Section 2: Biometrics ──
            item {
                SectionHeader(title = "Biometrics", icon = Icons.Default.Fingerprint)
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Biometric Unlock",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (isBiometricSupported) {
                                "Unlock Vault quickly with your fingerprint or face"
                            } else {
                                "Biometric hardware is not available on this device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = securityConfig.privateBiometricEnabled && isBiometricSupported,
                        onCheckedChange = { enabled ->
                            viewModel.completeBiometricSetup(enabled)
                        },
                        enabled = isBiometricSupported
                    )
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            }

            // ── Section 3: Recovery Security Question ──
            item {
                SectionHeader(title = "Account Recovery", icon = Icons.AutoMirrored.Filled.HelpOutline)
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = "Security Question",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (securityConfig.privateSecurityQuestion.isNotEmpty()) {
                            securityConfig.privateSecurityQuestion
                        } else {
                            "Not configured yet"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Used to reset your PIN or pattern if forgotten. If both your lock and answer are forgotten, the vault cannot be recovered.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val hasLock = (securityConfig.privateVaultLockType == VaultLockType.PIN && securityConfig.privateStoragePinHash.isNotEmpty()) ||
                                    (securityConfig.privateVaultLockType == VaultLockType.PATTERN && securityConfig.privatePatternHash.isNotEmpty())
                            if (hasLock) {
                                verifyPinInput = ""
                                verifyLockError = false
                                verifyErrorMessage = ""
                                showVerifyLockBeforeQuestionDialog = true
                            } else {
                                selectedQuestion = if (securityConfig.privateSecurityQuestion.isNotEmpty()) {
                                    securityConfig.privateSecurityQuestion
                                } else viewModel.defaultQuestions[0]
                                answerInput = ""
                                showChangeQuestionDialog = true
                            }
                        }
                    ) {
                        Text("Update Question & Answer")
                    }
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            }

            // ── Section 4: Privacy & Visibility ──
            item {
                SectionHeader(title = "Privacy & Visibility", icon = Icons.Default.VisibilityOff)
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide Private Vault from Home",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Hides the Private Vault tile from the Home screen for discreet storage. You can always access your vault directly from this settings screen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = securityConfig.privateVaultHiddenFromHome,
                        onCheckedChange = { hidden ->
                            viewModel.setPrivateVaultHiddenFromHome(hidden)
                        }
                    )
                }
            }
        }
    }

    // ── Verify Lock Before Changing Question Dialog ──
    if (showVerifyLockBeforeQuestionDialog) {
        val isPin = securityConfig.privateVaultLockType == VaultLockType.PIN
        AlertDialog(
            onDismissRequest = { showVerifyLockBeforeQuestionDialog = false },
            title = { Text(if (isPin) "Verify Vault PIN" else "Verify Vault Pattern") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Please verify your existing ${if (isPin) "PIN" else "pattern"} to update your recovery question.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPin) {
                        OutlinedTextField(
                            value = verifyPinInput,
                            onValueChange = { input ->
                                if (input.length <= 4 && input.all { it.isDigit() }) {
                                    verifyPinInput = input
                                    verifyLockError = false
                                    if (input.length == 4) {
                                        if (viewModel.verifyCurrentLock(input)) {
                                            showVerifyLockBeforeQuestionDialog = false
                                            selectedQuestion = if (securityConfig.privateSecurityQuestion.isNotEmpty()) {
                                                securityConfig.privateSecurityQuestion
                                            } else viewModel.defaultQuestions[0]
                                            answerInput = ""
                                            showChangeQuestionDialog = true
                                        } else {
                                            verifyLockError = true
                                            verifyErrorMessage = "Incorrect PIN"
                                        }
                                    }
                                }
                            },
                            label = { Text("Enter 4-digit PIN") },
                            isError = verifyLockError,
                            supportingText = if (verifyLockError) { { Text(verifyErrorMessage, color = MaterialTheme.colorScheme.error) } } else null,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    } else {
                        if (verifyLockError) {
                            Text(
                                text = verifyErrorMessage.ifEmpty { "Incorrect pattern, try again" },
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        PatternLockView(
                            isError = verifyLockError,
                            onPatternComplete = { drawn ->
                                if (viewModel.verifyCurrentLock(drawn)) {
                                    showVerifyLockBeforeQuestionDialog = false
                                    selectedQuestion = if (securityConfig.privateSecurityQuestion.isNotEmpty()) {
                                        securityConfig.privateSecurityQuestion
                                    } else viewModel.defaultQuestions[0]
                                    answerInput = ""
                                    showChangeQuestionDialog = true
                                } else {
                                    verifyLockError = true
                                    verifyErrorMessage = "Incorrect pattern. Try again."
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                if (isPin) {
                    Button(
                        onClick = {
                            if (viewModel.verifyCurrentLock(verifyPinInput)) {
                                showVerifyLockBeforeQuestionDialog = false
                                selectedQuestion = if (securityConfig.privateSecurityQuestion.isNotEmpty()) {
                                    securityConfig.privateSecurityQuestion
                                } else viewModel.defaultQuestions[0]
                                answerInput = ""
                                showChangeQuestionDialog = true
                            } else {
                                verifyLockError = true
                                verifyErrorMessage = "Incorrect PIN"
                            }
                        },
                        enabled = verifyPinInput.length == 4
                    ) {
                        Text("Verify")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyLockBeforeQuestionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ── Change Question Dialog ──
    if (showChangeQuestionDialog) {
        var isMenuExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showChangeQuestionDialog = false },
            title = { Text("Update Security Question") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Select a question only you know the answer to:",
                        style = MaterialTheme.typography.bodySmall
                    )

                    // Dropdown selector
                    androidx.compose.foundation.layout.Box {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isMenuExpanded = true },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Text(
                                text = selectedQuestion,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = isMenuExpanded,
                            onDismissRequest = { isMenuExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                        ) {
                            viewModel.defaultQuestions.forEach { q ->
                                DropdownMenuItem(
                                    text = { Text(q) },
                                    onClick = {
                                        selectedQuestion = q
                                        isMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = answerInput,
                        onValueChange = { answerInput = it },
                        label = { Text("Secret Answer") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (answerInput.isNotBlank()) {
                            viewModel.updateSecurityQuestion(selectedQuestion, answerInput)
                            showChangeQuestionDialog = false
                        }
                    },
                    enabled = answerInput.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeQuestionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ── Change PIN Dialog ──
    if (showChangePinDialog) {
        var isOldPinRequired = securityConfig.privateStoragePinHash.isNotEmpty()

        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text(if (isOldPinRequired) "Change Vault PIN" else "Set Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isOldPinRequired) {
                        OutlinedTextField(
                            value = oldPinInput,
                            onValueChange = { if (it.length <= 4) oldPinInput = it },
                            label = { Text("Current 4-digit PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 4) newPinInput = it },
                        label = { Text("New 4-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPinInput.length == 4) {
                            if (isOldPinRequired) {
                                viewModel.updateVaultPin(oldPinInput, newPinInput)
                            } else {
                                viewModel.updateVaultPin("", newPinInput)
                            }
                            showChangePinDialog = false
                        }
                    },
                    enabled = newPinInput.length == 4 && (!isOldPinRequired || oldPinInput.length == 4)
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ── Change Pattern Dialog ──
    if (showChangePatternDialog) {
        AlertDialog(
            onDismissRequest = { showChangePatternDialog = false },
            title = { Text("Change Pattern") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = patternPromptText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (patternError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    PatternLockView(
                        isError = patternError,
                        clearTrigger = patternStep,
                        onPatternComplete = { drawn ->
                            patternError = false
                            when (patternStep) {
                                1 -> {
                                    // Verify old pattern
                                    val oldHash = com.chiezy.filemanager.util.HashUtils.hashPin(drawn)
                                    if (oldHash == securityConfig.privatePatternHash) {
                                        oldPatternString = drawn
                                        patternStep = 2
                                        patternPromptText = "Draw your new pattern"
                                    } else {
                                        patternError = true
                                        patternPromptText = "Incorrect current pattern"
                                    }
                                }
                                2 -> {
                                    newPatternString = drawn
                                    patternStep = 3
                                    patternPromptText = "Confirm new pattern"
                                }
                                3 -> {
                                    if (drawn == newPatternString) {
                                        viewModel.updateVaultPattern(oldPatternString, drawn)
                                        showChangePatternDialog = false
                                    } else {
                                        patternError = true
                                        patternPromptText = "Patterns did not match. Try again."
                                        patternStep = 2
                                    }
                                }
                            }
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showChangePatternDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
