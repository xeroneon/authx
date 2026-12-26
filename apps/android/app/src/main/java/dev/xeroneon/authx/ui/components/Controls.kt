package dev.xeroneon.authx.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.xeroneon.authx.core.IssuerBadge
import dev.xeroneon.authx.ui.theme.BrandGlyph
import dev.xeroneon.authx.ui.theme.BrandGlyphs
import dev.xeroneon.authx.ui.theme.IssuerPalette

/** Ring + keyhole brand mark drawn with Canvas (no icon pack dependency). */
@Composable
fun VaultMark(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val accentSoft = accent.copy(alpha = 0.72f)
    val surface = MaterialTheme.colorScheme.surface
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.42f
        val c = Offset(size.width / 2f, size.height / 2f)
        val ring = Stroke(width = size.minDimension * 0.075f)
        drawCircle(
            brush = Brush.linearGradient(listOf(accentSoft, accent), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r)),
            radius = r,
            center = c,
            style = ring,
        )
        drawCircle(color = accent, radius = r * 0.27f, center = c.copy(y = c.y - r * 0.16f))
        drawLine(
            color = accent,
            start = c.copy(y = c.y - r * 0.02f),
            end = c.copy(y = c.y + r * 0.44f),
            strokeWidth = size.minDimension * 0.065f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = surface, radius = size.minDimension * 0.02f, center = c)
    }
}

/** Shared filled look for outline text fields across forms, search and dialogs. */
@Composable
fun authxFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    cursorColor = MaterialTheme.colorScheme.primary,
)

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
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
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
 * Issuer tile: a bundled brand glyph on its brand tile when the issuer is a known service,
 * otherwise the deterministic palette monogram. Never fetches anything; the glyph table is
 * compiled into the app (Simple Icons, CC0-1.0 path data).
 */
@Composable
fun IssuerBadgeTile(
    badge: IssuerBadge,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val glyph = remember(badge.brand) { BrandGlyphs.get(badge.brand) }
    val tileColor = glyph?.color ?: IssuerPalette.color(badge.colorIndex)
    val ink = if (glyph != null) {
        if (tileColor.luminance() > 0.62f) Color(0xFF081820) else Color.White
    } else {
        IssuerPalette.ink(badge.colorIndex)
    }
    val shape = RoundedCornerShape(size * 0.32f)
    val outline = if (glyph != null && tileColor.luminance() < 0.09f) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tileColor)
            .border(1.dp, outline, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (glyph != null) {
            val vector = remember(glyph.slug) { brandVector(glyph) }
            Image(
                imageVector = vector,
                contentDescription = null,
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.size(size * 0.60f),
            )
        } else {
            Text(
                text = badge.initials,
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** Segmented single-choice pill control (radio semantics) used for form/algorithm/digits/period/type choices. */
@Composable
fun PillToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) },
                    ),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}
