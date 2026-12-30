package dev.xeroneon.authx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.core.AboutInfo
import dev.xeroneon.authx.platform.ClipboardSupport
import dev.xeroneon.authx.ui.components.AxMonoFooter
import dev.xeroneon.authx.ui.components.AxSectionCard
import dev.xeroneon.authx.ui.components.PaperHeaderRule
import dev.xeroneon.authx.ui.components.PaperScreenHeader
import dev.xeroneon.authx.ui.components.VaultMark
import dev.xeroneon.authx.ui.theme.AxMono
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axField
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
    val colors = LocalAx.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .axField(colors)
            .systemBarsPadding(),
    ) {
        PaperScreenHeader(
            title = "About & licenses",
            subtitle = "AUTHX ${BuildConfig.VERSION_NAME} / LOCAL ONLY",
            onBack = { controller.closeAbout() },
        )
        PaperHeaderRule()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 13.dp)
                .padding(top = 10.dp, bottom = 24.dp),
        ) {
            AxSectionCard("AuthX") {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VaultMark(Modifier.size(46.dp), cut = 8.dp)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text("AUTHX", style = AxTypography.headlineMedium, color = colors.text)
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                style = AxTypography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = AboutInfo.DESCRIPTION,
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }

            AxSectionCard("Privacy", modifier = Modifier.padding(top = 9.dp)) {
                Text(
                    text = AboutInfo.PRIVACY_LINE,
                    style = AxTypography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }

            AxSectionCard("License", modifier = Modifier.padding(top = 9.dp)) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Text(
                        text = AboutInfo.LICENSE_NAME,
                        style = AxTypography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                    )
                    Text(
                        text = "AuthX is free software: you may redistribute it and/or modify it under the terms of the AGPL. It comes with no warranty.",
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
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
            }

            AxSectionCard("Credits", modifier = Modifier.padding(top = 9.dp)) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Text(
                        text = AboutInfo.SIMPLE_ICONS_CREDIT,
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                    )
                    Text(
                        text = "Built with open-source libraries including Kotlin, Jetpack Compose, AndroidX CameraX, ZXing and Bouncy Castle. Full notices in CREDITS.md and the source tree.",
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            AxSectionCard("Source code", modifier = Modifier.padding(top = 9.dp)) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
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

            AxMonoFooter(
                left = "Local-only vault / No. 001",
                right = "Paper Signal",
                modifier = Modifier.padding(top = 14.dp, start = 3.dp, end = 3.dp),
            )
        }
    }
}

@Composable
private fun CopyableUrlRow(url: String, copied: Boolean, onCopy: () -> Unit) {
    val colors = LocalAx.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionContainer(Modifier.weight(1f)) {
            Text(
                text = url,
                style = AxTypography.labelSmall.copy(
                    fontFamily = AxMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                ),
                color = colors.accent,
            )
        }
        TextButton(
            onClick = onCopy,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
        ) {
            Text(
                text = if (copied) "Copied" else "Copy",
                style = AxTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
            )
        }
    }
}
