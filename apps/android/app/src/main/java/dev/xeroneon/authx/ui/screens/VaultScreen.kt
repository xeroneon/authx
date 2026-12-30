package dev.xeroneon.authx.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import dev.xeroneon.authx.ui.components.AxAddButton
import dev.xeroneon.authx.ui.components.AxBarcode
import dev.xeroneon.authx.ui.components.AxButton
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.IssuerBadgeTile
import dev.xeroneon.authx.ui.components.VaultMark
import dev.xeroneon.authx.ui.theme.AxCutSmall
import dev.xeroneon.authx.ui.theme.AxCutTiny
import dev.xeroneon.authx.ui.theme.AxMono
import dev.xeroneon.authx.ui.theme.AxSans
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axField
import dev.xeroneon.authx.ui.theme.axTopCutShadow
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
    val colors = LocalAx.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .axField(colors),
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VaultMark(Modifier.size(42.dp), cut = 8.dp)
                Column(Modifier.padding(start = 9.dp).weight(1f)) {
                    Text(
                        text = "AUTHX",
                        fontFamily = AxSans,
                        fontWeight = FontWeight.Black,
                        fontSize = 25.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.9).sp,
                        color = colors.text,
                    )
                    Text(
                        text = "${allAccounts.size} ACCOUNT${if (allAccounts.size == 1) "" else "S"} / UNLOCKED",
                        style = AxTypography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                GlyphButton(
                    kind = GlyphKind.Settings,
                    contentDescription = "Settings",
                    onClick = { controller.openSettings() },
                    tint = colors.textMuted,
                )
                GlyphButton(
                    kind = GlyphKind.Lock,
                    contentDescription = "Lock vault",
                    onClick = { controller.lock() },
                    tint = colors.textMuted,
                )
                AxAddButton(onClick = { controller.openAdd() })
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
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VaultMark(Modifier.size(96.dp), cut = 14.dp)
                    Text(
                        text = "NO ACCOUNTS YET",
                        style = AxTypography.headlineMedium,
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 22.dp),
                    )
                    Text(
                        text = "Add your first account — paste a Base32 secret or an otpauth:// link.",
                        style = AxTypography.bodyMedium,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    AxButton(
                        label = "Add account",
                        onClick = { controller.openAdd() },
                        modifier = Modifier.padding(top = 22.dp).width(220.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 5.dp)
                        .height(46.dp)
                        .clip(AxCutSmall)
                        .background(colors.surface)
                        .border(1.2.dp, colors.borderStrong, AxCutSmall)
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(GlyphKind.Search, tint = colors.textMuted, size = 17.dp)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "SEARCH ACCOUNTS",
                                    style = AxTypography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.textMuted,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = AxMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.6.sp,
                                    color = colors.text,
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Search accounts" },
                            )
                        }
                    }
                }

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
                            style = AxTypography.titleLarge,
                            color = colors.text,
                        )
                        TextButton(onClick = { query = ""; selectedFolder = null }) {
                            Text("Clear search", style = AxTypography.labelLarge, color = colors.accent)
                        }
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .padding(top = 8.dp),
                    ) {
                        val idealHeight = 31.dp + 12.dp + visible.fold(0.dp) { acc, account ->
                            acc + if (account.isHotp) 116.dp else 71.dp
                        }
                        val slabHeight = minOf(idealHeight, maxHeight)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(slabHeight)
                                .axTopCutShadow(colors, cut = 18.dp, x = 4.dp, y = 4.dp)
                                .clip(CutCornerShape(topEnd = 18.dp))
                                .background(colors.slab),
                        ) {
                            Box(Modifier.fillMaxWidth().height(3.dp).background(colors.signal))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(top = 7.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(5.dp).background(colors.signal))
                                Text(
                                    text = "LIVE CODES / TAP TO COPY",
                                    style = AxTypography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.signal,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "%02d SHOWN / %02d".format(visible.size, allAccounts.size),
                                    style = AxTypography.labelSmall.copy(fontSize = 9.sp),
                                    color = colors.onSlabMuted,
                                    maxLines = 1,
                                )
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentPadding = PaddingValues(bottom = 14.dp),
                            ) {
                                itemsIndexed(visible, key = { _, account -> account.id }) { index, account ->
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
                                    AccountRow(
                                        account = account,
                                        code = code,
                                        hidden = hidden,
                                        periodMs = periodMs,
                                        periodIndex = periodIndex,
                                        secondsLeft = secondsLeft,
                                        copied = copiedId == account.id,
                                        first = index == 0,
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).background(colors.signal))
                    Text(
                        text = "LOCAL VAULT / AES-256-GCM",
                        style = AxTypography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    AxBarcode(Modifier.width(64.dp).height(16.dp), color = colors.textMuted)
                    Text(
                        text = "NO. 001",
                        style = AxTypography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoTimeWarning() {
    val colors = LocalAx.current
    Surface(
        shape = AxCutSmall,
        color = colors.dangerSoft,
        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 4.dp),
    ) {
        Text(
            text = "Automatic date & time is off — codes may be wrong if this device's clock drifts.",
            style = AxTypography.bodySmall,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun BackupNudge(text: String, onClick: () -> Unit) {
    val colors = LocalAx.current
    Surface(
        onClick = onClick,
        shape = AxCutSmall,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.borderStrong),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).background(colors.signal))
            Text(
                text = text,
                style = AxTypography.bodySmall,
                color = colors.text,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            Glyph(GlyphKind.ChevronRight, tint = colors.textMuted, size = 14.dp)
        }
    }
}

@Composable
private fun FolderChips(folders: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    val colors = LocalAx.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
    val colors = LocalAx.current
    Box(
        modifier = Modifier
            .height(42.dp)
            .clip(AxCutTiny)
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(31.dp)
                .clip(AxCutTiny)
                .background(if (selected) colors.accent else colors.surface)
                .border(1.1.dp, if (selected) colors.accent else colors.borderStrong, AxCutTiny)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.uppercase(),
                style = AxTypography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (selected) colors.onAccent else colors.textMuted,
                maxLines = 1,
            )
        }
    }
}

/** Small quiet pill on the ink receipt slab. */
@Composable
private fun SlabPill(text: String, quiet: Boolean = false, onSignal: Boolean = false) {
    val colors = LocalAx.current
    val bg = when {
        onSignal -> colors.slab
        quiet -> Color.Transparent
        else -> colors.signal.copy(alpha = 0.16f)
    }
    val fg = when {
        onSignal -> colors.signal
        quiet -> colors.onSlabMuted
        else -> colors.signal
    }
    Box(
        modifier = Modifier
            .clip(AxCutTiny)
            .background(bg)
            .padding(horizontal = if (quiet) 0.dp else 5.dp, vertical = if (quiet) 0.dp else 3.dp),
    ) {
        Text(
            text = text.uppercase(),
            style = AxTypography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp),
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Smooth per-row TOTP drain line. A linear [Animatable] runs from the current remaining
 * fraction to 0 over exactly the remaining milliseconds (restarting at each period boundary
 * driven by [periodIndex]), so the bar glides at display refresh rate instead of stepping.
 */
@Composable
private fun TotpProgressRail(
    periodMs: Long,
    periodIndex: Long,
    onSignal: Boolean,
    modifier: Modifier = Modifier,
) {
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
    val colors = LocalAx.current
    val fill = if (onSignal) colors.onSignal else colors.signal
    val track = if (onSignal) colors.onSignal.copy(alpha = 0.20f) else colors.onSlab.copy(alpha = 0.18f)
    Canvas(modifier) {
        drawRect(color = track, topLeft = Offset.Zero, size = Size(size.width, size.height))
        val fraction = progress.value.coerceIn(0f, 1f)
        if (fraction > 0.001f) {
            drawRect(color = fill, topLeft = Offset.Zero, size = Size(size.width * fraction, size.height))
        }
    }
}

@Composable
private fun AccountRow(
    account: VaultAccount,
    code: String,
    hidden: Boolean,
    periodMs: Long,
    periodIndex: Long,
    secondsLeft: Int,
    copied: Boolean,
    first: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onNextCode: () -> Unit,
) {
    val colors = LocalAx.current
    val badge = remember(account.issuer, account.label) { IssuerBadges.badgeFor(account.issuer, account.label) }
    val topMeta = remember(account.issuer, account.label, account.folder) {
        buildList {
            add(account.title())
            if (account.folder.trim().isNotEmpty()) add(account.folder.trim())
        }.joinToString(" / ").uppercase()
    }
    val labelLine = remember(account.issuer, account.label) { account.subtitle() }
    val fg = if (copied) colors.onSignal else colors.onSlab
    val codeColor = when {
        copied -> colors.onSignal
        hidden -> colors.onSlabMuted
        else -> colors.onSlab
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (copied) colors.signal else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        if (!first) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(if (copied) colors.signal.copy(alpha = 0.2f) else colors.slabLine),
            )
        }
        Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IssuerBadgeTile(badge = badge, size = 32.dp, inverted = copied)
                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                    Text(
                        text = topMeta,
                        style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp),
                        color = if (copied) colors.onSignal else colors.signal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (labelLine.isNotBlank()) {
                        Text(
                            text = labelLine,
                            style = AxTypography.titleSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (hidden) PrivacyMode.maskCode(account.digits) else CodeFormat.format(code),
                        style = TextStyle(
                            fontFamily = AxMono,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp,
                        ),
                        color = codeColor,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    when {
                        hidden -> SlabPill("Tap to reveal", quiet = !copied, onSignal = copied)
                        copied -> SlabPill("Copied", onSignal = true)
                        !account.isHotp -> SlabPill("${secondsLeft}s", quiet = true)
                        else -> Unit
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp),
                ) {
                    Glyph(
                        kind = GlyphKind.Pencil,
                        tint = if (copied) colors.onSignal else colors.onSlabMuted,
                        size = 19.dp,
                        modifier = Modifier.semantics { contentDescription = "Edit ${account.title()}" },
                    )
                }
            }
            if (!account.isHotp) {
                TotpProgressRail(
                    periodMs = periodMs,
                    periodIndex = periodIndex,
                    onSignal = copied,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 4.dp)
                        .height(2.dp),
                )
            }
        }
        if (account.isHotp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 53.dp, end = 12.dp).padding(bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SlabPill("HOTP · Counter ${account.counter}", quiet = !copied, onSignal = copied)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(AxCutTiny)
                        .clickable(onClick = onNextCode)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "NEXT CODE →",
                        style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp),
                        color = if (copied) colors.onSignal else colors.signal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
