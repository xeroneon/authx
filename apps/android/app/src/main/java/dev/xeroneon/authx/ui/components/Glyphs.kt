package dev.xeroneon.authx.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.xeroneon.authx.ui.theme.AxCutSmall
import dev.xeroneon.authx.ui.theme.LocalAx

/** Hand-drawn line glyphs on a 24-unit grid (material-icons-core has too few icons). */
enum class GlyphKind {
    Plus, Lock, Back, Eye, EyeOff, Pencil, Trash, Check, More, Scan, Search, Fingerprint,
    Settings, ArrowRight, ChevronRight,
}

@Composable
fun Glyph(
    kind: GlyphKind,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val sw = w / 11f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(w * x / 24f, w * y / 24f)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)

        when (kind) {
            GlyphKind.Plus -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }

            GlyphKind.Lock -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(6f, 11f),
                    size = Size(w * 12f / 24f, w * 9f / 24f),
                    cornerRadius = CornerRadius(w * 2f / 24f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = p(8f, 4f),
                    size = Size(w * 8f / 24f, w * 8f / 24f),
                    style = stroke,
                )
                line(8f, 8f, 8f, 11f)
                line(16f, 8f, 16f, 11f)
            }

            GlyphKind.Back -> {
                line(15f, 5f, 8f, 12f)
                line(8f, 12f, 15f, 19f)
            }

            GlyphKind.Eye, GlyphKind.EyeOff -> {
                val path = Path().apply {
                    moveTo(w * 3f / 24f, w * 12f / 24f)
                    quadraticBezierTo(w * 12f / 24f, w * 2.5f / 24f, w * 21f / 24f, w * 12f / 24f)
                    quadraticBezierTo(w * 12f / 24f, w * 21.5f / 24f, w * 3f / 24f, w * 12f / 24f)
                }
                drawPath(path, tint, style = stroke)
                if (kind == GlyphKind.Eye) {
                    drawCircle(tint, radius = w * 2.6f / 24f, center = p(12f, 12f))
                } else {
                    line(4f, 4f, 20f, 20f)
                }
            }

            GlyphKind.Pencil -> {
                val path = Path().apply {
                    moveTo(w * 5f / 24f, w * 19f / 24f)
                    lineTo(w * 7f / 24f, w * 14f / 24f)
                    lineTo(w * 15f / 24f, w * 6f / 24f)
                    lineTo(w * 18f / 24f, w * 9f / 24f)
                    lineTo(w * 10f / 24f, w * 17f / 24f)
                    close()
                }
                drawPath(path, tint, style = stroke)
            }

            GlyphKind.Trash -> {
                line(5f, 7f, 19f, 7f)
                line(10f, 4f, 14f, 4f)
                line(10f, 4f, 10f, 7f)
                line(14f, 4f, 14f, 7f)
                val path = Path().apply {
                    moveTo(w * 7f / 24f, w * 7f / 24f)
                    lineTo(w * 17f / 24f, w * 7f / 24f)
                    lineTo(w * 16f / 24f, w * 20f / 24f)
                    lineTo(w * 8f / 24f, w * 20f / 24f)
                    close()
                }
                drawPath(path, tint, style = stroke)
                line(10f, 10f, 10f, 17f)
                line(14f, 10f, 14f, 17f)
            }

            GlyphKind.Check -> {
                val path = Path().apply {
                    moveTo(w * 5f / 24f, w * 12f / 24f)
                    lineTo(w * 10f / 24f, w * 17f / 24f)
                    lineTo(w * 19f / 24f, w * 7f / 24f)
                }
                drawPath(path, tint, style = stroke)
            }

            GlyphKind.More -> {
                drawCircle(tint, radius = w * 1.5f / 24f, center = p(12f, 5f))
                drawCircle(tint, radius = w * 1.5f / 24f, center = p(12f, 12f))
                drawCircle(tint, radius = w * 1.5f / 24f, center = p(12f, 19f))
            }

            GlyphKind.Settings -> {
                line(3f, 5.5f, 21f, 5.5f)
                line(3f, 12f, 21f, 12f)
                line(3f, 18.5f, 21f, 18.5f)
                drawRect(tint, topLeft = p(6f, 3.7f), size = Size(w * 3.6f / 24f, w * 3.6f / 24f))
                drawRect(tint, topLeft = p(12.6f, 10.2f), size = Size(w * 3.6f / 24f, w * 3.6f / 24f))
                drawRect(tint, topLeft = p(8.6f, 16.7f), size = Size(w * 3.6f / 24f, w * 3.6f / 24f))
            }

            GlyphKind.Scan -> {
                line(4f, 9f, 4f, 4f)
                line(4f, 4f, 9f, 4f)
                line(15f, 4f, 20f, 4f)
                line(20f, 4f, 20f, 9f)
                line(20f, 15f, 20f, 20f)
                line(20f, 20f, 15f, 20f)
                line(9f, 20f, 4f, 20f)
                line(4f, 20f, 4f, 15f)
                line(7f, 12f, 17f, 12f)
            }

            GlyphKind.Search -> {
                drawCircle(tint, radius = w * 5.5f / 24f, center = p(10.5f, 10.5f), style = stroke)
                line(15f, 15f, 20f, 20f)
            }

            GlyphKind.Fingerprint -> {
                // Concentric ridge arcs (open at the bottom) + a short base stroke.
                drawArc(
                    color = tint,
                    startAngle = 155f,
                    sweepAngle = 230f,
                    useCenter = false,
                    topLeft = p(4f, 3f),
                    size = Size(w * 16f / 24f, w * 17f / 24f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 155f,
                    sweepAngle = 230f,
                    useCenter = false,
                    topLeft = p(7f, 6f),
                    size = Size(w * 10f / 24f, w * 11f / 24f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 165f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = p(10f, 9f),
                    size = Size(w * 4f / 24f, w * 5f / 24f),
                    style = stroke,
                )
                line(12f, 14f, 12f, 20f)
            }

            GlyphKind.ArrowRight -> {
                line(4f, 12f, 19f, 12f)
                line(14f, 7f, 19f, 12f)
                line(14f, 17f, 19f, 12f)
            }

            GlyphKind.ChevronRight -> {
                line(8.5f, 5f, 15.5f, 12f)
                line(15.5f, 12f, 8.5f, 19f)
            }
        }
    }
}

/** 48dp touch-target icon button wrapping a [Glyph] on a die-cut Paper Signal plate. */
@Composable
fun GlyphButton(
    kind: GlyphKind,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    enabled: Boolean = true,
    tonal: Boolean = true,
) {
    val colors = LocalAx.current
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        val plate = when {
            !tonal -> Color.Transparent
            enabled -> colors.surface
            else -> colors.surface.copy(alpha = 0.45f)
        }
        val border = if (tonal) colors.borderStrong else Color.Transparent
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(AxCutSmall)
                .background(plate)
                .border(1.25.dp, border, AxCutSmall),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(
                kind = kind,
                tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                size = 18.dp,
                modifier = Modifier.semantics { this.contentDescription = contentDescription },
            )
        }
    }
}
