package dev.xeroneon.authx.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.core.IssuerBadge
import dev.xeroneon.authx.ui.theme.AxCut
import dev.xeroneon.authx.ui.theme.AxCutSmall
import dev.xeroneon.authx.ui.theme.AxCutTiny
import dev.xeroneon.authx.ui.theme.AxInk
import dev.xeroneon.authx.ui.theme.AxLimeDefault
import dev.xeroneon.authx.ui.theme.AxMono
import dev.xeroneon.authx.ui.theme.AxPaper
import dev.xeroneon.authx.ui.theme.AxPaperHi
import dev.xeroneon.authx.ui.theme.AxSans
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.BrandGlyph
import dev.xeroneon.authx.ui.theme.BrandGlyphs
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axOffsetShadow

/**
 * AuthX Open Ring mark in the Paper Signal tile: warm paper, acid-lime wedge, chamfered ink
 * slab, lime ring arc with a paper head dot and keyhole. The geometry is the shipped launcher
 * mark, framed exactly like the mockup.
 */
@Composable
fun VaultMark(modifier: Modifier = Modifier, cut: Dp = 8.dp) {
    Canvas(modifier.clip(CutCornerShape(topEnd = cut))) {
        val s = this.size.minDimension
        val u = s / 108f
        drawRect(AxPaper)
        val wedge = Path().apply {
            moveTo(108f * u, 0f)
            lineTo(108f * u, 108f * u)
            lineTo(0f, 108f * u)
            close()
        }
        drawPath(wedge, AxLimeDefault)
        val slab = Path().apply {
            val pts = listOf(
                40f to 26f, 68f to 26f, 82f to 40f, 82f to 68f,
                68f to 82f, 40f to 82f, 26f to 68f, 26f to 40f,
            )
            moveTo(pts[0].first * u, pts[0].second * u)
            for ((x, y) in pts.drop(1)) lineTo(x * u, y * u)
            close()
        }
        drawPath(slab, AxInk)
        drawArc(
            color = AxLimeDefault,
            startAngle = 8f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(32.5f * u, 32.5f * u),
            size = Size(43f * u, 43f * u),
            style = Stroke(width = 8.5f * u, cap = StrokeCap.Round),
        )
        drawCircle(AxPaperHi, radius = 5.8f * u, center = Offset(67.237f * u, 37.058f * u))
        drawCircle(AxPaper, radius = 6.2f * u, center = Offset(54f * u, 54f * u))
        drawRoundRect(
            color = AxPaper,
            topLeft = Offset(51.2f * u, 55.2f * u),
            size = Size(5.6f * u, 12.2f * u),
            cornerRadius = CornerRadius(2.8f * u, 2.8f * u),
        )
    }
}

/** Shared Paper Signal colours for outlined fields across forms, search and dialogs. */
@Composable
fun authxFieldColors(): TextFieldColors {
    val colors = LocalAx.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        disabledTextColor = colors.textSubtle,
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        disabledContainerColor = colors.inputBg,
        cursorColor = colors.accent,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderStrong,
        disabledBorderColor = colors.border,
        errorBorderColor = colors.danger,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSubtle,
        disabledLabelColor = colors.textSubtle,
        errorLabelColor = colors.danger,
    )
}

@Composable
fun AxFieldLabel(text: String) {
    val colors = LocalAx.current
    Text(
        text = text.uppercase(),
        fontFamily = AxMono,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.9.sp,
        color = colors.textSubtle,
        modifier = Modifier
            .background(colors.inputBg)
            .padding(horizontal = 4.dp),
    )
}

/** Password input, masked by default with an eye toggle. */
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    val colors = LocalAx.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = { AxFieldLabel(label) },
        singleLine = true,
        shape = AxCutSmall,
        colors = authxFieldColors(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        trailingIcon = {
            GlyphButton(
                kind = if (visible) GlyphKind.EyeOff else GlyphKind.Eye,
                contentDescription = if (visible) "Hide $label" else "Show $label",
                onClick = { visible = !visible },
                enabled = enabled,
                tint = colors.textMuted,
                tonal = false,
            )
        },
    )
}

private val brandVectorCache = HashMap<String, ImageVector>()

private fun brandVector(glyph: BrandGlyph): ImageVector = synchronized(brandVectorCache) {
    brandVectorCache.getOrPut(glyph.slug) {
        val nodes = PathParser().parsePathString(glyph.pathData).toNodes()
        ImageVector.Builder(
            name = "brand-${glyph.slug}",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = nodes,
            fill = SolidColor(Color.White),
        ).build()
    }
}

/**
 * Issuer tile: bundled brand glyph / deterministic monogram on a print-style paper tile with
 * die-cut corners. On a copied lime row ([inverted]) it flips to an ink tile with a signal glyph.
 */
@Composable
fun IssuerBadgeTile(
    badge: IssuerBadge,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    inverted: Boolean = false,
) {
    val colors = LocalAx.current
    val glyph = remember(badge.brand) { BrandGlyphs.get(badge.brand) }
    val tileColor = when {
        inverted -> colors.slab
        colors.dark -> colors.surfaceRaised
        else -> AxPaperHi
    }
    val ink = when {
        inverted -> colors.signal
        colors.dark -> colors.text
        else -> AxInk
    }
    val borderColor = when {
        inverted -> Color.Transparent
        colors.dark -> colors.borderStrong
        else -> Color(0x550A0B09)
    }
    val shape = CutCornerShape(topEnd = size * 0.20f, bottomStart = size * 0.20f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tileColor)
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (glyph != null) {
            val vector = remember(glyph.slug) { brandVector(glyph) }
            Image(
                imageVector = vector,
                contentDescription = null,
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.size(size * 0.58f),
            )
        } else {
            Text(
                text = badge.initials,
                color = ink,
                fontFamily = AxMono,
                fontSize = (size.value * 0.30f).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
            )
        }
    }
}

/** Segmented single-choice control (radio semantics) on a die-cut Paper Signal plate. */
@Composable
fun PillToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalAx.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(AxCutSmall)
            .background(colors.surface)
            .border(1.2.dp, colors.borderStrong, AxCutSmall)
            .padding(3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (selected) colors.accent else Color.Transparent)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label.uppercase(),
                        style = AxTypography.labelLarge,
                        color = when {
                            selected -> colors.onAccent
                            enabled -> colors.textMuted
                            else -> colors.textSubtle.copy(alpha = 0.55f)
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Primary die-cut slab: ink on Paper, signal lime on Carbon, with an arrow square. */
@Composable
fun AxButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    showArrow: Boolean = true,
) {
    val colors = LocalAx.current
    val active = enabled && !loading
    val strong = enabled || loading
    val bg = if (strong) colors.accent else colors.surfaceRaised
    val fg = if (strong) colors.onAccent else colors.textMuted
    val shapeBorder = if (strong) null else androidx.compose.foundation.BorderStroke(1.2.dp, colors.borderStrong)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(AxCutSmall)
            .background(bg)
            .then(if (shapeBorder != null) Modifier.border(shapeBorder, AxCutSmall) else Modifier)
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = colors.onAccent,
            )
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = label.uppercase(),
            style = AxTypography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
            color = fg,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        if (showArrow) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(AxCutTiny)
                    .background(if (strong) colors.onAccent else colors.bg),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(
                    GlyphKind.ArrowRight,
                    tint = if (strong) colors.accent else colors.textMuted,
                    size = 16.dp,
                )
            }
        }
    }
}

/** Secondary die-cut button for biometrics, QR scan and other outline actions. */
@Composable
fun AxOutlineButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: GlyphKind? = null,
) {
    val colors = LocalAx.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = AxCutSmall,
        color = colors.bg,
        contentColor = colors.text,
        border = BorderStroke(1.2.dp, if (enabled) colors.borderStrong else colors.border),
        modifier = modifier.fillMaxWidth().height(48.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Glyph(icon, tint = if (enabled) colors.text else colors.textSubtle, size = 18.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = label.uppercase(),
                style = AxTypography.labelLarge,
                color = if (enabled) colors.text else colors.textSubtle,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/** Small mono tag used for TEE/OFF/ON metadata. */
@Composable
fun AxTag(text: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    val colors = LocalAx.current
    Box(
        modifier = modifier
            .clip(AxCutTiny)
            .background(if (accent) colors.accent else Color.Transparent)
            .border(1.dp, if (accent) colors.accent else colors.borderStrong, AxCutTiny)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Text(
            text = text.uppercase(),
            style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (accent) colors.onAccent else colors.textMuted,
            maxLines = 1,
        )
    }
}

/** Die-cut paper ticket with hard offset shadow and an optional rotated lime sticker. */
@Composable
fun PaperTicket(
    modifier: Modifier = Modifier,
    sticker: String? = null,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalAx.current
    Box(modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .axOffsetShadow(colors, cut = 14.dp, x = 5.dp, y = 5.dp)
                .clip(AxCut)
                .background(colors.borderStrong)
                .padding(1.4.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AxCut)
                    .background(colors.surface)
                    .padding(contentPadding),
                content = content,
            )
        }
        if (sticker != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp)
                    .graphicsLayer {
                        translationY = -10.dp.toPx()
                        rotationZ = -2.4f
                    }
                    .clip(AxCutTiny)
                    .background(colors.signal)
                    .border(1.1.dp, AxInk, AxCutTiny)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    text = sticker.uppercase(),
                    style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = AxInk,
                )
            }
        }
    }
}

/** Deterministic print barcode used on proof slips and footers. */
@Composable
fun AxBarcode(modifier: Modifier = Modifier, color: Color) {
    val widths = intArrayOf(2, 1, 1, 3, 1, 2, 1, 1, 2, 3, 1, 1, 2, 1, 3, 1, 2, 1, 1, 3, 1, 2, 2, 1, 3, 1, 1, 2, 1, 3, 1, 2, 1, 1, 2, 1, 3, 2, 1, 1, 2, 3, 1, 1, 2)
    Canvas(modifier) {
        val total = widths.sum()
        val unit = size.width / total
        var x = 0f
        var bar = true
        for (w in widths) {
            val width = w * unit
            if (bar) drawRect(color = color, topLeft = Offset(x, 0f), size = Size(width, size.height))
            x += width
            bar = !bar
        }
    }
}

/** Die-cut card with an ink header bar, lime title + square terminal, used on Settings/About. */
@Composable
fun AxSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalAx.current
    val borderColor = if (colors.dark) colors.borderStrong else colors.text
    Box(
        modifier = modifier
            .fillMaxWidth()
            .axOffsetShadow(colors, cut = 14.dp, x = 3.dp, y = 3.dp)
            .clip(AxCut)
            .background(colors.surface)
            .border(1.4.dp, borderColor, AxCut),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.slab)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title.uppercase(),
                    style = AxTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp),
                    color = colors.signal,
                    modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(6.dp).background(colors.signal))
            }
            content()
        }
    }
}

/** Thin hairline between rows inside a section card. */
@Composable
fun AxRowDivider() {
    val colors = LocalAx.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
}

/** Ink plate for the compact header add button. */
@Composable
fun AxAddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAx.current
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = "Add account" },
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 36.dp)
                .clip(AxCutSmall)
                .background(colors.slab),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.size(22.dp).background(colors.signal),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(GlyphKind.Plus, tint = AxInk, size = 13.dp)
            }
        }
    }
}

/** Small circular progress block used on proof/footer lines when a task is running. */
@Composable
fun AxBusyLine(label: String) {
    val colors = LocalAx.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.signal)
        Text(
            text = label.uppercase(),
            style = AxTypography.labelMedium,
            color = colors.textMuted,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** Centered mono microcopy footer line. */
@Composable
fun AxMonoFooter(left: String, right: String? = null, modifier: Modifier = Modifier) {
    val colors = LocalAx.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(left.uppercase(), style = AxTypography.labelSmall, color = colors.textMuted)
        if (right != null) Text(right.uppercase(), style = AxTypography.labelSmall, color = colors.textMuted)
    }
}

/** Generic content container to keep BoxScope imports available for screens. */
@Composable
fun AxBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier, content = content)
}

/** Paper Signal masthead: tile mark + Anton wordmark + mono tagline. */
@Composable
fun PaperMasthead(
    modifier: Modifier = Modifier,
    tileSize: Dp = 68.dp,
    wordSize: androidx.compose.ui.unit.TextUnit = 52.sp,
    tagline: String = "LOCAL-ONLY AUTHENTICATOR",
) {
    val colors = LocalAx.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VaultMark(Modifier.size(tileSize), cut = if (tileSize >= 64.dp) 12.dp else 8.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(
                text = "AUTHX",
                fontFamily = dev.xeroneon.authx.ui.theme.AxDisplay,
                fontSize = wordSize,
                lineHeight = wordSize,
                letterSpacing = 0.5.sp,
                color = colors.text,
                maxLines = 1,
            )
            Text(
                text = tagline,
                style = AxTypography.labelSmall,
                color = colors.textMuted,
                modifier = Modifier.padding(top = 6.dp),
                maxLines = 1,
            )
        }
    }
}

/** Black status strip used under the masthead on lock/setup/autofill screens. */
@Composable
fun AxInkStrip(text: String, serial: String = "NO. 001", modifier: Modifier = Modifier) {
    val colors = LocalAx.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AxCutSmall)
            .background(colors.slab)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(colors.signal))
        Text(
            text = text.uppercase(),
            style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.signal,
            modifier = Modifier.padding(start = 8.dp).weight(1f),
            maxLines = 1,
        )
        Text(
            text = serial.uppercase(),
            style = AxTypography.labelSmall,
            color = colors.onSlabMuted,
            maxLines = 1,
        )
    }
}

/** Proof slip shown under the unlock/setup ticket: barcode, local-only statement. */
@Composable
fun AxProofCard(
    text: String,
    modifier: Modifier = Modifier,
    serial: String = "NO. 001",
) {
    val colors = LocalAx.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .axOffsetShadow(colors, cut = 14.dp, x = 3.dp, y = 3.dp)
            .clip(AxCut)
            .background(colors.borderStrong)
            .padding(1.2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AxCut)
                .background(colors.surface)
                .padding(start = 13.dp, end = 13.dp, top = 11.dp, bottom = 11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(colors.signal))
                Text(
                    text = "LOCAL-ONLY VAULT",
                    style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                    modifier = Modifier.padding(start = 6.dp).weight(1f),
                )
                Text(serial.uppercase(), style = AxTypography.labelSmall, color = colors.textSubtle)
            }
            Text(
                text = text,
                style = AxTypography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.padding(top = 7.dp),
            )
            Canvas(Modifier.fillMaxWidth().padding(top = 9.dp).height(1.dp)) {
                drawLine(
                    color = colors.borderStrong,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f),
                )
            }
            Row(
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                AxBarcode(Modifier.width(144.dp).height(22.dp), color = colors.text)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("AES-256-GCM", style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textMuted)
                    Text("NO INTERNET", style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textMuted, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

/** Standard sub-screen header: back square + Anton title + mono metadata subtitle + optional trailing. */
@Composable
fun PaperScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    backDescription: String = "Back",
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    val colors = LocalAx.current
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(GlyphKind.Back, backDescription, onClick = onBack, tint = colors.textMuted)
        Column(Modifier.padding(start = 4.dp).weight(1f)) {
            Text(
                text = title.uppercase(),
                style = AxTypography.headlineMedium,
                color = colors.text,
                maxLines = 1,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle.uppercase(),
                    style = AxTypography.labelSmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(top = 2.dp),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** 2dp ink rule under sub-screen headers. */
@Composable
fun PaperHeaderRule(modifier: Modifier = Modifier) {
    val colors = LocalAx.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(2.dp)
            .background(if (colors.dark) colors.borderStrong else colors.text),
    )
}
