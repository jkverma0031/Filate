package com.chiezy.filemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.ui.theme.ThemeBackdrop

enum class ThemeOwnershipStatus(val label: String) {
    OWNED_PERMANENTLY("Owned"),
    AVAILABLE_WITH_PRO("With Pro"),
    LOCKED("Locked"),
    FREE("Free")
}

@Composable
fun DesignerThemeCard(
    theme: DesignerTheme,
    isActive: Boolean,
    isUnlocked: Boolean,
    isProActive: Boolean,
    isPermanentlyOwned: Boolean = false,
    isCompactGrid: Boolean = false,
    freeAccentColors: List<AccentColor> = emptyList(),
    selectedAccent: AccentColor = AccentColor.OCEAN_BLUE,
    onSelectAccent: (AccentColor) -> Unit = {},
    onPreview: () -> Unit = {},
    onApply: () -> Unit,
    onPurchase: () -> Unit,
    onGoPro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ownership = when {
        theme.isFree -> ThemeOwnershipStatus.FREE
        isPermanentlyOwned -> ThemeOwnershipStatus.OWNED_PERMANENTLY
        isProActive -> ThemeOwnershipStatus.AVAILABLE_WITH_PRO
        else -> ThemeOwnershipStatus.LOCKED
    }

    val cardRimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (isActive) 0.45f else 0.22f),
            theme.previewPrimary.copy(alpha = if (isActive) 0.95f else 0.48f),
            theme.previewSecondary.copy(alpha = if (isActive) 0.85f else 0.28f)
        )
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(theme.cardCornerRadius),
        color = theme.previewSurface,
        border = BorderStroke(
            width = if (isActive) 2.dp else theme.cardBorderWidth.coerceAtLeast(1.dp),
            brush = cardRimBrush
        ),
        shadowElevation = if (isActive) 8.dp else 3.dp
    ) {
        if (isCompactGrid && !theme.isFree) {
            Column(modifier = Modifier.padding(10.dp)) {
                // Collector artwork showcase: ambient themed stage + centered 9:16 mini-screen mockup
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(theme.cardCornerRadius.coerceAtMost(14.dp)))
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    theme.previewPrimary.copy(alpha = 0.24f),
                                    theme.previewBackground
                                )
                            )
                        )
                        .border(
                            width = 0.7.dp,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(theme.cardCornerRadius.coerceAtMost(14.dp))
                        )
                        .clickable(onClick = onPreview)
                ) {
                    // Centered 9:16 miniature Filate phone preview showing 100% of Home Screen layout
                    val phoneShape = RoundedCornerShape(13.dp)
                    Surface(
                        shape = phoneShape,
                        color = theme.previewBackground,
                        border = BorderStroke(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.36f),
                                    theme.previewPrimary.copy(alpha = 0.70f),
                                    theme.previewSecondary.copy(alpha = 0.38f)
                                )
                            )
                        ),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(92.dp)
                            .height(160.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            ThemeBackdrop(theme = theme, isDark = true, isThumbnail = true)

                            // Miniature Filate Home Screen mockup cards
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // 1. Mini Top Bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(theme.previewSurface.copy(alpha = 0.9f))
                                )

                                // 2. Mini Storage Card
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = theme.previewSurface.copy(alpha = 0.85f),
                                    modifier = Modifier.fillMaxWidth().height(26.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(theme.previewPrimary)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Box(modifier = Modifier.width(30.dp).height(2.5.dp).clip(CircleShape).background(theme.previewOnSurface))
                                            Box(modifier = Modifier.width(20.dp).height(2.dp).clip(CircleShape).background(theme.previewPrimary))
                                        }
                                    }
                                }

                                // 3. Mini Categories Grid (3x2)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    repeat(2) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            repeat(3) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(16.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(theme.previewSurface.copy(alpha = 0.8f))
                                                )
                                            }
                                        }
                                    }
                                }

                                // 4. Mini Tools Grid (4x2)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    repeat(2) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            repeat(4) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(14.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(theme.previewPrimary.copy(alpha = 0.25f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Premium Crown / Status badge in top-right
                    Surface(
                        shape = CircleShape,
                        color = when (ownership) {
                            ThemeOwnershipStatus.OWNED_PERMANENTLY -> Color(0xFF10B981)
                            ThemeOwnershipStatus.FREE -> theme.previewPrimary
                            else -> Color(0xFFF3C64F)
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        when (ownership) {
                            ThemeOwnershipStatus.OWNED_PERMANENTLY -> {
                                Text(
                                    text = "OWNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF042217),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            ThemeOwnershipStatus.FREE -> {
                                Text(
                                    text = "FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier.size(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = "Pro Theme",
                                        tint = Color.Black,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(9.dp))

                Text(
                    text = theme.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = theme.previewOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                when {
                    isActive -> {
                        Button(
                            onClick = onApply,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.previewPrimary.copy(alpha = 0.22f),
                                contentColor = theme.previewPrimary
                            ),
                            border = BorderStroke(1.dp, theme.previewPrimary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = theme.previewPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Active",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = theme.previewPrimary
                                )
                            }
                        }
                    }
                    isUnlocked -> {
                        Button(
                            onClick = onApply,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.previewPrimary,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            Text("Apply", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = onGoPro,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF3C64F),
                                    contentColor = Color(0xFF1A1200)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = "Free with Pro",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Pro", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                            }
                            Button(
                                onClick = onPurchase,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.previewPrimary,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .height(36.dp)
                            ) {
                                Text("₹${theme.priceInr}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedButton(
                    onClick = onPreview,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, theme.previewPrimary.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = theme.previewOnSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = theme.previewPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        } else {
            // 1x1 Free Theme Card ("Accent Colors" + 5 swatches)
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (theme.isFree) "Accent Colors" else theme.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = theme.previewOnSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!theme.isFree) {
                            OutlinedButton(
                                onClick = onPreview,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, theme.previewPrimary.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = theme.previewOnSurface
                                ),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = theme.previewPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Preview",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (isActive) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = theme.previewPrimary.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = theme.previewPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.previewPrimary
                                    )
                                }
                            }
                        } else if (isUnlocked) {
                            Button(
                                onClick = onApply,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.previewPrimary,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Apply", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 5 Accent Colors inside the 1x1 Free Theme card
                if (theme.isFree && freeAccentColors.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        freeAccentColors.take(5).forEach { accent ->
                            val isAccentSelected = selectedAccent == accent
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(accent.primaryColor))
                                    .then(
                                        if (isAccentSelected) Modifier.border(2.5.dp, theme.previewOnSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onSelectAccent(accent) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isAccentSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = accent.displayName,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
