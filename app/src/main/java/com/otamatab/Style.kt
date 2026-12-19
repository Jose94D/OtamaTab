package com.otamatab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Set once when the activity starts; Android recreates it when the phone switches between light and dark. */
var dark = false
private fun pick(light: Long, night: Long) = Color(if (dark) night else light)

// What changes with the theme. Content uses these; the navy bands, yellow buttons and white mark stickers stay the same.
val Ink get() = pick(0xFF1E2A78, 0xFFF3ECDC)         // text, icons and selected pills (with Page as their text)
val Edge get() = pick(0xFF1E2A78, 0xFF6F7BD0)        // borders and hard shadows
val Page get() = pick(0xFFFFF4E0, 0xFF12152B)
val PageDot get() = pick(0xFFF6DDB4, 0xFF232849)
val Card get() = pick(0xFFFFFFFF, 0xFF1F2444)
val Soft get() = pick(0xFFFFF4E0, 0xFF2B3158)        // fields and round buttons on a card
val Muted get() = pick(0xFF4A5490, 0xFFAEB5DC)
val Track get() = pick(0xFFF3E3C7, 0xFF3A4170)
val OrangeText get() = pick(0xFFC23A0C, 0xFFFF9A70)
val Glow get() = pick(0xFFFFF0BF, 0xFF3B3F78)        // the bar being heard
val TealText get() = pick(0xFF0E7069, 0xFF5FD3CB)

// Palette from the canvas mockup.
val Navy = Color(0xFF1E2A78)
val Cream = Color(0xFFFFF4E0)
val Orange = Color(0xFFF0531C)
val OrangeDark = Color(0xFFC23A0C)
val Yellow = Color(0xFFFFC93C)
val Pink = Color(0xFFF48BB4)
val Lilac = Color(0xFFC9CCE3)
val Teal = Color(0xFF1BA39C)
val TealDark = Color(0xFF0E7069)
val MagentaMark = Color(0xFFE0457B)

private val MARK = listOf(Orange, Color(0xFFE8A800), Teal, MagentaMark, Color(0xFF3D5AFE), Color(0xFF8E44AD), Color(0xFF2E7D32))
private val TINT = listOf(Color(0xFFFFE4D9), Color(0xFFFFF1C2), Color(0xFFD6F3F0), Color(0xFFFBDCE7), Color(0xFFDDE3FF), Color(0xFFEBDDF5), Color(0xFFDDF0DE))
fun markColor(i: Int) = MARK[i % MARK.size]
fun markTint(i: Int) = TINT[i % TINT.size]

// Rounded display font for titles (like the toy's packaging), Nunito for body text. Both OFL, licenses in assets/licenses.
val ZenMaru = FontFamily(Font(R.font.zen_maru_bold, FontWeight.Bold), Font(R.font.zen_maru_black, FontWeight.Black))
val Nunito = FontFamily(
    listOf(FontWeight.Medium, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black).map {
        Font(R.font.nunito, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    }
)

val Title get() = TextStyle(fontFamily = ZenMaru, fontWeight = FontWeight.Black, fontSize = 20.sp, color = Ink)
val Body get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Ink)

/** Page background with the little dot pattern of the toy packaging. */
fun Modifier.dots() = drawBehind {
    drawRect(Page)
    val step = 18.dp.toPx()
    val r = 1.2.dp.toPx()
    var y = step / 2
    while (y < size.height) {
        var x = step / 2
        while (x < size.width) { drawCircle(PageDot, r, Offset(x, y)); x += step }
        y += step
    }
}

/** Card with a thick border and a hard shadow underneath. */
fun Modifier.toyCard(radius: Dp = 24.dp, shadow: Dp = 5.dp, bg: Color = Card) =
    padding(bottom = shadow)
        .drawBehind {
            drawRoundRect(Edge, Offset(0f, shadow.toPx()), size, CornerRadius(radius.toPx()))
            drawRoundRect(bg, cornerRadius = CornerRadius(radius.toPx()))
            val w = 3.dp.toPx()
            drawRoundRect(Edge, Offset(w / 2, w / 2), size.copy(size.width - w, size.height - w), CornerRadius(radius.toPx() - w / 2), style = Stroke(w))
        }

/** Pill button built on Surface so it keeps button semantics and a 44dp+ target. */
@Composable
fun ToyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bg: Color = Yellow,
    fg: Color = if (bg == Yellow) Navy else Ink,
    border: Color? = Edge,
    height: Dp = 48.dp,
    shape: Shape = RoundedCornerShape(50),
    enabled: Boolean = true,
    icon: String? = null,
    iconFill: Boolean = false,
) {
    Surface(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = maxOf(height, 44.dp)),
        shape = shape, color = if (enabled) bg else bg.copy(alpha = 0.4f),
        border = border?.let { BorderStroke(2.5.dp, it) },
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) { SvgIcon(icon, fg, 18.dp, fill = iconFill); if (text.isNotEmpty()) Spacer(Modifier.width(6.dp)) }
            if (text.isNotEmpty()) Text(text, style = Body.copy(color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp))
        }
    }
}

/** Draws a 24x24 SVG path (same paths as the mockup's icons). */
@Composable
fun SvgIcon(d: String, color: Color, size: Dp = 22.dp, fill: Boolean = false, stroke: Float = 2.4f) {
    val path = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = if (fill) Fill else Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

object Icons {
    const val NOTE = "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0a3 3 0 0 1 6 0M20 16a3 3 0 1 1-6 0a3 3 0 0 1 6 0"
    const val BOOKMARK = "M6 3h12v18l-6-4-6 4z"
    const val MIC = "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5 11a7 7 0 0 0 14 0M12 18v3"
    const val SLIDERS = "M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6"
    const val PLAY = "M7 4.5v15l12.5-7.5z"
    const val STOP = "M6 6h12v12H6z"
    const val PAUSE = "M6 5h4.5v14H6zM13.5 5H18v14h-4.5z"
    const val REWIND = "M5 5h3v14H5zM20 5v14L9 12z"
    const val PLUS = "M12 5v14M5 12h14"
    const val CHEVRON = "M9 5l7 7-7 7"
    const val FOLD = "M5 9l7 7 7-7"
    const val UNFOLD = "M5 15l7-7 7 7"
    const val EXPAND = "M14 4h6v6M20 4l-7 7M10 20H4v-6M4 20l7-7"
    const val DOWN = "M12 4v16M5 13l7 7 7-7"
    const val UP = "M12 20V4M5 11l7-7 7 7"
    const val INFO = "M12 3a9 9 0 1 1 0 18a9 9 0 0 1 0-18M12 11v5.5M12 7.2v.6"
    const val CHECK = "M4 12l5 5L20 6"
    const val SHARE = "M18 2a3 3 0 1 1 0 6a3 3 0 0 1 0-6M6 9a3 3 0 1 1 0 6a3 3 0 0 1 0-6M18 16a3 3 0 1 1 0 6a3 3 0 0 1 0-6M8.6 13.5l6.8 4M15.4 6.5l-6.8 4"
}

/** Navy band at the top of every screen, with rounded bottom corners and a pink rim. [compact] is for landscape, where height is scarce. */
@Composable
fun Header(compact: Boolean = false, content: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().drawBehind {
        val r = 28.dp.toPx()
        val rim = 5.dp.toPx()
        drawRoundRect(Pink, Offset(0f, -r), size.copy(height = size.height + r), CornerRadius(r))
        drawRoundRect(Navy, Offset(0f, -r), size.copy(height = size.height + r - rim), CornerRadius(r))
    }) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(start = 20.dp, end = 20.dp, top = if (compact) 4.dp else 14.dp, bottom = if (compact) 13.dp else 23.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), content = content,
        )
    }
}

@Composable
fun HeaderTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = Title.copy(color = Cream, fontSize = 26.sp))
