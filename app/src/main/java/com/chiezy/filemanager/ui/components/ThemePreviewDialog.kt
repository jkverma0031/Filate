package com.chiezy.filemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.StorageInfo
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.ui.theme.ThemeBackdrop
import com.chiezy.filemanager.ui.theme.ThemeStyle
import com.chiezy.filemanager.ui.theme.ThemeTileOrnament
import com.chiezy.filemanager.ui.theme.Typography
import com.chiezy.filemanager.ui.theme.getAccentPalette
import com.chiezy.filemanager.ui.theme.resolveDesignerTheme

private data class PreviewCategorySpec(
    val title: String,
    val countLabel: String,
    val icon: ImageVector,
    val fallbackColor: Color
)

private val PREVIEW_CATEGORIES = listOf(
    PreviewCategorySpec("Images", "412 files", Icons.Rounded.Image, Color(0xFF4CAF50)),
    PreviewCategorySpec("Videos", "38 files", Icons.Rounded.Videocam, Color(0xFFE91E63)),
    PreviewCategorySpec("Audio", "94 files", Icons.Rounded.Headphones, Color(0xFF9C27B0)),
    PreviewCategorySpec("Documents", "67 files", Icons.Rounded.Description, Color(0xFF2196F3)),
    PreviewCategorySpec("Downloads", "25 files", Icons.Rounded.Download, Color(0xFFFF9800)),
    PreviewCategorySpec("Archives", "11 files", Icons.Rounded.FolderZip, Color(0xFF009688))
)

/**
 * Full-screen non-interactive Home Screen preview for a [DesignerTheme].
 */
@Composable
fun ThemePreviewDialog(
    theme: DesignerTheme,
    initialIsDark: Boolean,
    isUnlocked: Boolean,
    isActive: Boolean,
    isProActive: Boolean,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onPurchase: () -> Unit,
    onGoPro: () -> Unit
) {
    val classicFallback = remember(initialIsDark) {
        val palette = getAccentPalette(AccentColor.OCEAN_BLUE)
        if (initialIsDark) palette.dark else palette.light
    }
    val resolved = remember(theme, initialIsDark, classicFallback) {
        resolveDesignerTheme(
            theme = theme,
            isDarkMode = initialIsDark,
            classicFallback = classicFallback
        )
    }
    val themeStyle = resolved.style

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        CompositionLocalProvider(LocalThemeStyle provides themeStyle) {
            MaterialTheme(
                colorScheme = resolved.colorScheme,
                typography = Typography
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(resolved.windowBackgroundColor)
                ) {
                    ThemeBackdrop(
                        theme = theme,
                        isDark = resolved.isDark
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        // Preview Top Banner
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onDismiss) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close preview",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${theme.displayName} Preview",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Home Screen Preview",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Non-interactive Home Screen Preview Body
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // Mock Home Top Bar
                            Surface(
                                shape = themeStyle.tileShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Filate",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(20.dp))
                                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            // Storage Card (non-interactive)
                            StorageAndCleanerCard(
                                storageInfo = StorageInfo(
                                    totalBytes = 128L * 1024 * 1024 * 1024,
                                    usedBytes = 68L * 1024 * 1024 * 1024,
                                    freeBytes = 60L * 1024 * 1024 * 1024
                                ),
                                onCardClick = {},
                                onCleanClick = {}
                            )

                            // Categories Grid (non-interactive)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Categories",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                PREVIEW_CATEGORIES.chunked(3).forEachIndexed { rowIdx, rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEachIndexed { colIdx, item ->
                                            val globalIdx = rowIdx * 3 + colIdx
                                            val tileColor = if (themeStyle.tileColors.isNotEmpty()) {
                                                themeStyle.tileColors[globalIdx % themeStyle.tileColors.size]
                                            } else {
                                                item.fallbackColor
                                            }
                                            PreviewHomeCategoryTile(
                                                item = item,
                                                accentColor = tileColor,
                                                themeStyle = themeStyle,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            // Storage Section (non-interactive)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Storage",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PreviewStorageTile(
                                        icon = Icons.Rounded.PhoneAndroid,
                                        tint = themeStyle.tileColors.getOrElse(0) { MaterialTheme.colorScheme.primary },
                                        title = "Internal Storage",
                                        subtitle = "60 GB free",
                                        themeStyle = themeStyle,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PreviewStorageTile(
                                        icon = Icons.Rounded.SdCard,
                                        tint = themeStyle.tileColors.getOrElse(1) { Color(0xFFFF9800) },
                                        title = "SD Card",
                                        subtitle = "Not inserted",
                                        themeStyle = themeStyle,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PreviewStorageTile(
                                        icon = Icons.Rounded.Cloud,
                                        tint = themeStyle.tileColors.getOrElse(2) { Color(0xFF0288D1) },
                                        title = "Cloud Storage",
                                        subtitle = "Google Drive...",
                                        themeStyle = themeStyle,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PreviewStorageTile(
                                        icon = Icons.Rounded.Shield,
                                        tint = themeStyle.tileColors.getOrElse(3) { MaterialTheme.colorScheme.error },
                                        title = "Private Vault",
                                        subtitle = "Encrypted Vault",
                                        themeStyle = themeStyle,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // PDF Tools 4x1 (non-interactive)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "PDF Tools",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val pdfTools = listOf(
                                        Triple("Img to PDF", Icons.Rounded.PictureAsPdf, Color(0xFFE53935)),
                                        Triple("Scan PDF", Icons.Rounded.DocumentScanner, Color(0xFF1E88E5)),
                                        Triple("Word to PDF", Icons.Rounded.Description, Color(0xFF2B579A)),
                                        Triple("DOCX to PDF", Icons.Rounded.Description, Color(0xFF00897B))
                                    )
                                    pdfTools.forEachIndexed { idx, (label, icon, fallback) ->
                                        val tint = themeStyle.tileColors.getOrElse(idx) { fallback }
                                        PreviewPdfTile(
                                            title = label,
                                            icon = icon,
                                            tint = tint,
                                            themeStyle = themeStyle,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Action Bar
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 6.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Close")
                                    }

                                    when {
                                        isActive -> {
                                            Button(
                                                onClick = onApply,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                                    contentColor = MaterialTheme.colorScheme.primary
                                                ),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Unapply Theme", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        isUnlocked -> {
                                            Button(
                                                onClick = onApply,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Apply Theme", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        else -> {
                                            Button(
                                                onClick = onGoPro,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFFF3C64F),
                                                    contentColor = Color(0xFF1A1200)
                                                ),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Pro", fontWeight = FontWeight.ExtraBold)
                                            }
                                            Button(
                                                onClick = onPurchase,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Buy ₹${theme.priceInr}", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHomeCategoryTile(
    item: PreviewCategorySpec,
    accentColor: Color,
    themeStyle: ThemeStyle,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ThemeTileOrnament(
                ornament = themeStyle.ornamentType,
                tint = accentColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(34.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(themeStyle.iconContainerShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.countLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PreviewStorageTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    themeStyle: ThemeStyle,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ThemeTileOrnament(
                ornament = themeStyle.ornamentType,
                tint = tint,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(30.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(themeStyle.iconContainerShape)
                        .background(tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewPdfTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    themeStyle: ThemeStyle,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(themeStyle.iconContainerShape)
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
