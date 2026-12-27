package dev.xeroneon.authx.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.xeroneon.authx.AuthXController

/**
 * Shared import-preview dialog (rendered from AuthXApp so it works over Settings, the vault
 * list, Add-account paste, or QR scanning). Nothing is written until the user confirms.
 */
@Composable
fun ImportPreviewDialog(controller: AuthXController) {
    val preview = controller.importPreview ?: return
    val noun = if (preview.newCount == 1) "account" else "accounts"
    AlertDialog(
        onDismissRequest = { if (controller.busyLabel == null) controller.cancelImportPreview() },
        title = { Text("Import preview") },
        text = {
            Column {
                Text(
                    text = buildString {
                        append("${preview.newCount} new $noun will be imported")
                        if (preview.duplicateCount > 0) {
                            append(" · ${preview.duplicateCount} already in your vault")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (preview.sampleTitles.isNotEmpty()) {
                    Text(
                        text = "New accounts",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    preview.sampleTitles.forEach { title ->
                        Text(
                            text = "• $title",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    val more = preview.newCount - preview.sampleTitles.size
                    if (more > 0) {
                        Text(
                            text = "…and $more more",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                preview.note?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Text(
                    text = "Nothing changes until you tap Import.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { controller.confirmImportPreview() },
                enabled = controller.busyLabel == null,
            ) { Text("Import ${preview.newCount}") }
        },
        dismissButton = {
            TextButton(
                onClick = { controller.cancelImportPreview() },
                enabled = controller.busyLabel == null,
            ) { Text("Cancel") }
        },
    )
}
