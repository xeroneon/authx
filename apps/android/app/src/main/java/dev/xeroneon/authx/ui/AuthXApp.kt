package dev.xeroneon.authx.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * M0 shell: proves the native toolchain renders. The vault, account list and TOTP codes
 * arrive in M1 (see docs/PLAN.md).
 */
@Composable
fun AuthXApp() {
    Scaffold { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VaultMark(modifier = Modifier.size(88.dp))
            Text(
                text = "AuthX",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                text = "Private local authenticator\nNo account, no server — codes stay on this device",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = "M0 skeleton · vault + TOTP codes land in M1",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 28.dp),
            )
        }
    }
}

/** Ring + keyhole mark drawn with Canvas (no icon pack dependency). */
@Composable
private fun VaultMark(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.42f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = accent, radius = r, center = c, style = Stroke(width = size.minDimension * 0.07f))
        drawCircle(color = accent, radius = r * 0.28f, center = c.copy(y = c.y - r * 0.16f))
        drawLine(
            color = accent,
            start = c.copy(y = c.y - r * 0.02f),
            end = c.copy(y = c.y + r * 0.44f),
            strokeWidth = size.minDimension * 0.06f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = surface, radius = size.minDimension * 0.02f, center = c)
    }
}
