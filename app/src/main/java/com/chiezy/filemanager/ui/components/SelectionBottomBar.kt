package com.chiezy.filemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.R

@Composable
fun SelectionBottomBar(
    selectedCount: Int,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onMoveToPrivate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onCompress: () -> Unit,
    onProperties: () -> Unit,
    onPin: () -> Unit = {},
    isPinned: Boolean = false,
    onExtract: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMoreMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding()
        ) {
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomBarActionItem(
                    icon = Icons.Rounded.ContentCopy,
                    label = stringResource(R.string.action_copy),
                    onClick = onCopy
                )

                BottomBarActionItem(
                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                    label = stringResource(R.string.action_move),
                    onClick = onMove
                )

                BottomBarActionItem(
                    icon = Icons.Rounded.Lock,
                    label = stringResource(R.string.action_private),
                    onClick = onMoveToPrivate
                )

                BottomBarActionItem(
                    icon = Icons.Rounded.Share,
                    label = stringResource(R.string.action_share),
                    onClick = onShare
                )

                BottomBarActionItem(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.action_delete),
                    onClick = onDelete
                )

                Box {
                    BottomBarActionItem(
                        icon = Icons.Rounded.MoreVert,
                        label = stringResource(R.string.action_more),
                        onClick = { showMoreMenu = true }
                    )

                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                    ) {
                        if (onExtract != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_extract_zip)) },
                                onClick = {
                                    showMoreMenu = false
                                    onExtract()
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Unarchive, contentDescription = null)
                                }
                            )
                        }

                        if (selectedCount == 1) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_rename)) },
                                onClick = {
                                    showMoreMenu = false
                                    onRename()
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null)
                                }
                            )
                        }

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_compress_zip)) },
                            onClick = {
                                showMoreMenu = false
                                onCompress()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null)
                            }
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(if (isPinned) R.string.action_unpin_home else R.string.action_pin_home)) },
                            onClick = {
                                showMoreMenu = false
                                onPin()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.PushPin, contentDescription = null)
                            }
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_properties)) },
                            onClick = {
                                showMoreMenu = false
                                onProperties()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Info, contentDescription = null)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBarActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
