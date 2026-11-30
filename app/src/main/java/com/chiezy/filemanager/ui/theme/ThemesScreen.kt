package com.chiezy.filemanager.ui.theme

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.billing.BillingManager
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import com.chiezy.filemanager.ui.components.DesignerThemeCard
import com.chiezy.filemanager.ui.components.ThemePreviewDialog
import kotlinx.coroutines.launch

private enum class ProThemeFilter(val label: String) {
    ALL("All"),
    OWNED("Owned"),
    WITH_PRO("With Pro"),
    LOCKED("Locked")
}

private val FREE_ACCENT_COLORS = listOf(
    AccentColor.OCEAN_BLUE,
    AccentColor.EMERALD_GREEN,
    AccentColor.SUNSET_ORANGE,
    AccentColor.ROYAL_PURPLE,
    AccentColor.CRIMSON_RED
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemesScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { ThemePreferences.getInstance(context) }

    val themeConfig by prefs.themeConfigFlow.collectAsStateWithLifecycle(initialValue = ThemeConfig())
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var proFilter by remember { mutableStateOf(ProThemeFilter.ALL) }
    var previewingTheme by remember { mutableStateOf<DesignerTheme?>(null) }
    val systemDark = isSystemInDarkTheme()
    val currentAppIsDark = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val freeTheme = DesignerTheme.CLASSIC
    val proThemes = remember(proFilter, subscriptionState) {
        DesignerTheme.entries.filter { !it.isFree }.filter { theme ->
            val isOwned = subscriptionState.purchasedThemeIds.contains(theme.id)
            when (proFilter) {
                ProThemeFilter.ALL -> true
                ProThemeFilter.OWNED -> isOwned
                ProThemeFilter.WITH_PRO -> !isOwned && subscriptionState.isProActive
                ProThemeFilter.LOCKED -> !isOwned && !subscriptionState.isProActive
            }
        }
    }

    Scaffold(
        topBar = {
            val isProActiveTheme = themeConfig.designerTheme != DesignerTheme.CLASSIC
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Themes Store", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isProActiveTheme) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Theme Mode (Light / Dark / System) ──
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Appearance Mode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                }
                                FilterChip(
                                    selected = themeConfig.themeMode == mode,
                                    onClick = { scope.launch { prefs.updateThemeMode(mode) } },
                                    label = { Text(mode.displayName.substringBefore(" ")) },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // ── Premium Themes (2x2 Grid + Ownership Sorting) ──
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Designer Themes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ProThemeFilter.entries) { filter ->
                            FilterChip(
                                selected = proFilter == filter,
                                onClick = { proFilter = filter },
                                label = { Text(filter.label) }
                            )
                        }
                    }
                }
            }

            if (proThemes.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when (proFilter) {
                                ProThemeFilter.OWNED -> "No permanently owned themes yet."
                                ProThemeFilter.WITH_PRO -> "No themes unlocked via Pro subscription."
                                ProThemeFilter.LOCKED -> "All Pro themes are unlocked!"
                                ProThemeFilter.ALL -> "No Pro themes available."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(proThemes.chunked(2)) { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowThemes.forEach { theme ->
                            val isOwned = subscriptionState.purchasedThemeIds.contains(theme.id)
                            val isUnlocked = subscriptionState.isThemeUnlocked(theme)
                            val isActive = themeConfig.designerTheme == theme
                            DesignerThemeCard(
                                theme = theme,
                                isActive = isActive,
                                isUnlocked = isUnlocked,
                                isProActive = subscriptionState.isProActive,
                                isPermanentlyOwned = isOwned,
                                isCompactGrid = true,
                                onPreview = { previewingTheme = theme },
                                onApply = {
                                    scope.launch {
                                        if (isActive) {
                                            prefs.updateDesignerTheme(DesignerTheme.CLASSIC)
                                            Toast.makeText(context, "Theme unapplied (Classic theme restored)", Toast.LENGTH_SHORT).show()
                                        } else {
                                            prefs.updateDesignerTheme(theme)
                                            Toast.makeText(context, "Applied ${theme.displayName}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onPurchase = {
                                    if (activity != null) {
                                        BillingManager.launchThemePurchase(activity, theme)
                                    }
                                },
                                onGoPro = onNavigateToPremium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowThemes.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    previewingTheme?.let { previewTheme ->
        ThemePreviewDialog(
            theme = previewTheme,
            initialIsDark = currentAppIsDark,
            isUnlocked = subscriptionState.isThemeUnlocked(previewTheme),
            isActive = themeConfig.designerTheme == previewTheme,
            isProActive = subscriptionState.isProActive,
            onDismiss = { previewingTheme = null },
            onApply = {
                val isCurrentlyActive = themeConfig.designerTheme == previewTheme
                previewingTheme = null
                scope.launch {
                    if (isCurrentlyActive) {
                        prefs.updateDesignerTheme(DesignerTheme.CLASSIC)
                        Toast.makeText(context, "Theme unapplied (Classic theme restored)", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.updateDesignerTheme(previewTheme)
                        Toast.makeText(context, "Applied ${previewTheme.displayName}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onPurchase = {
                if (activity != null) {
                    BillingManager.launchThemePurchase(activity, previewTheme)
                }
            },
            onGoPro = {
                previewingTheme = null
                onNavigateToPremium()
            }
        )
    }
}
