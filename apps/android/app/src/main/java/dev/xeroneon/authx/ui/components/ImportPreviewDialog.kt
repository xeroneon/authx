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
import dev.xeroneon.authx.ui.theme.AxCut
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx

/**
 * Shared import-preview dialog (rendered from AuthXApp so it works over Settings, the vault
 * list, Add-account paste, or QR scanning). Nothing is written until the user confirms.
 */
@Composable
fun ImportPreviewDialog(controller: AuthXController) {
    val preview = controller.importPreview ?: return
    val colors = LocalAx.current
    val noun = if (preview.newCount == 1) "account" else "accounts"
    AlertDialog(
        onDismissRequest = { if (controller.busyLabel == null) controller.cancelImportPreview() },
        shape = AxCut,
        containerColor = colors.surface,
        titleContentColor = colors.text,
        textContentColor = colors.textMuted,
        title = { Text("Import preview", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    text = buildString {
                        append("${preview.newCount} new $noun will be imported")
                        if (preview.duplicateCount > 0) {
                            append(" · ${preview.duplicateCount} already in your vault")
                        }
                    },
                    style = AxTypography.bodyMedium,
                    color = colors.text,
                )
                if (preview.sampleTitles.isNotEmpty()) {
                    Text(
                        text = "NEW ACCOUNTS",
                        style = AxTypography.labelSmall,
                        color = colors.signal.let { if (colors.dark) it else colors.accent },
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    preview.sampleTitles.forEach { title ->
                        Text(
                            text = "— $title",
                            style = AxTypography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                    val more = preview.newCount - preview.sampleTitles.size
                    if (more > 0) {
                        Text(
                            text = "…and $more more",
                            style = AxTypography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                preview.note?.let { note ->
                    Text(
                        text = note,
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Text(
                    text = "Nothing changes until you tap Import.",
                    style = AxTypography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { controller.confirmImportPreview() },
                enabled = controller.busyLabel == null,
            ) { Text("Import ${preview.newCount}", style = AxTypography.labelLarge, color = colors.accent) }
        },
        dismissButton = {
            TextButton(
                onClick = { controller.cancelImportPreview() },
                enabled = controller.busyLabel == null,
            ) { Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted) }
        },
    )
}
