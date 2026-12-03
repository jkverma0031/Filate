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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.BrandingWatermark
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.billing.BillingManager
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.tools.model.ToolCategory
import com.chiezy.filemanager.tools.model.ToolRegistry
import com.chiezy.filemanager.ui.components.ToolUnlockSheet
import com.chiezy.filemanager.ui.theme.LocalThemeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllToolsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit,
    onLaunchTool: (AppTool) -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    val toolProducts by BillingManager.toolProducts.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ToolCategory?>(null) }
    var lockedToolForSheet by remember { mutableStateOf<AppTool?>(null) }
    var isGridView by remember { mutableStateOf(true) }

    val activeTools = remember { ToolRegistry.allTools }
    val activeCategories = remember { ToolCategory.entries }

    val filteredTools = remember(searchQuery, activeTools) {
        if (searchQuery.isBlank()) {
            activeTools
        } else {
            val q = searchQuery.trim().lowercase()
            activeTools.filter { tool ->
                tool.displayName.lowercase().contains(q) ||
                    tool.shortDescription.lowercase().contains(q) ||
                    tool.supportedExtensions.any { it.lowercase().contains(q) }
            }
        }
    }

    val categoriesToShow = remember(selectedCategory) {
        if (selectedCategory != null) listOf(selectedCategory!!) else activeCategories
    }

    val canvasColor = ToolStudioColors.canvasBg
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    Scaffold(
        containerColor = canvasColor,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Tools Suite",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeTools.size} offline tools · Instant processing",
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
                actions = {
                    IconButton(onClick = { isGridView = !isGridView }) {
                        Icon(
                            imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = if (isGridView) "List View" else "Grid View"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = canvasColor)
            )
        },
        bottomBar = bottomBar
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tools by name, description or ext...", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${filteredTools.size})", fontWeight = FontWeight.Bold) }
                    )
                }
                items(activeCategories) { cat ->
                    val count = remember(cat, filteredTools) { filteredTools.count { it.category == cat } }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text("${cat.displayName} ($count)") }
                    )
                }
            }

            if (isGridView) {
                // ── DEFAULT: 2-Column Grid Layout ──
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    categoriesToShow.forEach { category ->
                        val tools = filteredTools.filter { it.category == category }
                        if (tools.isNotEmpty()) {
                            item(span = { GridItemSpan(2) }, key = "grid_header_${category.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(category),
                                        contentDescription = null,
                                        tint = categoryColor(category),
                                        modifier = Modifier.size(20.dp)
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

                                ToolGridCard(
                                    tool = tool,
                                    accent = categoryColor(category),
                                    icon = toolIcon(tool),
                                    isUnlocked = isUnlocked,
                                    isOwnedPermanently = isOwned,
                                    isProActive = subscriptionState.isProActive,
                                    priceText = priceText,
                                    onClick = { onLaunchTool(tool) }
                                )
                            }
                        }
                    }
                    item(span = { GridItemSpan(2) }) { Spacer(modifier = Modifier.height(20.dp)) }
                }
            } else {
                // ── Alternative List Layout ──
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    categoriesToShow.forEach { category ->
                        val tools = filteredTools.filter { it.category == category }
                        if (tools.isNotEmpty()) {
                            item(key = "list_header_${category.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 4.dp),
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
                                    icon = toolIcon(tool),
                                    isUnlocked = isUnlocked,
                                    isOwnedPermanently = isOwned,
                                    isProActive = subscriptionState.isProActive,
                                    priceText = priceText,
                                    onClick = { onLaunchTool(tool) }
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(20.dp)) }
                }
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

private fun toolIcon(tool: AppTool): ImageVector = when (tool) {
    AppTool.IMAGE_COMPRESS -> Icons.Rounded.PhotoSizeSelectLarge
    AppTool.IMAGE_FORMAT_CONVERTER -> Icons.Rounded.Transform
    AppTool.WORD_TO_PDF -> Icons.Rounded.Article
    AppTool.DOCX_TO_PDF -> Icons.Rounded.Description
    AppTool.PPT_TO_PDF -> Icons.Rounded.Slideshow
    AppTool.PDF_MERGE -> Icons.Rounded.MergeType
    AppTool.PDF_COMPRESSOR -> Icons.Rounded.FolderZip
    AppTool.PDF_EDITOR -> Icons.Rounded.EditNote
    AppTool.PDF_TO_IMAGES -> Icons.Rounded.PhotoLibrary
    AppTool.PDF_LOCK -> Icons.Rounded.Lock
    AppTool.PDF_UNLOCK -> Icons.Rounded.LockOpen
    AppTool.VIDEO_TO_MP3 -> Icons.Rounded.AudioFile
    AppTool.VIDEO_COMPRESSOR -> Icons.Rounded.Movie
    AppTool.SECURE_SHREDDER -> Icons.Rounded.DeleteForever
    AppTool.LOCAL_TRANSFER -> Icons.Rounded.SwapHoriz
    AppTool.QR_SCANNER -> Icons.Rounded.QrCodeScanner
}

@Composable
private fun ToolGridCard(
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
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }

                when {
                    tool.isFreeByDefault -> {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                            Text("FREE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), fontSize = 9.5.sp)
                        }
                    }
                    isOwnedPermanently -> {
                        Surface(shape = CircleShape, color = Color(0xFF10B981).copy(alpha = 0.16f)) {
                            Text("Owned", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF10B981), modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), fontSize = 9.5.sp)
                        }
                    }
                    isProActive -> {
                        Surface(shape = CircleShape, color = Color(0xFFD4AF37)) {
                            Text("PRO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Color.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), fontSize = 9.5.sp)
                        }
                    }
                    else -> {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFD4AF37).copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.8f)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = "Pro Tool",
                                    tint = Color(0xFFD4AF37),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tool.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.shortDescription,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                )
            }
        }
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
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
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
                        color = Color(0xFFD4AF37).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.8f)),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Pro Tool",
                                tint = Color(0xFFD4AF37),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: ToolCategory): ImageVector {
    return when (category) {
        ToolCategory.IMAGE -> Icons.Rounded.Image
        ToolCategory.PDF_DOCS -> Icons.Rounded.PictureAsPdf
        ToolCategory.AUDIO_VIDEO -> Icons.Rounded.Headphones
        ToolCategory.FILE_UTILITIES -> Icons.Rounded.Build
    }
}

private fun categoryColor(category: ToolCategory): Color {
    return when (category) {
        ToolCategory.IMAGE -> Color(0xFF0EA5E9)
        ToolCategory.PDF_DOCS -> Color(0xFFE53935)
        ToolCategory.AUDIO_VIDEO -> Color(0xFFD81B60)
        ToolCategory.FILE_UTILITIES -> Color(0xFF00897B)
    }
}
