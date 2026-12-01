package com.chiezy.filemanager.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class PrivacySection(
    val title: String,
    val body: String
)

private val PRIVACY_SECTIONS = listOf(
    PrivacySection(
        title = "1. Overview & Commitment",
        body = "At Filate, we respect your fundamental right to privacy. Filate is designed primarily as an offline, on-device file manager and productivity utility suite. We do not require account registration, login, or personal profile creation to use the app. Your personal files, documents, photos, videos, and private vault content remain under your exclusive control at all times."
    ),
    PrivacySection(
        title = "2. Zero-Collection of Personal Files",
        body = "Filate operates locally on your device. We do not upload, transmit, store on cloud servers, or sell your personal files, documents, photos, videos, audio tracks, archives, or folder structures. All file management activities—including browsing, organizing, searching, compressing, converting, editing, and shredding—are performed entirely on your device."
    ),
    PrivacySection(
        title = "3. On-Device File Utilities & Processing",
        body = "All tools provided in Filate (such as Document to PDF conversion, Image Compression, Video Audio Extraction, Image Format Conversion, PDF Editing, and File Shredding) execute locally using on-device processing capabilities. No document or media file is ever sent to external cloud servers for processing."
    ),
    PrivacySection(
        title = "4. Private Vault & Encryption",
        body = "Files placed in the Private Vault are stored in an isolated, protected directory on your device. Access is secured via your chosen PIN, Pattern, or device Biometric authentication (Fingerprint/Face Unlock). Your security credentials and biometric data are handled securely by Android's native system hardware and are never transmitted outside your device."
    ),
    PrivacySection(
        title = "5. Permissions & How They Are Used",
        body = "Filate requests only standard Android permissions necessary to deliver app functionality:\n\n" +
            "• Storage & Media Access: Required to discover, display, organize, edit, and manage files on your storage.\n" +
            "• Camera (Optional): Used only when you choose to scan documents or scan QR / barcodes.\n" +
            "• Biometrics (Optional): Used solely for unlocking your Private Vault when enabled.\n" +
            "• Package Installation (Optional): Used only when you tap an APK file and explicitly choose to install an app."
    ),
    PrivacySection(
        title = "6. Advertising & Privacy Preferences (Google AdMob)",
        body = "Filate integrates Google AdMob to deliver optional rewarded video advertisements for free users who wish to unlock utility features. AdMob and its technology partners may process non-sensitive device identifiers (such as Advertising ID) and technical diagnostics strictly for ad delivery, frequency capping, and fraud prevention in compliance with Google's Privacy Policy.\n\n" +
            "Users in the European Economic Area (EEA) and the United Kingdom are presented with Google's User Messaging Platform (UMP) consent form to manage their personalized advertising and cookie preferences."
    ),
    PrivacySection(
        title = "7. In-App Purchases & Billing",
        body = "In-app purchases for Filate Pro and feature unlocks are handled exclusively through Google Play's secure billing infrastructure. We do not collect, store, or have access to your credit card, debit card, bank account, or payment details. Google Play provides us only with transaction status confirmation to unlock your purchased features."
    ),
    PrivacySection(
        title = "8. Children's Privacy",
        body = "Filate is a general utility application and is not directed to children under the age of 13. We do not knowingly collect personal information from children."
    ),
    PrivacySection(
        title = "9. Policy Updates",
        body = "We may update this Privacy Policy from time to time to reflect changes in our features, legal requirements, or Android platform policies. The latest version will always be available directly inside the app settings."
    ),
    PrivacySection(
        title = "10. Contact Us",
        body = "If you have questions, feedback, or concerns regarding this Privacy Policy or your data privacy, please reach out to us through the feedback option in the app settings or via the official Play Store contact page."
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
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Info Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.padding(start = 12.dp))
                        Column {
                            Text(
                                text = "Filate File Manager & Utilities",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Version 2.1.0 (Build 4) · Last Updated: 2025",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(PRIVACY_SECTIONS) { section ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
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
