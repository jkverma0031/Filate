package com.chiezy.filemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val UnifiedDialogPanel = Color(0xFF13151D)
private val UnifiedDialogSurface = Color(0xFF1D202B)
private val UnifiedDialogAccent = Color(0xFF38BDF8)

/**
 * Shared consistent Save / Export dialog used across Image Editor and PDF Studio
 * so saving feels identical across Filate's creation tools.
 */
@Composable
fun UnifiedSaveDialog(
    title: String,
    fileNameLabel: String,
    fileName: String,
    onFileNameChange: (String) -> Unit,
    destinationDisplay: String,
    onChangeDestination: () -> Unit,
    isSaving: Boolean = false,
    primaryButtonLabel: String = "Save as Copy",
    onPrimarySave: () -> Unit,
    secondaryButtonLabel: String? = null,
    onSecondarySave: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = UnifiedDialogPanel,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(text = title, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = onFileNameChange,
                    label = { Text(fileNameLabel, color = Color.White.copy(alpha = 0.72f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = UnifiedDialogAccent,
                        focusedBorderColor = UnifiedDialogAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.34f),
                        focusedContainerColor = UnifiedDialogSurface,
                        unfocusedContainerColor = UnifiedDialogSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = UnifiedDialogSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save Location",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                            Text(
                                text = destinationDisplay,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onChangeDestination, enabled = !isSaving) {
                            Text("Change", color = UnifiedDialogAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (secondaryButtonLabel != null && onSecondarySave != null) {
                    OutlinedButton(
                        onClick = onSecondarySave,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(secondaryButtonLabel, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPrimarySave,
                enabled = fileName.isNotBlank() && !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = UnifiedDialogAccent,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = if (isSaving) "Saving..." else primaryButtonLabel,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel", color = Color.White.copy(alpha = 0.72f))
            }
        }
    )
}
