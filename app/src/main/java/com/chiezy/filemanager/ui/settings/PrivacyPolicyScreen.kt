package com.chiezy.filemanager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class PrivacySection(
    val title: String,
    val body: String
)

private val PRIVACY_SECTIONS = listOf(
    PrivacySection(
        title = "1. Our Commitment to Your Privacy",
        body = "Your privacy is fundamental to how Filate is designed. Your personal files, photos, videos, documents, and folders belong exclusively to you. The app works directly on your device without requiring an account or sign-in, and we never upload, read, or sell your personal files."
    ),
    PrivacySection(
        title = "2. Information We Do Not Collect",
        body = "We do not collect, store, or transmit:\n" +
            "• Your personal files, documents, photos, videos, audio, or archives.\n" +
            "• Folder names, file paths, or browsing activity inside your device storage.\n" +
            "• Personal identifiers such as your name, email address, phone number, or contacts.\n" +
            "• Location data or usage analytics."
    ),
    PrivacySection(
        title = "3. How Your Files Are Handled",
        body = "All file management features—including browsing, searching, copying, moving, renaming, cleaning duplicate or large files, compressing or extracting ZIP archives, and viewing media—take place entirely on your device. Nothing you open or organize is sent to external servers."
    ),
    PrivacySection(
        title = "4. Private Vault & App Lock",
        body = "Files you move into the Private Vault are kept in a protected area on your device and hidden from regular apps and galleries. You can lock access using a Pattern, PIN, or your device's Fingerprint/Face unlock. Your lock credentials and biometric verification stay strictly on your phone and are never shared with us."
    ),
    PrivacySection(
        title = "5. Trash Bin",
        body = "When you delete files, they are moved to the Trash Bin on your device so you can preview or restore them if needed. Items stay in the Trash Bin until you choose to restore them, delete selected items permanently, or empty the Trash."
    ),
    PrivacySection(
        title = "6. Document & PDF Tools",
        body = "When you convert images, Word files, or DOCX documents to PDF—or scan pages using your camera—all editing, cropping, and conversion happen locally on your device. Saved PDFs are stored only in the folder you choose."
    ),
    PrivacySection(
        title = "7. Permissions We Ask For",
        body = "Filate only requests permissions needed for features you choose to use:\n" +
            "• Storage & Media Access: Required to view, organize, edit, and manage files on your device.\n" +
            "• Camera (Optional): Used only when you choose to take photos for PDF scanning.\n" +
            "• Biometrics: Used only to unlock your Private Vault or app lock when enabled.\n" +
            "• Install Apps: Used only when you tap an APK file and choose to install it."
    ),
    PrivacySection(
        title = "8. Purchases & Subscriptions",
        body = "Optional Filate Pro subscriptions and Pro themes are processed securely through Google Play. We do not receive or store your payment card, UPI, or billing details—Google Play only confirms your purchase status so the app can unlock your features and themes."
    ),
    PrivacySection(
        title = "9. App Preferences",
        body = "Your settings—such as appearance mode, selected theme, pinned shortcuts, and display preferences—are saved locally on your device. Uninstalling Filate or clearing app storage removes these preferences."
    ),
    PrivacySection(
        title = "10. Advertising & Third-Party Sharing",
        body = "There are no ads in the current version of Filate. However, future versions of the app may include advertisements, and if ads are introduced later, this Privacy Policy will be updated accordingly. We never sell your files or share your private data with data brokers, and files leave the app only when you explicitly choose to share them with another app."
    ),
    PrivacySection(
        title = "11. Children's Privacy",
        body = "Filate is a general utility app and does not knowingly collect personal information from children or any other users."
    ),
    PrivacySection(
        title = "12. Updates to This Policy",
        body = "If we add new features or update how permissions are used, we will update this Privacy Policy directly inside the app."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Policy", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(PRIVACY_SECTIONS) { section ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = section.body,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
