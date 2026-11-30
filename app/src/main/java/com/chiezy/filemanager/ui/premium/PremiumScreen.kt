package com.chiezy.filemanager.ui.premium

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.billing.BillingManager
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.SubscriptionPlan
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.ToolRegistry
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { ThemePreferences.getInstance(context) }

    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    val subProducts by BillingManager.subProducts.collectAsStateWithLifecycle()

    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.MONTHLY) }
    val goldAccent = Color(0xFFD4AF37)
    val solidBackground = MaterialTheme.colorScheme.surface.copy(alpha = 1f)

    // Dynamic count computation - never hardcode numbers!
    val totalToolsCount = remember { ToolRegistry.allTools.size }
    val dynamicToolsLabel = remember(totalToolsCount) {
        val rounded = (totalToolsCount / 5) * 5
        if (rounded > 0) "${rounded}+" else "${totalToolsCount}+"
    }

    val totalThemesCount = remember { DesignerTheme.entries.size }
    val dynamicThemesLabel = remember(totalThemesCount) {
        val rounded = (totalThemesCount / 5) * 5
        if (rounded > 0) "${rounded}+" else "${totalThemesCount}+"
    }

    Scaffold(
        containerColor = solidBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text("Filate Pro", fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { BillingManager.restorePurchases(context) }) {
                        Text("Restore", style = MaterialTheme.typography.labelLarge)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = solidBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ── Hero Section ──
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = goldAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.5.dp, goldAccent.copy(alpha = 0.6f)),
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = goldAccent,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = goldAccent
                    ) {
                        Text(
                            text = if (subscriptionState.isProActive) "PRO ACTIVE" else "3-DAY FREE TRIAL AVAILABLE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (subscriptionState.isProActive) "You're on Filate Pro" else "Unlock Filate Pro",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Get $dynamicToolsLabel tools, $dynamicThemesLabel designer themes & external storage support.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // ── Plan Selection Cards (Weekly ₹49, Monthly ₹179, Yearly ₹1499) ──
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubscriptionPlan.entries.forEach { plan ->
                        val isSelected = selectedPlan == plan
                        val playPrice = subProducts[plan]?.subscriptionOfferDetails
                            ?.firstOrNull()?.pricingPhases?.pricingPhaseList
                            ?.lastOrNull()?.formattedPrice ?: plan.priceDisplay

                        Surface(
                            onClick = { selectedPlan = plan },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) goldAccent.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) goldAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = plan.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (plan.badge != null) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = goldAccent
                                            ) {
                                                Text(
                                                    text = plan.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Black,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "3 days free trial, then $playPrice ${plan.periodLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = playPrice,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) goldAccent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // ── Comparison: Free vs Pro Difference ──
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Free vs Pro Comparison",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        ComparisonRow(
                            feature = "All-in-One Tools",
                            freeText = "Basic Viewers Only",
                            proText = "$dynamicToolsLabel PDF, Image & Utility Tools",
                            accent = goldAccent
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        ComparisonRow(
                            feature = "Designer Themes",
                            freeText = "Classic Theme Only",
                            proText = "All $dynamicThemesLabel Lifestyle Themes Unlocked",
                            accent = goldAccent
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        ComparisonRow(
                            feature = "Storage Access",
                            freeText = "Internal Storage",
                            proText = "All Drives (SD Card, USB OTG, External)",
                            accent = goldAccent
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        ComparisonRow(
                            feature = "Ad-Free Workspace",
                            freeText = "Standard Mode",
                            proText = "100% Ad-Free & Premium Performance",
                            accent = goldAccent
                        )
                    }
                }
            }

            // ── Detailed Pro Feature Highlights ──
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "What You Get with Pro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        CleanPerkRow(
                            icon = Icons.Rounded.Description,
                            title = "Word, DOCX & PDF Studio ($dynamicToolsLabel Tools)",
                            subtitle = "Convert Word documents, edit PDF pages, reorder images, and compress files on-device.",
                            accent = goldAccent
                        )
                        CleanPerkRow(
                            icon = Icons.Rounded.Palette,
                            title = "All $dynamicThemesLabel Pro Themes Unlocked",
                            subtitle = "Access Cat, Lofi Sunset, 8-Bit Arcade, Sakura Glass, and all future designer theme releases.",
                            accent = goldAccent
                        )
                        CleanPerkRow(
                            icon = Icons.Rounded.SdCard,
                            title = "Universal External Storage & USB Drive Support",
                            subtitle = "Seamlessly move, copy, save, and manage files across internal storage, SD cards, and multiple USB drives.",
                            accent = goldAccent
                        )
                        CleanPerkRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Complete Ad-Free Experience & Priority Updates",
                            subtitle = "Enjoy a clean, ad-free workspace with priority access to all upcoming feature additions.",
                            accent = goldAccent
                        )
                    }
                }
            }

            // ── Purchase CTA Button ──
            item {
                if (subscriptionState.isProActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Active Plan: ${subscriptionState.activePlan?.title ?: "Pro"} (${subscriptionState.activePlan?.priceDisplay ?: ""})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    prefs.cancelSubscription()
                                    Toast.makeText(
                                        context,
                                        "Subscription cancelled. Pro themes reverted unless purchased.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Cancel Subscription")
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (activity != null) {
                                    BillingManager.launchSubscriptionPurchase(activity, selectedPlan)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = goldAccent,
                                contentColor = Color.Black
                            )
                        ) {
                            Text(
                                text = "Start 3-Day Free Trial",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Cancel anytime in Google Play before the 3-day trial ends.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonRow(
    feature: String,
    freeText: String,
    proText: String,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = feature,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Free status
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Free feature",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Free: $freeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pro status
            Row(
                modifier = Modifier.weight(1.3f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Pro feature",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Pro: $proText",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CleanPerkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color
) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.15f),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}