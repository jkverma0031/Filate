package com.chiezy.filemanager.ui.components

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class BreadcrumbSegment(
    val name: String,
    val fullPath: String
)

@Composable
fun Breadcrumbs(
    currentPath: String,
    onSegmentClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    val segments = parsePathSegments(currentPath)

    LaunchedEffect(segments.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Row(
        modifier = modifier
            .horizontalScroll(scrollState)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        segments.forEachIndexed { index, segment ->
            val isLast = index == segments.size - 1

            Text(
                text = segment.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                color = if (isLast) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !isLast) {
                        onSegmentClick(segment.fullPath)
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )

            if (!isLast) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

fun parsePathSegments(fullPath: String): List<BreadcrumbSegment> {
    val internalRoot = Environment.getExternalStorageDirectory().absolutePath
    val segments = mutableListOf<BreadcrumbSegment>()

    if (fullPath.startsWith(internalRoot)) {
        segments.add(BreadcrumbSegment("Internal", internalRoot))
        val sub = fullPath.removePrefix(internalRoot).trim('/')
        if (sub.isNotEmpty()) {
            val parts = sub.split('/')
            var cumulative = internalRoot
            for (part in parts) {
                cumulative = "$cumulative/$part"
                segments.add(BreadcrumbSegment(part, cumulative))
            }
        }
    } else {
        val parts = fullPath.trim('/').split('/')
        var cumulative = ""
        for (part in parts) {
            cumulative = "$cumulative/$part"
            val display = if (part.isEmpty()) "Root" else part
            segments.add(BreadcrumbSegment(display, cumulative))
        }
    }
    return segments
}
