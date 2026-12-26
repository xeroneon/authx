package dev.xeroneon.authx.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.core.CodeFormat
import dev.xeroneon.authx.core.IssuerBadges
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.filterAccounts
import dev.xeroneon.authx.core.foldersOf
import dev.xeroneon.authx.core.sortAccounts
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.IssuerBadgeTile
import dev.xeroneon.authx.ui.components.VaultMark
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
    val activeFolder = selectedFolder?.let { sel -> folders.firstOrNull { it.equals(sel, ignoreCase = true) } }
    val visible = remember(allAccounts, query, activeFolder) {
        filterAccounts(allAccounts, query, activeFolder)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VaultMark(Modifier.size(30.dp))
                Text(
                    text = "AuthX",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 10.dp).weight(1f),
                )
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

            if (allAccounts.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VaultMark(Modifier.size(56.dp))
                    Text(
                        text = "No accounts yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    Text(
                        text = "Tap + to add your first account — paste a Base32 secret or an otpauth:// link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search accounts") },
                    leadingIcon = {
                        Glyph(GlyphKind.Search, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 2.dp),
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
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(visible, key = { it.id }) { account ->
                            val epoch = if (account.isHotp) 0L else nowMillis / 1000
                            val code = remember(epoch, account.id, account.secret, account.algorithm, account.digits, account.period, account.type, account.counter) {
                                runCatching { account.codeAt(epoch) }.getOrDefault("------")
                            }
                            val periodMs = account.period.toLong().coerceAtLeast(1) * 1000L
                            val remainingMs = periodMs - (nowMillis % periodMs)
                            val progress = (remainingMs.toFloat() / periodMs.toFloat()).coerceIn(0f, 1f)
                            val secondsLeft = ((remainingMs + 999) / 1000).toInt()
                            AccountCard(
                                account = account,
                                code = code,
                                progress = progress,
                                secondsLeft = secondsLeft,
                                copied = copiedId == account.id,
                                onClick = {
                                    controller.copyCode(code)
                                    copiedId = account.id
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
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp),
    ) {
        Text(
            text = "Automatic date & time is off — codes may be wrong if this device's clock drifts.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
            .padding(top = 2.dp, bottom = 2.dp),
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
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun AccountCard(
    account: VaultAccount,
    code: String,
    progress: Float,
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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IssuerBadgeTile(badge = badge, size = 40.dp)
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Text(
                    text = CodeFormat.format(code),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                if (copied) {
                    Text(
                        text = "Copied",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                } else if (!account.isHotp) {
                    Text(
                        text = "${secondsLeft}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                }
            }
            if (account.isHotp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp),
                ) {
                    Text(
                        text = "HOTP · Counter ${account.counter}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onNextCode,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    ) {
                        Text("Next code")
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 10.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}
