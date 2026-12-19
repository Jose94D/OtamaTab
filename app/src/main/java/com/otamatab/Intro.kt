package com.otamatab

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Opening animation: the face pops up, the stem grows out of it, the marks land on the stem one by one,
 * the mouth sings "wa" and the name rises. A tap skips it; with system animations off it ends at once.
 */
@Composable
fun Intro(onDone: () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        a.animateTo(1f, tween(3200, easing = LinearEasing))
        onDone()
    }
    // Dark status bar icons on the light page, until the navy header is back.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = !dark
        bars?.isAppearanceLightNavigationBars = !dark
        onDispose { bars?.isAppearanceLightStatusBars = false; bars?.isAppearanceLightNavigationBars = false }
    }
    // One progress value, t, drives the whole scene; each part takes its own stretch with `phase`.
    val t = a.value
    val rise = with(LocalDensity.current) { 12.dp.toPx() }
    Column(
        Modifier
            .fillMaxSize()
            .dots()
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = tr("Saltar la animación", "Skip the animation"), onClick = onDone)
            .clearAndSetSemantics { contentDescription = "OtamaTab" }
            .graphicsLayer { alpha = 1f - phase(t, .88f, .12f) },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(180.dp, 330.dp)) { drawScene(t) }
        val title = phase(t, .58f, .2f)
        Text(
            "OtamaTab", fontFamily = ZenMaru, fontWeight = FontWeight.Black, fontSize = 42.sp, color = Ink,
            modifier = Modifier.padding(top = 18.dp).graphicsLayer { alpha = title; translationY = (1f - title) * rise },
        )
        val sub = phase(t, .66f, .2f)
        Text(
            tr("TUS CANCIONES EN EL TALLO", "YOUR SONGS ON THE STEM"), fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
            letterSpacing = 4.sp, color = Muted,
            modifier = Modifier.padding(top = 6.dp).graphicsLayer { alpha = sub; translationY = (1f - sub) * rise },
        )
    }
}

/** Eases 0..1 in fast and settles at the end. */
private fun ease(x: Float) = 1f - (1f - x.coerceIn(0f, 1f)).let { it * it * it }

/** Like [ease] but overshoots a little before settling: a toy "pop". */
private fun pop(x: Float) = x.coerceIn(0f, 1f).let { if (it == 0f) 0f else 1f + 2.7f * (it - 1f).let { d -> d * d * d } + 1.7f * (it - 1f).let { d -> d * d } }

/** Progress (0..1) of a stretch that starts at [start] and lasts [len], both as fractions of the whole [t]. */
private fun phase(t: Float, start: Float, len: Float) = ease((t - start) / len)

/** Draws the Otamatone at moment [t] (0..1); measures are in dp (`u`). */
private fun DrawScope.drawScene(t: Float) {
    val u = 1.dp.toPx()
    val cx = size.width / 2
    val faceW = 160 * u
    val faceH = faceW * 0.85f
    val faceTop = size.height - faceH
    val stemTop = 12 * u
    val stemBottom = faceTop + 30 * u  // tucked behind the head
    // The stem grows up out of the head (drawn first so the face covers its foot).
    val grow = phase(t, .1f, .3f)
    val top = stemBottom - (stemBottom - stemTop) * grow
    if (stemBottom - top > 60 * u) drawStem(cx, top, stemBottom, u)
    // The marks land from the top down, each with a ring that spreads and fades.
    val first = stemTop + 48 * u
    val gap = (stemBottom - 60 * u - first) / 4
    for (k in 0..4) {
        val start = .36f + k * .05f
        val s = pop((t - start) / .12f)
        if (s <= 0f) continue
        val y = first + k * gap
        val ring = phase(t, start, .22f)
        if (ring < 1f) drawCircle(markColor(k).copy(alpha = .5f * (1f - ring)), (9 + 16 * ring) * u, Offset(cx, y), style = Stroke(2 * u))
        drawCircle(Color.White, 11 * u * s, Offset(cx, y))
        drawCircle(markColor(k), 8 * u * s, Offset(cx, y))
    }
    // The face pops up first; it sings "wa" while two notes float away, then smiles.
    val f = pop(t / .18f)
    if (f > 0f) {
        val mouth = when {
            t < .62f -> Mouth.Closed
            t < .8f -> Mouth.Open
            else -> Mouth.Smile
        }
        translate(cx - faceW * f / 2, faceTop + faceH * (1 - f) / 2) {
            scale(faceW / 120f * f, pivot = Offset.Zero) { drawFace(Edition.Rosa, mouth) }
        }
    }
    for ((k, side) in listOf(-1f, 1f).withIndex()) {
        val n = phase(t, .62f + k * .06f, .3f)
        if (n <= 0f || n >= 1f) continue
        val x = cx + side * (58 + 14 * n) * u
        val y = faceTop + (40 - 70 * n) * u
        val c = Ink.copy(alpha = 1f - n)
        drawCircle(c, 5 * u, Offset(x, y))
        drawLine(c, Offset(x + 4.5f * u, y), Offset(x + 4.5f * u, y - 18 * u), 2 * u, StrokeCap.Round)
        drawLine(c, Offset(x + 4.5f * u, y - 18 * u), Offset(x + 11 * u, y - 12 * u), 2 * u, StrokeCap.Round)
    }
}
