package dev.xeroneon.authx.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.core.BackupHealth
import dev.xeroneon.authx.core.CodeFormat
import dev.xeroneon.authx.core.IssuerBadges
import dev.xeroneon.authx.core.PrivacyMode
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.filterAccounts
import dev.xeroneon.authx.core.foldersOf
import dev.xeroneon.authx.core.sortAccounts
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.IssuerBadgeTile
import dev.xeroneon.authx.ui.components.VaultMark
import dev.xeroneon.authx.ui.components.authxFieldColors
import dev.xeroneon.authx.ui.theme.vaultBackground
import kotlinx.coroutines.delay

@Composable
fun VaultScreen(controller: AuthXController) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(200)
        }
    }

    var copiedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(1500)
            copiedId = null
        }
    }

    val allAccounts = remember(controller.accounts) { sortAccounts(controller.accounts) }
    val folders = remember(controller.accounts) { foldersOf(controller.accounts) }
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(controller.privacyScreen) {
        if (!controller.privacyScreen) revealed = emptySet()
    }
    val activeFolder = selectedFolder?.let { sel -> folders.firstOrNull { it.equals(sel, ignoreCase = true) } }
    val visible = remember(allAccounts, query, activeFolder) {
        filterAccounts(allAccounts, query, activeFolder)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .vaultBackground(),
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    VaultMark(Modifier.size(24.dp))
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(
                        text = "AuthX",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${allAccounts.size} account${if (allAccounts.size == 1) "" else "s"} · unlocked",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
                GlyphButton(
                    kind = GlyphKind.More,
                    contentDescription = "Settings",
                    onClick = { controller.openSettings() },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlyphButton(
                    kind = GlyphKind.Lock,
                    contentDescription = "Lock vault",
                    onClick = { controller.lock() },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (controller.autoTimeOff) {
                AutoTimeWarning()
            }
            if (allAccounts.isNotEmpty()) {
                BackupHealth.nudge(controller.lastBackupAt, nowMillis)?.let { nudge ->
                    BackupNudge(text = nudge, onClick = { controller.openSettings() })
                }
            }

            if (allAccounts.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(34.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(34.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        VaultMark(Modifier.size(56.dp))
                    }
                    Text(
                        text = "No accounts yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 22.dp),
                    )
                    Text(
                        text = "Add your first account — paste a Base32 secret or an otpauth:// link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Button(
                        onClick = { controller.openAdd() },
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                        modifier = Modifier.padding(top = 22.dp).height(50.dp),
                    ) {
                        Glyph(GlyphKind.Plus, tint = MaterialTheme.colorScheme.onPrimary, size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Add account")
                    }
                }
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search accounts", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = {
                        Glyph(GlyphKind.Search, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 19.dp)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = authxFieldColors(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp),
                )
                if (folders.isNotEmpty()) {
                    FolderChips(folders = folders, selected = activeFolder, onSelect = { selectedFolder = it })
                }
                if (visible.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No matches",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        TextButton(onClick = { query = ""; selectedFolder = null }) {
                            Text("Clear search")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visible, key = { it.id }) { account ->
                            val epoch = if (account.isHotp) 0L else nowMillis / 1000
                            val code = remember(
                                epoch, account.id, account.secret, account.algorithm,
                                account.digits, account.period, account.type, account.counter,
                            ) {
                                runCatching { account.codeAt(epoch) }.getOrDefault("------")
                            }
                            val periodMs = account.period.toLong().coerceAtLeast(1) * 1000L
                            val secondsLeft = if (account.isHotp) {
                                0
                            } else {
                                (((periodMs - nowMillis % periodMs) + 999) / 1000).toInt()
                            }
                            val periodIndex = if (account.isHotp) 0L else nowMillis / periodMs
                            val hidden = controller.privacyScreen && account.id !in revealed
                            AccountCard(
                                account = account,
                                code = code,
                                hidden = hidden,
                                periodMs = periodMs,
                                periodIndex = periodIndex,
                                secondsLeft = secondsLeft,
                                copied = copiedId == account.id,
                                onClick = {
                                    if (hidden) {
                                        revealed = revealed + account.id
                                    } else {
                                        controller.copyCode(code)
                                        copiedId = account.id
                                    }
                                },
                                onEdit = { controller.openEdit(account.id) },
                                onNextCode = { controller.advanceHotpCounter(account.id) },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { controller.openAdd() },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
                .semantics { contentDescription = "Add account" },
        ) {
            Glyph(GlyphKind.Plus, tint = LocalContentColor.current, size = 24.dp)
        }
    }
}

@Composable
private fun AutoTimeWarning() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 4.dp),
    ) {
        Text(
            text = "Automatic date & time is off — codes may be wrong if this device's clock drifts.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun BackupNudge(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun FolderChips(folders: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FolderChip(label = "All", selected = selected == null, onClick = { onSelect(null) })
        folders.forEach { folder ->
            FolderChip(
                label = folder,
                selected = folder.equals(selected, ignoreCase = true),
                onClick = { onSelect(folder) },
            )
        }
    }
}

@Composable
private fun FolderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun StatusPill(text: String, emphasized: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        contentColor = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/**
 * Smooth per-card TOTP drain line. A linear [Animatable] runs from the current remaining
 * fraction to 0 over exactly the remaining milliseconds (restarting at each period boundary
 * driven by [periodIndex]), so the bar glides at display refresh rate instead of jumping in
 * 200 ms steps.
 */
@Composable
private fun TotpProgressRail(periodMs: Long, periodIndex: Long) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(periodIndex, periodMs) {
        val now = System.currentTimeMillis()
        val remaining = (periodMs - (now % periodMs)).coerceIn(1L, periodMs)
        progress.snapTo(remaining.toFloat() / periodMs.toFloat())
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = remaining.toInt().coerceAtLeast(1), easing = LinearEasing),
        )
    }
    val accent = MaterialTheme.colorScheme.primary
    val accentSoft = accent.copy(alpha = 0.42f)
    val track = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    Canvas(Modifier.fillMaxWidth().height(5.dp)) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        val fullWidth = size.width
        drawRoundRect(color = track, cornerRadius = radius)
        val fraction = progress.value.coerceIn(0f, 1f)
        if (fraction > 0.001f) {
            val w = (fullWidth * fraction).coerceAtLeast(size.height)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(accent, accentSoft, accentSoft),
                    startX = 0f,
                    endX = fullWidth,
                ),
                topLeft = Offset.Zero,
                size = Size(w, size.height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
private fun AccountCard(
    account: VaultAccount,
    code: String,
    hidden: Boolean,
    periodMs: Long,
    periodIndex: Long,
    secondsLeft: Int,
    copied: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onNextCode: () -> Unit,
) {
    val badge = remember(account.issuer, account.label) { IssuerBadges.badgeFor(account.issuer, account.label) }
    val secondary = remember(account.issuer, account.label, account.folder) {
        buildList {
            if (account.subtitle().isNotEmpty()) add(account.subtitle())
            if (account.folder.trim().isNotEmpty()) add(account.folder.trim())
        }.joinToString(" · ")
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IssuerBadgeTile(badge = badge, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = account.title(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (secondary.isNotEmpty()) {
                        Text(
                            text = secondary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
                GlyphButton(
                    kind = GlyphKind.Pencil,
                    contentDescription = "Edit ${account.title()}",
                    onClick = onEdit,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 6.dp, top = 14.dp),
            ) {
                Text(
                    text = if (hidden) PrivacyMode.maskCode(account.digits) else CodeFormat.format(code),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.5.sp,
                    ),
                    color = when {
                        hidden -> MaterialTheme.colorScheme.onSurfaceVariant
                        copied -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f),
                )
                if (hidden) {
                    StatusPill(text = "Tap to reveal", emphasized = false)
                } else if (copied) {
                    StatusPill(text = "Copied", emphasized = true)
                } else if (!account.isHotp) {
                    StatusPill(text = "${secondsLeft}s", emphasized = false)
                }
            }
            if (account.isHotp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 10.dp),
                ) {
                    StatusPill(text = "HOTP · Counter ${account.counter}", emphasized = false)
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onNextCode,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Text("Next code", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
                TotpProgressRail(periodMs = periodMs, periodIndex = periodIndex)
            }
        }
    }
}
