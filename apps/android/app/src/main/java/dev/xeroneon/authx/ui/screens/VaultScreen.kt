package dev.xeroneon.authx.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.sortAccounts
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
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

    val accounts = remember(controller.accounts) { sortAccounts(controller.accounts) }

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

            if (accounts.isEmpty()) {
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
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(accounts, key = { it.id }) { account ->
                        val epoch = nowMillis / 1000
                        val code = remember(epoch, account.id, account.secret, account.algorithm, account.digits, account.period) {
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
                        )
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
private fun AccountCard(
    account: VaultAccount,
    code: String,
    progress: Float,
    secondsLeft: Int,
    copied: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = account.title(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (account.subtitle().isNotEmpty()) {
                        Text(
                            text = account.subtitle(),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = CodeFormat.format(code),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(start = 0.dp),
                )
                Text(
                    text = if (copied) "Copied" else "${secondsLeft}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}
