package com.chiezy.filemanager.tools.ui

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.billing.BillingManager
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.tools.model.ToolCategory
import com.chiezy.filemanager.tools.model.ToolRegistry
import com.chiezy.filemanager.ui.components.ToolUnlockSheet
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.ui.theme.shortListStretch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllToolsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit,
    onLaunchTool: (AppTool) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    val toolProducts by BillingManager.toolProducts.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf<ToolCategory?>(null) }
    var lockedToolForSheet by remember { mutableStateOf<AppTool?>(null) }

    val activeTools = remember { ToolRegistry.allTools }
    val activeCategories = remember { ToolCategory.entries }

    val categoriesToShow = remember(selectedCategory) {
        if (selectedCategory != null) listOf(selectedCategory!!) else activeCategories
    }

    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "All Tools",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeTools.size} essential tools · ₹99 each or Pro",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Category filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${activeTools.size})") }
                    )
                }
                items(activeCategories) { cat ->
                    val count = remember(cat) { activeTools.count { it.category == cat } }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text("${cat.displayName} ($count)") }
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .shortListStretch { listState.canScrollForward || listState.canScrollBackward },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                categoriesToShow.forEach { category ->
                    val tools = activeTools.filter { it.category == category }
                    item(key = "header_${category.name}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                tint = categoryColor(category),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = category.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    items(tools, key = { it.id }) { tool ->
                        val isUnlocked = subscriptionState.isToolUnlocked(tool)
                        val isOwned = subscriptionState.isToolOwnedPermanently(tool)
                        val priceText = toolProducts[tool]?.oneTimePurchaseOfferDetails?.formattedPrice
                            ?: "₹${tool.priceInr}"

                        ToolDirectoryCard(
                            tool = tool,
                            accent = categoryColor(category),
                            icon = categoryIcon(category),
                            isUnlocked = isUnlocked,
                            isOwnedPermanently = isOwned,
                            isProActive = subscriptionState.isProActive,
                            priceText = priceText,
                            onClick = {
                                if (isUnlocked) {
                                    onLaunchTool(tool)
                                } else {
                                    lockedToolForSheet = tool
                                }
                            }
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    lockedToolForSheet?.let { tool ->
        val priceText = toolProducts[tool]?.oneTimePurchaseOfferDetails?.formattedPrice
        ToolUnlockSheet(
            tool = tool,
            toolPriceText = priceText,
            onPurchaseTool = {
                val activity = context as? Activity
                if (activity != null) {
                    BillingManager.launchToolPurchase(activity, tool)
                } else {
                    Toast.makeText(context, "Unable to start purchase", Toast.LENGTH_SHORT).show()
                }
                lockedToolForSheet = null
            },
            onGoPro = {
                lockedToolForSheet = null
                onNavigateToPremium()
            },
            onDismiss = { lockedToolForSheet = null }
        )
    }
}

@Composable
private fun ToolDirectoryCard(
    tool: AppTool,
    accent: Color,
    icon: ImageVector,
    isUnlocked: Boolean,
    isOwnedPermanently: Boolean,
    isProActive: Boolean,
    priceText: String,
    onClick: () -> Unit
) {
    val themeStyle = LocalThemeStyle.current

    Surface(
        onClick = onClick,
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(themeStyle.iconContainerShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tool.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            when {
                tool.isFreeByDefault -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "FREE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                isOwnedPermanently -> {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF10B981).copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(13.dp))
                            Text(
                                text = "Owned",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF10B981)
                            )
                        }
                    }
                }
                isProActive -> {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFD4AF37)
                    ) {
                        Text(
                            text = "PRO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                else -> {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFD4AF37).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(12.dp))
                            Text(
                                text = priceText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD4AF37)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: ToolCategory): ImageVector = when (category) {
    ToolCategory.IMAGE -> Icons.Rounded.Image
    ToolCategory.PDF_DOCS -> Icons.Rounded.PictureAsPdf
    ToolCategory.TEXT_DATA -> Icons.Rounded.Code
    ToolCategory.AUDIO_VIDEO -> Icons.Rounded.Headphones
    ToolCategory.ARCHIVE -> Icons.Rounded.Archive
    ToolCategory.FILE_UTILITIES -> Icons.Rounded.Build
}

private fun categoryColor(category: ToolCategory): Color = when (category) {
    ToolCategory.IMAGE -> Color(0xFF8E24AA)
    ToolCategory.PDF_DOCS -> Color(0xFFE53935)
    ToolCategory.TEXT_DATA -> Color(0xFF0288D1)
    ToolCategory.AUDIO_VIDEO -> Color(0xFFD81B60)
    ToolCategory.ARCHIVE -> Color(0xFFFF9800)
    ToolCategory.FILE_UTILITIES -> Color(0xFF00897B)
}
