package com.chiezy.filemanager.ui.viewer

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.chiezy.filemanager.util.FormatUtils
import java.io.File
import java.util.Locale

private val GallerySheetBg = Color(0xF511141B)
private val GalleryCardBg = Color(0xFF1A1F2B)
private val GalleryOutline = Color.White.copy(alpha = 0.12f)

private data class PhotoExifSummary(
    val width: Int,
    val height: Int,
    val cameraModel: String?,
    val aperture: String?,
    val shutterSpeed: String?,
    val iso: String?,
    val focalLength: String?,
    val dateTaken: String?
)

private fun readPhotoExif(file: File): PhotoExifSummary {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.absolutePath, this)
    }
    return try {
        val exif = ExifInterface(file.absolutePath)
        val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
        val camera = when {
            !make.isNullOrBlank() && !model.isNullOrBlank() ->
                if (model.startsWith(make, ignoreCase = true)) model else "$make$model"
            !model.isNullOrBlank() -> model
            !make.isNullOrBlank() -> make
            else -> null
        }

        val fNumber = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0)
        val aperture = if (fNumber > 0.0) String.format(Locale.US, "f/%.1f", fNumber) else null

        val exposure = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
        val shutter = when {
            exposure <= 0.0 -> null
            exposure >= 1.0 -> String.format(Locale.US, "%.1fs", exposure)
            else -> "1/${Math.round(1.0 / exposure)}s"
        }

        val isoVal = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
            ?.takeIf { it.isNotBlank() }
            ?.let { "ISO $it" }

        val focalVal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0)
        val focal = if (focalVal > 0.0) String.format(Locale.US, "%.1f mm", focalVal) else null

        val dateOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?.takeIf { it.isNotBlank() }

        PhotoExifSummary(
            width = bounds.outWidth,
            height = bounds.outHeight,
            cameraModel = camera,
            aperture = aperture,
            shutterSpeed = shutter,
            iso = isoVal,
            focalLength = focal,
            dateTaken = dateOriginal
        )
    } catch (_: Exception) {
        PhotoExifSummary(
            width = bounds.outWidth,
            height = bounds.outHeight,
            cameraModel = null,
            aperture = null,
            shutterSpeed = null,
            iso = null,
            focalLength = null,
            dateTaken = null
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageDetailsBottomSheet(
    file: File,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val info = remember(file.absolutePath) { readPhotoExif(file) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GallerySheetBg,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Text("Photo Details & EXIF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            // Camera Exposure Telemetry Card (shown when EXIF camera tags exist)
            val hasCameraStats = listOf(info.aperture, info.shutterSpeed, info.iso, info.focalLength).any { it != null }
            if (info.cameraModel != null || hasCameraStats) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GalleryCardBg,
                    border = BorderStroke(1.dp, GalleryOutline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (info.cameraModel != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CameraAlt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = info.cameraModel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                        if (hasCameraStats) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOfNotNull(info.focalLength, info.aperture, info.shutterSpeed, info.iso).forEach { chip ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.08f)
                                    ) {
                                        Text(
                                            text = chip,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // File Metadata Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GalleryCardBg,
                border = BorderStroke(1.dp, GalleryOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExifRow("File Name", file.name)
                    if (info.width > 0 && info.height > 0) {
                        val mp = (info.width * info.height) / 1_000_000f
                        ExifRow("Dimensions", "${info.width} × ${info.height} px (${String.format(Locale.US, "%.1f", mp)} MP)")
                    }
                    ExifRow("File Size", FormatUtils.formatBytes(file.length()))
                    ExifRow("Date", info.dateTaken ?: FormatUtils.formatDate(file.lastModified()))
                    HorizontalDivider(color = GalleryOutline)
                    ExifRow("Path", file.absolutePath)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageWallpaperBottomSheet(
    onSelectTarget: (WallpaperTarget) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GallerySheetBg,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Wallpaper, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                    }
                }
                Column {
                    Text("Set as Wallpaper", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Apply directly to your display", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.65f))
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            DarkWallpaperOption(
                icon = Icons.Rounded.Home,
                title = "Home Screen",
                subtitle = "Set as launcher wallpaper",
                onClick = { onSelectTarget(WallpaperTarget.HOME) }
            )
            DarkWallpaperOption(
                icon = Icons.Rounded.Lock,
                title = "Lock Screen",
                subtitle = "Set as lock screen wallpaper",
                onClick = { onSelectTarget(WallpaperTarget.LOCK) }
            )
            DarkWallpaperOption(
                icon = Icons.Rounded.PhoneAndroid,
                title = "Home & Lock Screen",
                subtitle = "Apply to both screens",
                onClick = { onSelectTarget(WallpaperTarget.BOTH) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageDeleteBottomSheet(
    fileName: String,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GallerySheetBg,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                    }
                }
                Column {
                    Text("Move to Trash?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "\"$fileName\" will be kept in Trash for 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, GalleryOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Move to Trash", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

enum class WallpaperTarget { HOME, LOCK, BOTH }

@Composable
private fun DarkWallpaperOption(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = GalleryCardBg,
        border = BorderStroke(1.dp, GalleryOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.weight(0.32f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.68f)
        )
    }
}
