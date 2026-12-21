package com.otamatab

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.runtime.getValue

import androidx.compose.animation.core.animateFloatAsState

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Mouth { Closed, Open, Smile }

/** Body colors of real Otamatone editions: fill + darker edge. */
enum class Edition(val fill: Color, val edge: Color) {
    Rosa(Color(0xFFF48BB4), Color(0xFFC24F82)),
    Blanco(Color(0xFFFAFAF7), Color(0xFFB9B3A6)),
    Amarillo(Color(0xFFFFD84D), Color(0xFFB98E00)),
    Azul(Color(0xFF7CCBF2), Color(0xFF2D86B5)),
    Naranja(Color(0xFFFF8F4A), Color(0xFFC25A12)),
}

/** Classic Otamatone face: colored head, dot eyes, thin mouth line. Drawn on a 120x102 grid. */
@Composable
fun Face(width: Dp, body: Edition = Edition.Rosa, mouth: Mouth = Mouth.Closed, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width, width * 0.85f)) {
        scale(size.width / 120f, pivot = Offset.Zero) { drawFace(body, mouth) }
    }
}

internal fun DrawScope.drawFace(body: Edition, mouth: Mouth) {
    drawOval(Color.Black.copy(alpha = 0.08f), Offset(4f, 20f), Size(112f, 80f))
    val head = Path().apply {
        moveTo(6f, 56f)
        cubicTo(6f, 26f, 30f, 10f, 60f, 10f)
        cubicTo(90f, 10f, 114f, 26f, 114f, 56f)
        cubicTo(114f, 82f, 92f, 96f, 60f, 96f)
        cubicTo(28f, 96f, 6f, 82f, 6f, 56f)
        close()
    }
    drawPath(head, body.fill)
    drawPath(head, body.edge, style = Stroke(2.5f))
    rotate(-18f, Offset(38f, 30f)) { drawOval(Color.White.copy(alpha = 0.35f), Offset(20f, 22f), Size(36f, 16f)) }
    drawCircle(Color(0xFF151515), 4.6f, Offset(40f, 56f))
    drawCircle(Color(0xFF151515), 4.6f, Offset(80f, 56f))
    val line = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (mouth) {
        Mouth.Closed -> drawPath(Path().apply { moveTo(26f, 68f); quadraticTo(60f, 73f, 94f, 68f) }, body.edge, style = line)
        Mouth.Smile -> drawPath(Path().apply { moveTo(30f, 66f); quadraticTo(60f, 82f, 90f, 66f) }, body.edge, style = Stroke(2.8f, cap = StrokeCap.Round))
        Mouth.Open -> {
            val m = Path().apply { moveTo(26f, 67f); quadraticTo(60f, 63f, 94f, 67f); quadraticTo(84f, 86f, 60f, 87f); quadraticTo(36f, 86f, 26f, 67f); close() }
            drawPath(m, Color(0xFF3A1222))
            drawOval(MagentaMark, Offset(48f, 77f), Size(24f, 8f))
            drawPath(m, body.edge, style = line)
        }
    }
}

/** Stem + flag of the classic Otamatone, body colored with the black sensor strip. */
internal fun DrawScope.drawStem(cx: Float, top: Float, bottom: Float, dp: Float) {
    val flag = Path().apply {
        moveTo(cx, top + 8 * dp)
        quadraticTo(cx + 22 * dp, top + 4 * dp, cx + 30 * dp, top + 18 * dp)
        quadraticTo(cx + 35 * dp, top + 30 * dp, cx + 22 * dp, top + 36 * dp)
    }
    drawPath(flag, Edition.Rosa.fill, style = Stroke(12 * dp, cap = StrokeCap.Round))
    val w = 18 * dp
    drawRoundRect(Edition.Rosa.fill, Offset(cx - w / 2, top), Size(w, bottom - top), androidx.compose.ui.geometry.CornerRadius(w / 2))
    drawRoundRect(Edition.Rosa.edge, Offset(cx - w / 2, top), Size(w, bottom - top), androidx.compose.ui.geometry.CornerRadius(w / 2), style = Stroke(2 * dp))
    drawRoundRect(Color(0xFF151515), Offset(cx - 3 * dp, top + 20 * dp), Size(6 * dp, bottom - top - 50 * dp), androidx.compose.ui.geometry.CornerRadius(3 * dp))
}

/** Otamatone drawing with one numbered dot per mark along the stem (1 = top = lowest note). */
@Composable
/** [active] = index of the mark being heard, or -1. [only] = indices of the marks to draw (default all); numbers stay global. */
fun StemMarks(marks: List<Int>, active: Int = -1, only: List<Int> = marks.indices.toList()) {
    val n = only.size
    val gap = 42f
    val firstTop = 60f
    val lastTop = firstTop + maxOf(168f, (n - 1) * gap)
    val height = lastTop + 38 + 82 + 12
    Box(Modifier.fillMaxWidth().height(height.dp).toyCard(shadow = 0.dp)) {
        Canvas(Modifier.fillMaxSize()) { drawStem(62.dp.toPx(), 14.dp.toPx(), (lastTop + 52).dp.toPx(), 1.dp.toPx()) }
        Face(96.dp, Edition.Rosa, if (active >= 0) Mouth.Open else Mouth.Closed, Modifier.offset(14.dp, (lastTop + 38).dp))
        only.forEachIndexed { j, i ->
            val m = marks[i]
            val top = if (n == 1) firstTop else firstTop + (lastTop - firstTop) * j / (n - 1)
            Row(Modifier.offset(47.dp, top.dp).fillMaxWidth().padding(end = 63.dp), verticalAlignment = Alignment.CenterVertically) {
                MarkDot(i, 30.dp, active = i == active)
                Canvas(Modifier.weight(1f).height(2.dp).padding(horizontal = 10.dp)) {
                    drawLine(Lilac, Offset(0f, 0f), Offset(size.width, 0f), 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())))
                }
                Text(Otamatone.noteName(m), Modifier.width(64.dp), style = Title.copy(fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
            }
        }
        Text(
            tr("arriba = grave\nabajo = agudo", "top = low\nbottom = high"), Modifier.align(Alignment.BottomEnd).padding(16.dp),
            style = Body.copy(fontSize = 12.sp, color = Muted, textAlign = TextAlign.End),
        )
    }
}

/** The stem lying down for landscape practice: grave on the left, the head on the right. Marks keep their global numbers. */
@Composable
fun StemLine(marks: List<Int>, active: Int, only: List<Int>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().height(82.dp).toyCard(radius = 22.dp, shadow = 0.dp)) {
        val head = 84.dp
        val start = 40.dp
        val end = maxWidth - head - 20.dp
        Canvas(Modifier.fillMaxSize()) {
            val dp = 1.dp.toPx()
            val len = (end - start).toPx() + 60 * dp
            val c = Offset(start.toPx() - 30 * dp + len / 2, 34 * dp)
            rotate(-90f, c) { drawStem(c.x, c.y - len / 2, c.y + len / 2, dp) }
        }
        Face(72.dp, Edition.Rosa, if (active >= 0) Mouth.Open else Mouth.Closed, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp))
        val n = marks.size
        marks.indices.forEach { i ->
            val x = if (n == 1) start else start + (end - start) * i / (n - 1)
            if (i in only) {
                Column(Modifier.offset(x - 26.dp, 14.dp).width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    MarkDot(i, if (i == active) 36.dp else 30.dp, active = i == active)
                    Text(Otamatone.noteName(marks[i]), style = Body.copy(fontSize = 11.sp, color = Muted, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold))
                }
            } else Box(Modifier.offset(x - 5.dp, 29.dp).size(10.dp).background(Lilac, CircleShape))
        }
    }
}

/** The stem lying down in a thin strip, all marks in view. Note names show when they fit. */
@Composable
fun StemStrip(marks: List<Int>, active: Int, only: List<Int>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().toyCard(radius = 18.dp, shadow = 0.dp).padding(horizontal = 8.dp)) {
        val cell = maxWidth / only.size.coerceAtLeast(1)
        val dot = minOf(28.dp, cell - 1.dp)
        val names = cell >= 38.dp
        Canvas(Modifier.fillMaxWidth().height(40.dp)) {
            val w = 14.dp.toPx(); val y = (size.height - w) / 2
            drawRoundRect(Edition.Rosa.fill, Offset(0f, y), Size(size.width, w), androidx.compose.ui.geometry.CornerRadius(w / 2))
            drawLine(Color(0xFF151515), Offset(w, size.height / 2), Offset(size.width - w, size.height / 2), 4.dp.toPx(), StrokeCap.Round)
        }
        Row(Modifier.padding(bottom = if (names) 6.dp else 0.dp)) {
            only.forEach { i ->
                Column(Modifier.width(cell), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) { MarkDot(i, dot, active = i == active) }
                    if (names) Text(Otamatone.noteName(marks[i]), style = Body.copy(fontSize = 11.sp, color = Muted, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), maxLines = 1)
                }
            }
        }
    }
}

/**
 * One bar. Like on the stem, the lower a note is drawn the higher it sounds: [lane] tells each token's place from the top,
 * out of [lanes]. [active] = token of the note being heard. Touching anywhere above or below a note counts as touching it.
 */
@Composable
fun MeasureView(m: Otamatone.Measure, mark: IntArray, lane: IntArray, fx: List<String>, lanes: Int, active: Int, width: Dp, height: Dp, label: String?, onHold: (Int) -> Unit, onNote: (Int) -> Unit) {
    val slot = (width - 8.dp) / m.slots
    val dot = (slot * m.gap).coerceIn(20.dp, 30.dp)
    val inset = ((slot - dot) / 2).coerceAtLeast(0.dp)
    val step = if (lanes > 1) ((height - dot - 24.dp) / (lanes - 1)).coerceAtMost(26.dp) else 0.dp
    val top = 5.dp + (height - dot - 24.dp - step * (lanes - 1)) / 2  // few marks: centred in the height
    val here = m.notes.any { it.k == active }
    fun x(at: Int) = 4.dp + slot * at + inset
    fun y(k: Int) = top + step * lane[k]
    Box(Modifier.size(width, height).drawBehind {
        if (here) drawRoundRect(Glow, Offset(2.dp.toPx(), 0f), Size(size.width - 4.dp.toPx(), size.height), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
        val half = dot / 2
        for (l in 0 until lanes) (top + step * l + half).toPx().let { drawLine(Track, Offset(0f, it), Offset(size.width, it), 1.dp.toPx()) }
        m.notes.zipWithNext { a, b ->
            if (a.at + a.len == b.at) drawLine(Muted.copy(alpha = 0.45f), Offset((x(b.at - 1) + half).toPx(), (y(a.k) + half).toPx()), Offset((x(b.at) + half).toPx(), (y(b.k) + half).toPx()), 2.dp.toPx())
        }
        var from = 0  // silences: a small dash where they start
        for ((at, len) in m.notes.map { it.at to it.len } + (m.slots to 0)) {
            if (at > from) (top + step * (lanes - 1) / 2 + half).toPx().let { drawLine(Lilac, Offset((x(from) + half - 5.dp).toPx(), it), Offset((x(from) + half + 5.dp).toPx(), it), 5.dp.toPx(), StrokeCap.Round) }
            from = at + len
        }
        for (n in m.notes) if (n.held || n.len > 1) {
            val yy = (y(n.k) + half).toPx()
            drawLine(markColor(mark[n.k]), Offset(if (n.held) 4.dp.toPx() else (x(n.at) + half).toPx(), yy), Offset((x(n.at + n.len - 1) + half).toPx(), yy), 7.dp.toPx(), StrokeCap.Round)
        }
        drawLine(Ink, Offset(size.width, 4.dp.toPx()), Offset(size.width, size.height - 4.dp.toPx()), 2.dp.toPx())
    }) {
        for (n in m.notes) if (!n.held) Box(
            Modifier.offset(x(n.at)).size(maxOf(dot, slot * n.len - 2.dp), height).combinedClickable(null, indication = null, onClickLabel = tr("Empezar aquí", "Start here"),
                onLongClickLabel = tr("Poner o quitar abrir la boca", "Add or remove open the mouth"), onLongClick = { onHold(n.k) }) { onNote(n.k) }
                .semantics { if (fx[n.k].isNotEmpty()) stateDescription = Otamatone.fxText(fx[n.k]) },
        ) { Box(Modifier.offset(y = y(n.k))) { MarkDot(mark[n.k], dot, filled = true, active = n.k == active) } }
        // A slide or tie from the last note of the bar before (mark is -1 on anything but a note): it goes on from the bar line.
        val first = m.notes.firstOrNull { !it.held }
        val from = first?.let { f -> (f.k - 1 downTo 0).firstOrNull { mark[it] >= 0 } }?.takeIf { '/' in fx[it] || 'h' in fx[it] }
        // Ornaments, over the notes. Higher notes are further down, so a bend points down.
        if (from != null || m.notes.any { !it.held && fx[it.k].isNotEmpty() }) Canvas(Modifier.matchParentSize()) {
            val dp = 1.dp.toPx()
            val r = dot.toPx() / 2
            val line = Stroke(2 * dp, cap = StrokeCap.Round)
            if (from != null) {
                val start = Offset(0f, y(from).toPx() + r)
                val c = Offset(x(first.at).toPx() + r, y(first.k).toPx() + r)
                if ('/' in fx[from]) {
                    val d = c - start; val len = d.getDistance()
                    if (len > r) drawLine(markColor(mark[from]), start, start + d * ((len - r) / len), 4 * dp, StrokeCap.Round)
                }
                if ('h' in fx[from]) drawPath(Path().apply {
                    moveTo(start.x, start.y - r - 1 * dp)
                    quadraticTo((start.x + c.x) / 2, minOf(start.y, c.y) - r - 9 * dp, c.x, c.y - r - 1 * dp)
                }, Ink, style = line)
            }
            m.notes.forEachIndexed { i, n ->
                if (n.held || fx[n.k].isEmpty()) return@forEachIndexed
                val c = Offset(x(n.at).toPx() + r, y(n.k).toPx() + r)
                // The note it leads to; in the next bar, the sign runs to the bar line.
                val next = m.notes.getOrNull(i + 1)?.let { Offset(x(it.at).toPx() + r, y(it.k).toPx() + r) } ?: Offset(size.width, c.y)
                if ('/' in fx[n.k]) {
                    val d = next - c; val len = d.getDistance().coerceAtLeast(1f)
                    val end = if (i + 1 < m.notes.size) len - r else len
                    if (end > r) drawLine(markColor(mark[n.k]), c + d * (r / len), c + d * (end / len), 4 * dp, StrokeCap.Round)
                }
                if ('h' in fx[n.k]) drawPath(Path().apply {
                    moveTo(c.x, c.y - r - 1 * dp)
                    quadraticTo((c.x + next.x) / 2, minOf(c.y, next.y) - r - 9 * dp, next.x, next.y - r - 1 * dp)
                }, Ink, style = line)
                if ('~' in fx[n.k]) drawPath(Path().apply {
                    moveTo(c.x - 8 * dp, c.y - r - 2 * dp)
                    for (k in 0 until 4) relativeQuadraticTo(2 * dp, (if (k % 2 == 0) -5 else 5) * dp, 4 * dp, 0f)
                }, Ink, style = line)
                if ('o' in fx[n.k]) drawCircle(OrangeText, 4 * dp, Offset(c.x + r, c.y + r), style = line)  // an open mouth
                if ('b' in fx[n.k]) {
                    val tip = Offset(c.x + r + 2 * dp, c.y + r + 3 * dp)
                    drawPath(Path().apply {
                        moveTo(c.x + r * 0.7f, c.y - r * 0.2f); quadraticTo(tip.x, c.y, tip.x, tip.y)
                        moveTo(tip.x - 3 * dp, tip.y - 4 * dp); lineTo(tip.x, tip.y); lineTo(tip.x + 3 * dp, tip.y - 4 * dp)
                    }, Ink, style = line)
                }
            }
        }
        if (label != null) Text(label, Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 1.dp), style = Body.copy(fontSize = 11.sp, lineHeight = 13.sp, color = Muted, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), maxLines = 1)
    }
}

@Composable
fun MarkDot(i: Int, size: Dp, filled: Boolean = false, active: Boolean = false) {
    // The note being heard grows (without moving its neighbours) and fills with its colour.
    val grow by animateFloatAsState(if (active) 1.3f else 1f, label = "grow")
    Box(
        Modifier.size(size).graphicsLayer { scaleX = grow; scaleY = grow }
            .background(if (active) markColor(i) else if (filled) markTint(i) else Color.White, CircleShape).border(if (size < 28.dp) 2.5.dp else 4.dp, markColor(i), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("${i + 1}", style = Body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Black, fontSize = (size.value * if (size < 28.dp) 0.5f else 0.44f).sp, color = if (active) Color.White else Navy)) }
}

/** Calibration drawing: stem with dashed rings at the top (low) and bottom (high) press points. */
@Composable
fun CalibStem() {
    Box(Modifier.size(110.dp, 290.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val dp = 1.dp.toPx()
            drawStem(55 * dp, 14 * dp, 222 * dp, dp)
            val dash = PathEffect.dashPathEffect(floatArrayOf(5 * dp, 4 * dp))
            drawCircle(Orange, 15 * dp, Offset(55 * dp, 48 * dp), style = Stroke(4 * dp, pathEffect = dash))
            drawCircle(Teal, 15 * dp, Offset(55 * dp, 190 * dp), style = Stroke(4 * dp, pathEffect = dash))
        }
        Face(100.dp, Edition.Rosa, Mouth.Open, Modifier.offset(5.dp, 202.dp))
    }
}

/** Half-circle tuning gauge. cents = null hides the needle. */
@Composable
fun Gauge(cents: Int?, mouth: Mouth) {
    Box(Modifier.size(300.dp, 196.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val dp = 1.dp.toPx()
            val c = Offset(150 * dp, 150 * dp)
            val r = 110 * dp
            val tl = Offset(c.x - r, c.y - r)
            drawArc(Track, 180f, 180f, false, tl, Size(2 * r, 2 * r), style = Stroke(18 * dp, cap = StrokeCap.Round))
            drawArc(Teal, 270f - 24f, 48f, false, tl, Size(2 * r, 2 * r), style = Stroke(18 * dp))
            if (cents != null) {
                val a = (90.0 - cents.coerceIn(-50, 50) * 80.0 / 50) * PI / 180
                val tip = Offset(c.x + (92 * dp * cos(a)).toFloat(), c.y - (92 * dp * sin(a)).toFloat())
                drawLine(Ink, Offset(c.x, c.y - 10 * dp), tip, 5 * dp, StrokeCap.Round)
                drawCircle(MagentaMark, 6 * dp, tip)
                drawCircle(Ink, 6 * dp, tip, style = Stroke(2 * dp))
            }
        }
        Face(100.dp, Edition.Rosa, mouth, Modifier.offset(100.dp, 104.dp))
        Text(tr("grave", "low"), Modifier.align(Alignment.BottomStart).padding(start = 30.dp), style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold))
        Text(tr("agudo", "high"), Modifier.align(Alignment.BottomEnd).padding(end = 30.dp), style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold))
    }
}

