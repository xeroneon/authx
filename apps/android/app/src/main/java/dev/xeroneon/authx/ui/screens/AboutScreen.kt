package dev.xeroneon.authx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.core.AboutInfo
import dev.xeroneon.authx.platform.ClipboardSupport
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.theme.vaultBackground
import kotlinx.coroutines.delay

/** Version, license, credits and copyable source URLs — entirely offline. */
@Composable
fun AboutScreen(controller: AuthXController) {
    BackHandler { controller.closeAbout() }
    val context = LocalContext.current
    var copiedUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedUrl) {
        if (copiedUrl != null) {
            delay(2500)
            copiedUrl = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .vaultBackground()
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(GlyphKind.Back, "Back", onClick = { controller.closeAbout() })
            Text(
                text = "About & licenses",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 6.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AboutCard {
                Text(
                    text = "AuthX",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = AboutInfo.DESCRIPTION,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            AboutSection("Privacy")
            AboutCard {
                Text(
                    text = AboutInfo.PRIVACY_LINE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AboutSection("License")
            AboutCard {
                Text(
                    text = AboutInfo.LICENSE_NAME,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "AuthX is free software: you may redistribute it and/or modify it under the terms of the AGPL. It comes with no warranty.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                CopyableUrlRow(
                    url = AboutInfo.LICENSE_URL,
                    copied = copiedUrl == AboutInfo.LICENSE_URL,
                    onCopy = {
                        ClipboardSupport.copyText(context, "AuthX license URL", AboutInfo.LICENSE_URL)
                        copiedUrl = AboutInfo.LICENSE_URL
                    },
                )
            }

            AboutSection("Credits")
            AboutCard {
                Text(
                    text = AboutInfo.SIMPLE_ICONS_CREDIT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Built with open-source libraries including Kotlin, Jetpack Compose, AndroidX CameraX, ZXing and Bouncy Castle. Full notices in CREDITS.md and the source tree.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            AboutSection("Source code")
            AboutCard {
                CopyableUrlRow(
                    url = AboutInfo.SOURCE_URL_FORGEJO,
                    copied = copiedUrl == AboutInfo.SOURCE_URL_FORGEJO,
                    onCopy = {
                        ClipboardSupport.copyText(context, "AuthX source URL", AboutInfo.SOURCE_URL_FORGEJO)
                        copiedUrl = AboutInfo.SOURCE_URL_FORGEJO
                    },
                )
                CopyableUrlRow(
                    url = AboutInfo.SOURCE_URL_GITHUB,
                    copied = copiedUrl == AboutInfo.SOURCE_URL_GITHUB,
                    onCopy = {
                        ClipboardSupport.copyText(context, "AuthX source URL", AboutInfo.SOURCE_URL_GITHUB)
                        copiedUrl = AboutInfo.SOURCE_URL_GITHUB
                    },
                )
            }
        }
    }
}

@Composable
private fun AboutSection(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 14.dp, start = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun AboutCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) { content() }
    }
}

@Composable
private fun CopyableUrlRow(url: String, copied: Boolean, onCopy: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionContainer(Modifier.weight(1f)) {
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        TextButton(onClick = onCopy, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) {
            Text(if (copied) "Copied" else "Copy")
        }
    }
}
