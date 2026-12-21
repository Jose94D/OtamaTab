package com.otamatab

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Screen(private val es: String, private val en: String, val icon: String) {
    Tab("Tab", "Tab", Icons.NOTE), Mis("Mis tabs", "My tabs", Icons.BOOKMARK), Afinador("Afinador", "Tuner", Icons.MIC), Calibrar("Calibrar", "Calibrate", Icons.SLIDERS),
    Acerca("Acerca", "About", Icons.INFO);

    val label get() = tr(es, en)
}

@Composable
fun Menu(current: Screen, onPick: (Screen) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .navigationBarsPadding().padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Screen.entries.forEach { s ->
            val on = s == current
            val fg = if (on) Navy else Cream
            Surface(
                onClick = { onPick(s) }, modifier = Modifier.weight(1f).heightIn(min = 60.dp).semantics { selected = on },
                shape = RoundedCornerShape(20.dp), color = if (on) Yellow else Color.Transparent,
                border = if (on) BorderStroke(2.dp, Cream) else null,
            ) {
                Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SvgIcon(s.icon, fg)
                    Text(s.label, style = Body.copy(color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RoundStep(text: String, desc: String, onClick: () -> Unit) {
    Surface(onClick = onClick, Modifier.size(44.dp).semantics { contentDescription = desc }, shape = CircleShape, color = Soft, border = BorderStroke(2.dp, Edge)) {
        Box(contentAlignment = Alignment.Center) { Text(text, style = Body.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)) }
    }
}

/** Small pill button; [on] = chosen or turned on. */
@Composable
private fun Pill(text: String, on: Boolean, icon: String? = null, bg: Color = Card, onClick: () -> Unit) {
    val fg = if (on) Page else if (bg == Yellow) Navy else Ink
    Surface(onClick = onClick, Modifier.semantics { selected = on }, shape = RoundedCornerShape(50), color = if (on) Ink else bg, border = BorderStroke(2.dp, Edge)) {
        Row(Modifier.heightIn(min = 42.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) SvgIcon(icon, fg, 15.dp)
            Text(text, style = Body.copy(color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp), maxLines = 1)
        }
    }
}

// ---------- Tab ----------

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TabScreen(
    text: String, onText: (String) -> Unit, result: Result<Otamatone.Result>,
    low: Int, high: Int, name: String, setting: Setting, best: Setting?, onSetting: (Setting) -> Unit,
    onSave: (String) -> Unit, onRange: () -> Unit,
    onImport: (text: String, name: String) -> Unit,
    incoming: Uri?, onIncoming: () -> Unit,  // a file another app sent; call onIncoming once it is taken
    onReplace: (() -> Unit) -> Unit,  // runs the action, asking first when the open tab is not saved
    tempo: Pair<Int, Int>, onTempo: (Pair<Int, Int>) -> Unit,  // (BPM, tab slots per beat: 1 typed, 2 or 4 Guitar Pro)
) {
    val (bpm, perBeat) = tempo
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var song by remember { mutableStateOf("") }
    var choices by remember { mutableStateOf<List<GuitarPro.Track>>(emptyList()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    var beat by remember { mutableIntStateOf(-1) }
    var horizontal by rememberSaveable { mutableStateOf(true) }
    var practice by rememberSaveable { mutableStateOf(false) }
    var unfolded by rememberSaveable { mutableStateOf(text.isBlank()) }  // the card with everything that prepares the song
    var options by remember { mutableStateOf(false) }
    var stem by remember { mutableStateOf(false) }
    var loop by remember { mutableStateOf(false) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var asking by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf(false) }  // explains which files open, before the file picker
    var metronome by rememberSaveable { mutableStateOf(false) }
    var melody by rememberSaveable { mutableStateOf(true) }  // off = the guide is silent, only the highlight moves
    var count by remember { mutableIntStateOf(0) }  // 4, 3, 2, 1 during the count-in
    var following by remember { mutableStateOf(false) }  // "Tocar yo": the tab waits for the player's notes
    var heard by remember { mutableStateOf<Float?>(null) }
    var editing by rememberSaveable { mutableStateOf(true) }  // after an import the raw text hides behind "Editar"

    var file by remember { mutableStateOf<ByteArray?>(null) }  // the opened Guitar Pro file, re-read when the options change
    var voice by remember { mutableIntStateOf(0) }
    var lowest by remember { mutableStateOf(false) }
    fun reread() = scope.launch {
        val bytes = file ?: return@launch
        runCatching { withContext(Dispatchers.IO) { GuitarPro.read(bytes, voice, lowest) } }.onSuccess { choices = it }
    }

    fun pick(t: GuitarPro.Track, many: Boolean) = onReplace {
        onImport(t.text, if (many) "$song · ${t.name}" else song)
        onTempo(t.bpm to t.perBeat)
        editing = false
        unfolded = false
        choices = emptyList()
    }
    var exporting by remember { mutableStateOf("") }  // text waiting for the "save as" picker
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val msg = exporting
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(msg.toByteArray()) } } }
                .onFailure { problem = tr("No pude guardar el archivo.", "I couldn't save the file.") }
        }
    }
    fun load(uri: Uri) {
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    song = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }?.substringBeforeLast('.') ?: tr("Canción", "Song")
                    val bytes = context.contentResolver.openInputStream(uri)!!.use {
                        // Other apps can send anything, like a video; no Guitar Pro file comes close to this size.
                        require(it.available() < 20_000_000) { tr("No es un archivo de Guitar Pro (3 a 8) ni MIDI.", "This is not a Guitar Pro (3 to 8) or MIDI file.") }
                        it.readBytes()
                    }
                    voice = 0; lowest = false
                    GuitarPro.read(bytes).also { file = bytes }
                }
            }.onSuccess { if (it.size == 1 && it[0].voices == 1 && !it[0].chords) pick(it[0], false) else choices = it }
             .onFailure { problem = (it as? IllegalArgumentException)?.message ?: tr("No pude abrir ese archivo.", "I couldn't open that file.") }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { load(it) } }
    LaunchedEffect(incoming) { incoming?.let { practice = false; load(it); onIncoming() } }

    // While the text has errors the screen keeps its shape, so the field keeps the focus.
    val r = result.getOrNull() ?: Otamatone.Result(emptyList(), "", emptyList(), true)
    val ready = result.isSuccess
    LaunchedEffect(ready) { if (!ready) unfolded = true }
    val parts = remember(r) { Otamatone.parts(r.tokens) }
    var part by remember(parts.size) { mutableIntStateOf(-1) }  // -1 = whole song; kept when transposing
    val toks = if (part in parts.indices) parts[part].tokens else r.tokens
    val soundAt = remember(toks) {  // beat slot -> index of the note sounding then, or -1
        val out = mutableListOf<Int>(); var last = -1
        toks.forEachIndexed { k, t -> when (t) { is Otamatone.Tok.Note -> { last = k; out += k }; Otamatone.Tok.Hold -> out += last; Otamatone.Tok.Rest -> { last = -1; out += -1 }; else -> {} } }
        out.toIntArray()
    }
    val noteKs = remember(toks) { toks.indices.filter { toks[it] is Otamatone.Tok.Note } }
    // The note where playing starts: the one tapped or where it was paused; -1 = the beginning. Kept when transposing.
    var cursor by remember(part, toks.size) { mutableIntStateOf(-1) }
    val startK = cursor.takeIf { toks.getOrNull(it) is Otamatone.Tok.Note } ?: -1
    val startAt = noteKs.indexOf(startK).coerceAtLeast(0)
    var round by remember(toks) { mutableIntStateOf(0) }  // a new one makes "Tocar yo" start over
    var at by remember(toks, startAt, round) { mutableIntStateOf(startAt) }
    if (following) {
        val (micOk, askMic) = rememberMic()
        LaunchedEffect(Unit) { if (!micOk) askMic() }
        if (micOk) {
            val follow = remember(toks, round, startAt) { Otamatone.Follow(noteKs.map { (toks[it] as Otamatone.Tok.Note).midi }, start = startAt) }
            val f = rememberPitch()
            LaunchedEffect(f) {
                heard = f
                follow.hear(f?.let(Otamatone::midiOf))
                at = follow.at
                if (follow.done && loop) { delay(600); cursor = -1; round++ }
            }
        }
    }
    val sounding = if (following) noteKs.getOrNull(at) else (if (beat >= 0) soundAt.getOrElse(beat) { -1 } else startK).takeIf { it >= 0 }
    fun listen(from: Int, countIn: Int) {
        val old = job
        job = scope.launch {
            old?.cancelAndJoin()
            following = false
            playing = true
            try {
                var first = true
                do {
                    val (song, slot) = Otamatone.timelineFrom(toks, if (first) from else -1, perBeat)
                    val start = if (first && from >= 0) soundAt.indexOf(from) else 0
                    play(
                        song, (bpm * perBeat * speed).roundToInt().coerceAtLeast(10), perBeat,
                        countIn = if (first) countIn else 0, metronome = metronome, melody = melody, onCount = { count = it },
                    ) { beat = if (it < 0) -1 else maxOf(it + slot, start) }
                    first = false
                } while (loop)
                cursor = -1  // reached the end: next time, from the beginning
            } finally { playing = false; beat = -1 }
        }
    }
    // Tapping a note moves there: the music jumps if it is playing, else it will start from that note.
    fun goTo(k: Int) { cursor = k; round++; if (playing) listen(k, 0) }
    fun pause() {
        if (beat >= 0) (minOf(beat, soundAt.size - 1) downTo 0).firstOrNull { soundAt[it] >= 0 }?.let { cursor = soundAt[it] }
        job?.cancel()
    }
    val mark = remember(toks, r) { IntArray(toks.size) { k -> (toks[k] as? Otamatone.Tok.Note)?.let { r.marks.indexOf(it.midi) } ?: -1 } }
    val fx = remember(toks) { toks.map { (it as? Otamatone.Tok.Note)?.fx.orEmpty() } }
    val used = remember(mark) { mark.filter { it >= 0 }.distinct().sorted() }
    val lane = remember(mark) { IntArray(mark.size) { used.indexOf(mark[it]) } }
    val activeMark = sounding?.let { mark[it] } ?: -1
    val bars = remember(toks, perBeat) { Otamatone.measures(toks, perBeat) }
    val hint = when {
        !following -> tr("La tab espera a que toques cada nota", "The tab waits for you to play each note")
        at >= noteKs.size -> tr("¡Terminaste! Elige otra parte o activa Bucle", "You finished! Pick another part or turn on Loop")
        else -> (toks[noteKs[at]] as Otamatone.Tok.Note).midi.let { n ->
            tr("Toca la marca ${r.marks.indexOf(n) + 1} (${Otamatone.noteName(n)})", "Play mark ${r.marks.indexOf(n) + 1} (${Otamatone.noteName(n)})") +
                (if (fx[noteKs[at]].isEmpty()) "" else " · " + Otamatone.fxText(fx[noteKs[at]])) +
                (heard?.let { tr(" · oigo ${Otamatone.noteName(Otamatone.midiOf(it).roundToInt())}", " · I hear ${Otamatone.noteName(Otamatone.midiOf(it).roundToInt())}") } ?: "")
        }
    }

    @Composable
    fun Silence(n: Int, modifier: Modifier) = Box(modifier, contentAlignment = Alignment.Center) {
        Text(if (n > 1) tr("silencio · $n compases", "rest · $n bars") else tr("silencio", "rest"), Modifier.border(2.dp, Lilac, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp), style = Body.copy(fontSize = 12.sp, color = Muted, fontWeight = FontWeight.ExtraBold))
    }
    // A lambda, not ::goTo: two references to a local function count as equal, so a new song would keep the old one.
    val tapNote by rememberUpdatedState<(Int) -> Unit> { goTo(it) }
    // Holding a note puts the "open the mouth" sign on it, or takes it off, in the tab text.
    val holdNote by rememberUpdatedState<(Int) -> Unit> { k ->
        val j = r.tokens.filterIsInstance<Otamatone.Tok.Note>().indexOfFirst { it === toks.getOrNull(k) }
        if (j >= 0) onText(Otamatone.toggleFx(text, j, 'o'))
    }
    // Lazy lists: only what is on screen is built, and the list scrolls itself to the note being heard.
    @Composable
    fun Line() = BoxWithConstraints(Modifier.fillMaxSize()) {
        val rows = remember(bars) { Otamatone.rows(bars) { false } }
        val h = maxHeight
        fun width(m: Otamatone.Measure) = (36.dp * m.slots / m.gap).coerceAtLeast(84.dp)
        val row = sounding?.let { k -> rows.indexOfFirst { b -> b.any { m -> m.notes.any { it.k == k } } } } ?: -1
        val state = rememberLazyListState(row.coerceAtLeast(0))
        val third = with(LocalDensity.current) { (maxWidth / 3).roundToPx() }
        val px = LocalDensity.current.density
        LaunchedEffect(sounding) {
            if (row < 0 || !(playing || following)) return@LaunchedEffect
            // The note being heard stays at a third of the width, with what comes next in view.
            val m = rows[row][0]
            val x = width(m) * m.notes.first { it.k == sounding }.at / m.slots
            state.animateScrollToItem(row, (x.value * px).roundToInt() - third)
        }
        LazyRow(Modifier.fillMaxSize(), state) {
            itemsIndexed(rows) { i, b ->
                val m = b[0]
                if (m.notes.isEmpty()) Column(Modifier.height(h), verticalArrangement = Arrangement.Center) {
                    m.section?.let { Text(it, Modifier.padding(start = 10.dp, bottom = 6.dp), style = Body.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)) }
                    Silence(b.count { it.number > 0 }, Modifier.padding(horizontal = 10.dp))
                } else MeasureView(m, mark, lane, fx, used.size, if (i == row) sounding ?: -1 else -1, width(m), h, listOfNotNull(m.section, m.number.takeIf { it > 0 }).joinToString(" · "), { holdNote(it) }) { tapNote(it) }
            }
        }
    }
    @Composable
    fun Rows() = BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val rows = remember(bars, w) { Otamatone.rows(bars) { m -> (w / 2 - 8.dp) * m.gap / m.slots >= 20.dp } }
        val row = sounding?.let { k -> rows.indexOfFirst { b -> b.any { m -> m.notes.any { it.k == k } } } } ?: -1
        val state = rememberLazyListState((row - 1).coerceAtLeast(0))
        LaunchedEffect(row) { if (row >= 0 && (playing || following)) state.animateScrollToItem((row - 1).coerceAtLeast(0)) }
        val h = 54.dp + (58.dp / (used.size - 1).coerceAtLeast(1)).coerceIn(6.dp, 11.dp) * (used.size - 1).coerceAtLeast(0)
        LazyColumn(Modifier.fillMaxSize(), state) {
            itemsIndexed(rows) { i, b ->
                Column {
                    b[0].section?.let { Text(it, Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp), style = Title.copy(fontSize = 15.sp)) }
                    if (b.all { it.notes.isEmpty() }) Silence(b.count { it.number > 0 }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    else Row { b.forEach { m -> MeasureView(m, mark, lane, fx, used.size, if (i == row) sounding ?: -1 else -1, w / b.size, h, m.number.takeIf { it > 0 }?.toString(), { holdNote(it) }) { tapNote(it) } } }
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(Track))
                }
            }
        }
    }
    @Composable
    fun PlayAlong() = Pill(if (following) tr("Parar", "Stop") else tr("Tocar yo", "Play along"), following, icon = Icons.MIC) {
        if (following) cursor = noteKs.getOrElse(at) { -1 } else if (playing) pause()
        following = !following; heard = null
    }
    @Composable
    fun PlayControls() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val moved = playing || following || startK >= 0  // only then is there a beginning to go back to
        Surface(
            onClick = { if (playing) listen(-1, 0); cursor = -1; round++ }, Modifier.size(44.dp).semantics { contentDescription = tr("Volver al inicio", "Back to the beginning") },
            enabled = moved, shape = CircleShape, color = Soft, border = BorderStroke(2.dp, if (moved) Edge else Track),
        ) { Box(contentAlignment = Alignment.Center) { SvgIcon(Icons.REWIND, if (moved) Ink else Muted.copy(alpha = 0.5f), 18.dp, fill = true) } }
        val label = if (playing) tr("Pausa", "Pause") else if (melody) tr("Escuchar", "Listen") else tr("Empezar", "Start")
        ToyButton(
            if (count > 0) "$count" else "", { if (playing) pause() else listen(startK, 4) },
            Modifier.width(54.dp).semantics { contentDescription = label },
            bg = Orange, fg = Color.White, icon = if (count > 0) null else if (playing) Icons.PAUSE else Icons.PLAY, iconFill = true,
        )
        Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundStep("−", tr("Más lento", "Slower")) { onTempo((bpm - 5).coerceAtLeast(30) to perBeat) }
            Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$bpm", style = Body.copy(fontWeight = FontWeight.Black))
                Text("BPM", style = Body.copy(fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold))
            }
            RoundStep("+", tr("Más rápido", "Faster")) { onTempo((bpm + 5).coerceAtMost(300) to perBeat) }
        }
    }
    @Composable
    fun Options(modifier: Modifier) = FlowRow(modifier, itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(tr("Bucle", "Loop"), loop) { loop = !loop }
        Pill(tr("Metrónomo", "Metronome"), metronome) { metronome = !metronome }
        Pill(tr("Melodía", "Melody"), melody) { melody = !melody }
        Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp)) {
            listOf(0.5f, 0.75f, 1f).forEach { v ->
                val on = speed == v
                Surface(onClick = { speed = v }, Modifier.semantics { selected = on }, shape = RoundedCornerShape(50), color = if (on) Ink else Color.Transparent) {
                    Text("${(v * 100).roundToInt()}%", Modifier.padding(horizontal = 10.dp, vertical = 8.dp), style = Body.copy(color = if (on) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                }
            }
        }
    }

    // The hands are on the Otamatone, not on the phone: the screen stays on while a song plays or waits for notes.
    Column((if (playing || following) Modifier.keepScreenOn() else Modifier).fillMaxSize()) {
        Header {
            Face(52.dp, Edition.Rosa, Mouth.Smile)
            Text(
                buildAnnotatedString { append("Otama"); withStyle(SpanStyle(color = Yellow)) { append("Tab") } },
                Modifier.weight(1f), style = Title.copy(color = Cream, fontSize = 28.sp),
            )
            Surface(onClick = onRange, shape = RoundedCornerShape(50), color = Color.Transparent, border = BorderStroke(2.dp, Cream)) {
                Text("${Otamatone.noteName(low)}–${Otamatone.noteName(high)}", Modifier.padding(horizontal = 12.dp, vertical = 12.dp), style = Body.copy(color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            // Folded, everything to play fits at once and the tab takes the room left. Unfolded, or on a very short screen, the page scrolls.
            val fixed = !unfolded && maxHeight >= 400.dp * LocalDensity.current.fontScale
            Column(
                (if (fixed) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.fillMaxWidth().toyCard(shadow = 3.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable(null, indication = null, enabled = ready, onClickLabel = if (unfolded) tr("Contraer", "Fold") else tr("Expandir", "Unfold")) { unfolded = !unfolded }
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = if (unfolded) 0.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name.ifEmpty { tr("Tu tab de guitarra", "Your guitar tab") }, style = Title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (ready) Text("${setting.label} · ${Otamatone.marksText(r.marks.size)} · ${Otamatone.barsText(Otamatone.bars(r.tokens))}", style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = FontWeight.Bold), maxLines = 1)
                        }
                        if (ready) SvgIcon(if (unfolded) Icons.UNFOLD else Icons.FOLD, Ink)
                    }
                    if (unfolded) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (editing) BasicTextField(
                            text, onText,
                            Modifier.fillMaxWidth().heightIn(min = 72.dp, max = 200.dp).background(Soft, RoundedCornerShape(14.dp))
                                .border(2.dp, Color(0xFFF0A27F), RoundedCornerShape(14.dp)).padding(12.dp)
                                .semantics { contentDescription = tr("Tab de guitarra", "Guitar tab") },
                            textStyle = Body.copy(fontFamily = FontFamily.Monospace, fontSize = 15.sp, lineHeight = 22.sp), cursorBrush = SolidColor(Ink),
                        )
                        if (editing) Text(tr("cuerda + traste · - alarga · . silencio · | compás", "string + fret · - holds · . rest · | bar"), style = Body.copy(fontSize = 12.sp, color = Muted))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToyButton(tr("Abrir archivo", "Open file"), { opening = true }, height = 44.dp)
                            if (!editing) ToyButton(tr("Editar", "Edit"), { editing = true }, bg = Card, height = 44.dp)
                            ToyButton(tr("Guardar", "Save"), { asking = true }, bg = Orange, fg = Color.White, border = null, height = 44.dp)
                            if (ready) {
                                val msg = { Otamatone.shareText(name, bpm, r, text, perBeat) }
                                ToyButton(tr("Compartir", "Share"), { shareTab(context, name, msg()) }, bg = Card, height = 44.dp)
                                ToyButton(tr("Exportar .txt", "Export .txt"), { exporting = msg(); export.launch("${name.ifBlank { "tab" }}.txt") }, bg = Card, height = 44.dp)
                            }
                        }
                        if (ready) {
                            Box(Modifier.fillMaxWidth().height(2.dp).background(Track))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Interruptor", "Switch"), Modifier.weight(1f), style = Body.copy(fontWeight = FontWeight.Black))
                                SettingPicker(setting, best) { job?.cancel(); onSetting(it) }
                            }
                            if (best == setting) Text(tr("${best.label} es la mejor posición para esta canción.", "${best.label} is the best position for this song."), style = Body.copy(fontWeight = FontWeight.Bold, color = TealText))
                            if (r.key != 0) {
                                val n = abs(r.key)
                                Text(
                                    if (r.key > 0) tr("Subí el tono $n ${if (n == 1) "semitono" else "semitonos"} para que quepa en tu calibración.", "I raised the key $n ${if (n == 1) "semitone" else "semitones"} to fit your calibration.")
                                    else tr("Bajé el tono $n ${if (n == 1) "semitono" else "semitonos"} para que quepa en tu calibración.", "I lowered the key $n ${if (n == 1) "semitone" else "semitones"} to fit your calibration."),
                                    style = Body.copy(color = Muted),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Tono", "Key"), Modifier.weight(1f), style = Body.copy(fontWeight = FontWeight.Black))
                                // Rewrites the tab text a semitone at a time, so saving and sharing keep the new key.
                                fun shift(n: Int) = runCatching { onText(Otamatone.transpose(text, n)) }.onFailure { problem = it.message }
                                RoundStep("−", tr("Bajar medio tono", "Down a semitone")) { shift(-1) }
                                Text(tr("medio tono", "semitone"), Modifier.padding(horizontal = 8.dp), style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = FontWeight.Bold))
                                RoundStep("+", tr("Subir medio tono", "Up a semitone")) { shift(1) }
                            }
                            val easy = Otamatone.isEasy(text)
                            Row(Modifier.toggleable(easy, role = androidx.compose.ui.semantics.Role.Switch) { onText(Otamatone.withEasy(text, it)) }, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr("Versión fácil", "Easy version"), style = Body.copy(fontWeight = FontWeight.Black))
                                    Text(tr("Solo ${Otamatone.EASY_MARKS} marcas: las notas poco usadas pasan a la marca más cercana.", "Only ${Otamatone.EASY_MARKS} marks: rarely used notes move to the closest one."), style = Body.copy(fontSize = 13.sp, color = Muted))
                                }
                                Switch(easy, null)
                            }
                            val signs = r.tokens.mapNotNull { (it as? Otamatone.Tok.Note)?.fx }.distinct().joinToString("")
                            if (signs.isNotEmpty()) Text(
                                tr("Adornos: ", "Ornaments: ") + listOf('h' to tr("curva", "curve"), '/' to tr("línea gruesa", "thick line"), 'b' to tr("flecha", "arrow"), '~' to tr("onda", "wave"), 'o' to tr("círculo", "circle"))
                                    .filter { it.first in signs }.joinToString(" · ") { (c, sign) -> "$sign = ${Otamatone.fxText("$c")}" },
                                style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
                result.onFailure { Text(it.message ?: "Error", style = Body.copy(color = OrangeText, fontWeight = FontWeight.Bold)) }
                if (ready) {
                    if (!r.fits) Text(tr("La melodía es más amplia que tu rango calibrado: algunas notas quedan fuera del tallo.", "The melody is wider than your calibrated range: some notes fall off the stem."), style = Body.copy(color = OrangeText, fontWeight = FontWeight.Bold))
                    if (best != null && best != setting) Row(Modifier.fillMaxWidth().background(Glow, RoundedCornerShape(16.dp)).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Para esta canción conviene más ${best.label}.", "${best.label} suits this song better."), Modifier.weight(1f), style = Body.copy(fontWeight = FontWeight.Bold))
                        Pill(tr("Cambiar", "Switch"), false) { job?.cancel(); onSetting(best) }
                    }
                    if (parts.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (-1 until parts.size).forEach { p -> Pill(if (p < 0) tr("Todo", "All") else parts[p].label, p == part) { job?.cancel(); part = p } }
                    }
                    StemStrip(r.marks, activeMark, used, Modifier.clickable(null, indication = null, onClickLabel = tr("Ver el tallo completo", "See the whole stem")) { stem = true })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(3.dp)) {
                            listOf(true to tr("Línea", "Line"), false to tr("Filas", "Rows")).forEach { (h, label) ->
                                Surface(
                                    onClick = { horizontal = h }, Modifier.semantics { selected = horizontal == h },
                                    shape = RoundedCornerShape(50), color = if (horizontal == h) Ink else Color.Transparent,
                                ) { Text(label, Modifier.padding(horizontal = 10.dp, vertical = 8.dp), style = Body.copy(color = if (horizontal == h) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)) }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        PlayAlong()
                        Pill(tr("Práctica", "Practice"), false, icon = Icons.EXPAND, bg = Yellow) { practice = true }
                    }
                    Box((if (fixed) Modifier.weight(1f) else Modifier.height(260.dp)).fillMaxWidth().toyCard(radius = 18.dp, shadow = 0.dp).padding(6.dp)) {
                        key(part, toks.size) { if (horizontal) Line() else Rows() }  // another song or part starts at its beginning
                    }
                }
            }
        }
        if (ready) Column(
            Modifier.fillMaxWidth().background(Card).drawBehind { drawLine(Edge, Offset.Zero, Offset(size.width, 0f), 3.dp.toPx()) }.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (following) Text(hint, style = Body.copy(fontWeight = FontWeight.ExtraBold))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                PlayControls()
                Pill(tr("Ajustes", "Settings"), false) { options = true }
            }
        }
    }
    if (options) ModalBottomSheet({ options = false }, containerColor = Card) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(tr("Ajustes", "Settings"), style = Title)
            Options(Modifier.fillMaxWidth())
        }
    }
    if (stem) AlertDialog(
        onDismissRequest = { stem = false },
        title = { Text(if (part < 0) tr("Marcas en el tallo", "Marks on the stem") else tr("Marcas de ${parts[part].label}", "Marks for ${parts[part].label}")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StemMarks(r.marks, activeMark, used)
                val prefs = remember { context.getSharedPreferences("otamatab", android.content.Context.MODE_PRIVATE) }
                var deluxe by remember { mutableStateOf(prefs.getBoolean("deluxe", false)) }
                Text(tr("Plantilla para imprimir, a tamaño real", "Printable template, at actual size"), style = Body.copy(fontWeight = FontWeight.Black))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((d, label) in listOf(false to tr("Normal", "Classic"), true to "Deluxe"))
                        FilterChip(deluxe == d, { deluxe = d; prefs.edit().putBoolean("deluxe", d).apply() }, { Text(label) })
                }
                ToyButton(tr("Imprimir plantilla", "Print template"), { Stem.print(context, name, r.marks, low, high, deluxe) }, height = 44.dp)
            }
        },
        confirmButton = { TextButton(onClick = { stem = false }) { Text(tr("Cerrar", "Close")) } },
    )
    if (practice) Dialog({ practice = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Landscape while practising; the manifest keeps the activity (and the playback) alive across the turn.
        val activity = LocalActivity.current
        DisposableEffect(Unit) {
            val before = activity?.requestedOrientation
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose { if (before != null) activity.requestedOrientation = before }
        }
        Column(Modifier.keepScreenOn().fillMaxSize().dots()) {
            Header(compact = true) {
                RoundStep("‹", tr("Volver", "Back")) { practice = false }
                Text(name.ifBlank { tr("Modo práctica", "Practice mode") }, Modifier.widthIn(max = 220.dp), style = Title.copy(color = Cream, fontSize = 20.sp), maxLines = 1)
                PlayAlong()
                    Text(hint, Modifier.weight(1f), style = Body.copy(fontSize = 13.sp, color = Lilac, fontWeight = FontWeight.Bold), maxLines = 2)
                if (parts.size > 1) Row(Modifier.border(2.dp, Cream, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundStep("‹", tr("Parte anterior", "Previous part")) { job?.cancel(); part = (part - 1).coerceAtLeast(-1) }
                    Text(if (part < 0) tr("Toda la canción", "Whole song") else "${parts[part].label} · ${part + 1}/${parts.size}", Modifier.padding(horizontal = 6.dp), style = Body.copy(color = Cream, fontWeight = FontWeight.Black))
                    RoundStep("›", tr("Parte siguiente", "Next part")) { job?.cancel(); part = (part + 1).coerceAtMost(parts.size - 1) }
                }
            }
            Column(
                Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StemLine(r.marks, activeMark, used)
                Box(Modifier.fillMaxWidth().weight(1f).toyCard(radius = 22.dp, shadow = 0.dp).padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
                    key(part, toks.size) { Line() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) { PlayControls(); Options(Modifier.weight(1f)) }
            }
        }
    }

    if (choices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { choices = emptyList() },
            title = { Text(if (choices.size > 1) tr("¿Qué instrumento quieres tocar?", "Which instrument do you want to play?") else tr("¿Qué quieres tocar?", "What do you want to play?")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable
                    fun Options(label: String, options: List<String>, sel: Int, onSel: (Int) -> Unit) =
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(label, Modifier.weight(1f), style = Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp))
                            Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp)) {
                                options.forEachIndexed { k, o ->
                                    Surface(onClick = { onSel(k) }, Modifier.semantics { selected = k == sel }, shape = RoundedCornerShape(50), color = if (k == sel) Ink else Color.Transparent) {
                                        Text(o, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = Body.copy(color = if (k == sel) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                                    }
                                }
                            }
                        }
                    val most = choices.maxOf { it.voices }
                    if (most > 1) Options(tr("Voz", "Voice"), (1..most).map { "$it" }, voice) { voice = it; reread() }
                    if (choices.any { it.chords }) Options(tr("En acordes, toca la nota…", "In chords, play the…"), listOf(tr("Aguda", "High"), tr("Grave", "Low")), if (lowest) 1 else 0) { lowest = it == 1; reread() }
                    choices.forEachIndexed { i, t ->
                        Surface(onClick = { pick(t, choices.size > 1) }, shape = RoundedCornerShape(16.dp), color = Soft, border = BorderStroke(2.dp, Edge)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Face(36.dp, Edition.entries[i % Edition.entries.size], Mouth.Closed)
                                Column(Modifier.weight(1f)) {
                                    Text(t.name, style = Body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp))
                                    Text(tr("${t.notes} notas", "${t.notes} notes") + (if (t.voices > 1) tr(" · ${t.voices} voces", " · ${t.voices} voices") else "") + (if (t.chords) tr(" · acordes", " · chords") else ""), style = Body.copy(color = Muted, fontSize = 12.sp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choices = emptyList() }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }

    if (opening) AlertDialog(
        onDismissRequest = { opening = false },
        title = { Text(tr("Abrir un archivo", "Open a file")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Puedes abrir partituras de guitarra en estos formatos:", "You can open guitar scores in these formats:"))
                Text(tr("• Guitar Pro 3 a 8: .gp3, .gp4, .gp5, .gpx y .gp", "• Guitar Pro 3 to 8: .gp3, .gp4, .gp5, .gpx and .gp"), style = Body.copy(fontWeight = FontWeight.Bold))
                Text(tr("• MIDI: .mid", "• MIDI: .mid"), style = Body.copy(fontWeight = FontWeight.Bold))
                Text(tr("Si la canción tiene varios instrumentos, después eliges cuál tocar. La app la pasa a marcas para tu Otamatone.", "If the song has several instruments, you pick one next. The app turns it into marks for your Otamatone."))
                Text(tr("¿Tienes una tab de una página web (e|--0--3--|)? No hace falta un archivo: cópiala y pégala en el cuadro de texto de la tab.", "Got a tab from a website (e|--0--3--|)? No file needed: copy it and paste it in the tab's text box."), style = Body.copy(color = Muted))
                Text(tr("También puedes abrir estos archivos desde otra app, como Archivos o un chat, con Abrir con o Compartir.", "You can also open these files from another app, like Files or a chat, with Open with or Share."), style = Body.copy(color = Muted))
            }
        },
        // Guitar Pro files have no registered MIME type, so the picker shows everything (MIDI too).
        confirmButton = { TextButton(onClick = { opening = false; open.launch(arrayOf("*/*")) }) { Text(tr("Elegir archivo", "Choose file")) } },
        dismissButton = { TextButton(onClick = { opening = false }) { Text(tr("Cancelar", "Cancel")) } },
    )

    problem?.let { msg ->
        AlertDialog(
            onDismissRequest = { problem = null },
            title = { Text(tr("Ups", "Oops")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { problem = null }) { Text(tr("Entendido", "Got it")) } },
        )
    }

    if (asking) {
        var n by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(tr("Guardar tab", "Save tab")) },
            text = { OutlinedTextField(n, { n = it }, label = { Text(tr("Nombre", "Name")) }, singleLine = true) },
            confirmButton = { TextButton(enabled = n.isNotBlank(), onClick = { onSave(n.trim()); asking = false }) { Text(tr("Guardar", "Save")) } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
}

/** Opens Android's share sheet with the text of a tab (see [Otamatone.shareText]). */
private fun shareTab(context: android.content.Context, name: String, msg: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "OtamaTab · ${name.ifBlank { tr("Mi tab", "My tab") }}").putExtra(Intent.EXTRA_TEXT, msg)
    context.startActivity(Intent.createChooser(send, tr("Compartir tab", "Share tab")))
}

// ---------- Mis tabs ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MisTabsScreen(
    saved: Map<String, String>, low: Int, high: Int, tempoOf: (String) -> Pair<Int, Int>, dateOf: (String) -> Long,
    onOpen: (String, String) -> Unit, onNew: () -> Unit, onDelete: (String) -> Unit, onRename: (old: String, new: String) -> Unit,
    onBackup: () -> String, onRestore: (json: String) -> Int,
) {
    var options by remember { mutableStateOf<String?>(null) }  // the tab held down
    var renaming by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var told by remember { mutableStateOf<Pair<String, String>?>(null) }  // (title, message) after a backup or restore
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = onBackup()
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } } }
                .onSuccess { told = tr("Listo", "Done") to tr("Guardé ${saved.size} ${if (saved.size == 1) "tab" else "tabs"} en el respaldo.", "I saved ${saved.size} ${if (saved.size == 1) "tab" else "tabs"} in the backup.") }
                .onFailure { told = tr("Ups", "Oops") to tr("No pude guardar el respaldo.", "I couldn't save the backup.") }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) } } }
                .mapCatching { onRestore(it) }
                .onSuccess { told = tr("Listo", "Done") to tr("Recuperé $it ${if (it == 1) "tab" else "tabs"}.", "I restored $it ${if (it == 1) "tab" else "tabs"}.") }
                .onFailure { told = tr("Ups", "Oops") to ((it as? IllegalArgumentException)?.message ?: tr("No pude abrir ese archivo.", "I couldn't open that file.")) }
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var byName by rememberSaveable { mutableStateOf(false) }  // false = most recently saved first
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header {
            HeaderTitle(Screen.Mis.label, Modifier.weight(1f))
            ToyButton(tr("Nueva", "New"), onNew, bg = Orange, fg = Color.White, border = Cream, height = 44.dp, icon = Icons.PLUS)
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (saved.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Face(120.dp, Edition.Blanco, Mouth.Closed)
                    Text(tr("Aún no guardas tabs", "No saved tabs yet"), style = Title)
                    Text(tr("Escribe una en Tab y toca Guardar.", "Write one in Tab and tap Save."), style = Body.copy(color = Muted))
                }
            }
            if (saved.isNotEmpty()) {
                BasicTextField(
                    query, { query = it },
                    Modifier.fillMaxWidth().background(Card, RoundedCornerShape(50)).border(2.dp, Edge, RoundedCornerShape(50))
                        .padding(horizontal = 18.dp, vertical = 12.dp).semantics { contentDescription = tr("Buscar tab", "Search tabs") },
                    singleLine = true, textStyle = Body.copy(fontSize = 16.sp), cursorBrush = SolidColor(Ink),
                    decorationBox = { inner -> Box { if (query.isEmpty()) Text(tr("Buscar por nombre…", "Search by name…"), style = Body.copy(color = Muted)); inner() } },
                )
                Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp)) {
                    listOf(false to tr("Recientes", "Recent"), true to "A–Z").forEach { (v, label) ->
                        Surface(onClick = { byName = v }, Modifier.semantics { selected = byName == v }, shape = RoundedCornerShape(50), color = if (byName == v) Ink else Color.Transparent) {
                            Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = Body.copy(color = if (byName == v) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                        }
                    }
                }
            }
            val shown = saved.entries.filter { Otamatone.plain(it.key).contains(Otamatone.plain(query.trim())) }
                .let { l -> if (byName) l.sortedBy { Otamatone.plain(it.key) } else l.sortedWith(compareByDescending<Map.Entry<String, String>> { dateOf(it.key) }.thenBy { Otamatone.plain(it.key) }) }
            if (saved.isNotEmpty() && shown.isEmpty()) Text(tr("Ninguna tab se llama así.", "No tab has that name."), Modifier.fillMaxWidth().padding(top = 16.dp), style = Body.copy(color = Muted, textAlign = TextAlign.Center))
            val bodies = Edition.entries
            val mouths = listOf(Mouth.Open, Mouth.Closed, Mouth.Smile)
            shown.forEach { (n, t) ->
                val i = saved.keys.indexOf(n)  // same face and colour whatever the order
                val (bpm, perBeat) = tempoOf(n)
                val r = remember(t, low, high) { runCatching { Otamatone.convert(t, low, high) } }.getOrNull()
                val meta = r?.let { Otamatone.marksText(it.marks.size) + tr(" · ${Otamatone.noteName(it.marks.first())}–${Otamatone.noteName(it.marks.last())}\n$bpm BPM", " · ${Otamatone.noteName(it.marks.first())}–${Otamatone.noteName(it.marks.last())}\n$bpm BPM") } ?: tr("Tiene errores", "Has errors")
                Row(
                    Modifier.fillMaxWidth().toyCard(shadow = 4.dp)
                        .combinedClickable(onClickLabel = tr("Abrir", "Open"), onLongClickLabel = tr("Renombrar o borrar", "Rename or delete"), onLongClick = { options = n }) { onOpen(n, t) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(64.dp).background(markTint(i), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                        Face(50.dp, bodies[i % bodies.size], mouths[i % mouths.size])
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(n, style = Title.copy(fontSize = 17.sp))
                        Text(meta, style = Body.copy(fontSize = 13.sp, color = Muted))
                    }
                    if (r != null) Surface(
                        onClick = { shareTab(context, n, Otamatone.shareText(n, bpm, r, t, perBeat)) },
                        Modifier.size(44.dp).semantics { contentDescription = tr("Compartir $n", "Share $n") }, shape = CircleShape, color = Soft, border = BorderStroke(2.dp, Edge),
                    ) { Box(contentAlignment = Alignment.Center) { SvgIcon(Icons.SHARE, Ink, 20.dp, stroke = 2.4f) } }
                    Box(Modifier.size(44.dp).background(Yellow, CircleShape).border(2.dp, Edge, CircleShape), contentAlignment = Alignment.Center) { SvgIcon(Icons.CHEVRON, Navy, 18.dp, stroke = 3f) }
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved.isNotEmpty()) ToyButton(tr("Respaldar", "Back up"), { backup.launch(tr("OtamaTab-respaldo-${java.time.LocalDate.now()}.json", "OtamaTab-backup-${java.time.LocalDate.now()}.json")) }, Modifier.weight(1f), bg = Card, height = 48.dp)
                ToyButton(tr("Restaurar", "Restore"), { restore.launch(arrayOf("*/*")) }, Modifier.weight(1f), bg = Card, height = 48.dp)
            }
            Text(tr("Respaldar guarda todas tus tabs en un archivo; Restaurar las recupera en este u otro teléfono.", "Back up saves all your tabs in a file; Restore brings them back on this or another phone."), Modifier.fillMaxWidth(), style = Body.copy(fontSize = 13.sp, color = Muted, textAlign = TextAlign.Center))
            if (saved.isNotEmpty()) Text(tr("Mantén presionada una tab para renombrarla o borrarla.", "Press and hold a tab to rename or delete it."), Modifier.fillMaxWidth().padding(top = 8.dp), style = Body.copy(fontSize = 13.sp, color = Muted, textAlign = TextAlign.Center))
        }
    }
    options?.let { n ->
        AlertDialog(
            onDismissRequest = { options = null },
            title = { Text(n) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToyButton(tr("Renombrar", "Rename"), { options = null; renaming = n }, Modifier.fillMaxWidth())
                    ToyButton(tr("Borrar", "Delete"), { options = null; confirm = n }, Modifier.fillMaxWidth(), bg = Card)
                }
            },
            confirmButton = { TextButton(onClick = { options = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
    renaming?.let { old ->
        var new by remember { mutableStateOf(old) }
        val taken = new.trim() != old && new.trim() in saved
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Renombrar tab", "Rename tab")) },
            text = {
                OutlinedTextField(
                    new, { new = it }, label = { Text(tr("Nombre", "Name")) }, singleLine = true, isError = taken,
                    supportingText = if (taken) { { Text(tr("Ya tienes una tab con ese nombre.", "You already have a tab with that name.")) } } else null,
                )
            },
            confirmButton = {
                TextButton(enabled = new.isNotBlank() && !taken, onClick = { if (new.trim() != old) onRename(old, new.trim()); renaming = null }) { Text(tr("Guardar", "Save")) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
    confirm?.let { n ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tr("¿Borrar \"$n\"?", "Delete \"$n\"?")) },
            text = { Text(tr("No se puede deshacer.", "This can't be undone.")) },
            confirmButton = { TextButton(onClick = { onDelete(n); confirm = null }) { Text(tr("Borrar", "Delete")) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
    told?.let { (title, msg) ->
        AlertDialog(
            onDismissRequest = { told = null },
            title = { Text(title) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { told = null }) { Text(tr("Entendido", "Got it")) } },
        )
    }
}

// ---------- Afinador ----------

@Composable
fun AfinadorScreen(marks: List<Int>?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header { HeaderTitle(Screen.Afinador.label) }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (marks.isNullOrEmpty()) {
                Text(tr("Escribe una tab válida en la pantalla Tab para tener marcas que afinar.", "Write a valid tab in the Tab screen to have marks to tune."), style = Body)
                return@Column
            }
            val (micOk, askMic) = rememberMic()
            LaunchedEffect(Unit) { if (!micOk) askMic() }
            var sel by remember { mutableStateOf<Int?>(null) }
            val f = if (micOk) rememberPitch() else null
            val m = f?.let { Otamatone.midiOf(it) }
            val target = (sel ?: m?.let { mm -> marks.indices.minBy { abs(marks[it] - mm) } } ?: 0).coerceIn(marks.indices)
            val cents = m?.let { ((it - marks[target]) * 100).roundToInt() }
            val tuned = cents != null && abs(cents) <= 15

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                marks.indices.forEach { i ->
                    val on = i == target
                    Surface(
                        onClick = { sel = if (sel == i) null else i }, modifier = Modifier.size(56.dp).semantics { selected = on; contentDescription = tr("Marca ${i + 1}", "Mark ${i + 1}") },
                        shape = CircleShape, color = if (on) markColor(i) else Color.White, border = BorderStroke(4.dp, if (on) Ink else markColor(i)),
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text("${i + 1}", style = Body.copy(fontSize = 18.sp, fontWeight = FontWeight.Black, color = if (on) Color.White else Navy)) }
                    }
                }
            }
            Text(if (sel == null) tr("Automático: sigo la marca más cercana", "Automatic: I follow the closest mark") else tr("Toca otra vez la marca para volver a automático", "Tap the mark again to go back to automatic"), style = Body.copy(fontSize = 12.sp, color = Muted))

            Column(Modifier.fillMaxWidth().toyCard(32.dp, 6.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Objetivo · marca ${target + 1}", "Target · mark ${target + 1}"), style = Body.copy(color = Muted, fontWeight = FontWeight.Bold))
                Text(Otamatone.noteName(marks[target]), style = Title.copy(fontSize = 44.sp))
                Gauge(cents, if (f == null) Mouth.Closed else if (tuned) Mouth.Smile else Mouth.Open)
                Text(
                    if (m == null) tr("Toca una nota en el Otamatone…", "Play a note on the Otamatone…")
                    else tr("Oigo", "I hear") + " ${Otamatone.noteName(m.roundToInt())} · ${if (cents!! > 0) "+" else ""}$cents cents",
                    style = Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
            }

            val (icon, title, sub) = when {
                !micOk -> Triple(Icons.MIC, tr("Necesito el micrófono", "I need the microphone"), tr("para escuchar tu Otamatone", "to hear your Otamatone"))
                cents == null -> Triple(Icons.MIC, tr("Toca la marca ${target + 1}", "Play mark ${target + 1}"), tr("presiona el tallo y te escucho", "press the stem and I'll listen"))
                tuned -> Triple(Icons.CHECK, tr("¡Afinado!", "In tune!"), tr("pega la cinta aquí", "stick the tape here"))
                cents < 0 -> Triple(Icons.DOWN, tr("Baja un poco el dedo", "Move your finger down a bit"), tr("hacia la cara, hasta que sonría", "toward the face, until it smiles"))
                else -> Triple(Icons.UP, tr("Sube un poco el dedo", "Move your finger up a bit"), tr("hacia la cabeza, hasta que sonría", "toward the top, until it smiles"))
            }
            Row(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SvgIcon(icon, Yellow, 36.dp, stroke = 3f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = Title.copy(color = Cream, fontSize = 19.sp))
                    Text(sub, style = Body.copy(color = Lilac))
                }
            }
            if (!micOk) ToyButton(tr("Dar permiso de micrófono", "Allow the microphone"), askMic)
        }
    }
}

// ---------- Calibrar ----------

@Composable
fun CalibrarScreen(setting0: Setting, ranges0: Map<Setting, IntRange>, onSave: (Setting, Map<Setting, IntRange>) -> Unit) {
    var setting by remember { mutableStateOf(setting0) }
    var ranges by remember { mutableStateOf(ranges0) }  // the three positions, so switching keeps what was measured
    val range = ranges.getValue(setting)
    fun set(low: Int, high: Int) { ranges = ranges + (setting to low..high) }
    val bad = ranges.entries.find { it.value.first >= it.value.last }?.key
    val (micOk, askMic) = rememberMic()
    LaunchedEffect(Unit) { if (!micOk) askMic() }
    val heard = if (micOk) rememberPitch() else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header { HeaderTitle(tr("Calibra tu Otamatone", "Calibrate your Otamatone")) }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Interruptor", "Switch"), Modifier.weight(1f), style = Title)
                SettingPicker(setting) { setting = it }
            }
            Text(
                if (range == setting.factory) tr("${setting.label}: rango aproximado. Pon el interruptor del Otamatone en ${setting.label} y mídelo.", "${setting.label}: approximate range. Set the Otamatone's switch to ${setting.label} and measure it.")
                else tr("${setting.label}: calibrado por ti.", "${setting.label}: calibrated by you."),
                style = Body.copy(color = Muted),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CalibStem()
                Column(Modifier.weight(1f).height(290.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    StepCard(tr("1 · Arriba", "1 · Top"), tr("Presiona junto a la cabeza: es la nota más grave.", "Press at the top end of the stem: it is the lowest note."), Orange, OrangeText)
                    StepCard(tr("2 · Abajo", "2 · Bottom"), tr("Presiona cerca de la cara: es la nota más aguda.", "Press near the face: it is the highest note."), Teal, TealText)
                }
            }
            Row(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SvgIcon(Icons.MIC, Yellow, 24.dp)
                Text(tr("Oigo", "I hear"), Modifier.weight(1f), style = Body.copy(color = Cream, fontWeight = FontWeight.Bold))
                Text(heard?.let { Otamatone.noteName(Otamatone.midiOf(it).roundToInt()) } ?: "—", style = Title.copy(color = Cream, fontSize = 28.sp))
            }
            if (!micOk) ToyButton(tr("Dar permiso de micrófono", "Allow the microphone"), askMic)
            RangeRow(tr("Grave", "Low"), range.first, { set(it, range.last) }, heard, OrangeDark)
            RangeRow(tr("Aguda", "High"), range.last, { set(range.first, it) }, heard, TealDark)
            if (bad != null) Text(tr("En ${bad.label}, la más grave tiene que ser menor que la más aguda.", "In ${bad.label}, the lowest has to be below the highest."), style = Body.copy(color = OrangeText, fontWeight = FontWeight.Bold))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToyButton(tr("Guardar", "Save"), { onSave(setting, ranges) }, Modifier.weight(1f), enabled = bad == null, height = 52.dp)
                ToyButton(tr("De fábrica", "Default"), { ranges = ranges + (setting to setting.factory) }, bg = Color.Transparent, height = 52.dp)
            }
        }
    }
}

/** Low / Mid / High, like the switch on the instrument; a star marks the [best] one for the song. */
@Composable
private fun SettingPicker(setting: Setting, best: Setting? = null, onPick: (Setting) -> Unit) {
    Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp)) {
        Setting.entries.forEach { s ->
            val on = s == setting
            Surface(
                onClick = { onPick(s) },
                Modifier.semantics { selected = on; if (s == best) contentDescription = tr("${s.label}, recomendado", "${s.label}, recommended") },
                shape = RoundedCornerShape(50), color = if (on) Ink else Color.Transparent,
            ) { Text(if (s == best) "★ ${s.label}" else s.label, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = Body.copy(color = if (on) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)) }
        }
    }
}

@Composable
private fun StepCard(title: String, text: String, border: Color, titleColor: Color) {
    Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(20.dp)).border(3.dp, border, RoundedCornerShape(20.dp)).padding(12.dp)) {
        Text(title, style = Title.copy(fontSize = 16.sp, color = titleColor))
        Text(text, style = Body.copy(lineHeight = 19.sp))
    }
}

@Composable
private fun RangeRow(label: String, value: Int, set: (Int) -> Unit, heard: Float?, color: Color) {
    Row(
        Modifier.fillMaxWidth().toyCard(22.dp, 0.dp).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, Modifier.width(48.dp), style = Body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
        RoundStep("−", tr("Bajar nota $label", "$label note down")) { set((value - 1).coerceAtLeast(24)) }
        Text(Otamatone.noteName(value), Modifier.width(56.dp), style = Title.copy(fontSize = 20.sp, textAlign = TextAlign.Center))
        RoundStep("+", tr("Subir nota $label", "$label note up")) { set((value + 1).coerceAtMost(108)) }
        // Both rows say "Usar", so the screen reader also hears which note it sets.
        ToyButton(tr("Usar", "Use"), { heard?.let { set(Otamatone.midiOf(it).roundToInt()) } }, Modifier.weight(1f).semantics { contentDescription = tr("Usar la nota que oigo como nota ${label.lowercase()}", "Use the note I hear as the ${label.lowercase()} note") }, bg = color, fg = Color.White, border = null, height = 44.dp, enabled = heard != null)
    }
}

// ---------- Acerca de ----------

@Composable
fun AcercaScreen() {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val version = remember { Update.installed(context) }
    var tries by remember { mutableIntStateOf(0) }
    var latest by remember { mutableStateOf<Result<Update.Release?>?>(null) }  // null while asking; success(null) = up to date
    var updating by remember { mutableStateOf(false) }
    LaunchedEffect(tries) { latest = null; latest = withContext(Dispatchers.IO) { runCatching { Update.check(version) } } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header { HeaderTitle(tr("Acerca de", "About")) }
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Face(110.dp, Edition.Rosa, Mouth.Smile)
            Text("OtamaTab", style = Title.copy(fontSize = 28.sp))
            AboutCard(tr("Versión", "Version"), version) {}
            val release = latest?.getOrNull()
            AboutCard(
                tr("Actualizaciones", "Updates"),
                when {
                    latest == null -> tr("Buscando…", "Checking…")
                    latest!!.isFailure -> tr("No pude revisar. ¿Hay internet?", "I couldn't check. Is there internet?")
                    release == null -> tr("Tienes la última versión", "You have the latest version")
                    else -> tr("Disponible: ${release.version}", "Available: ${release.version}")
                },
            ) {
                if (release != null) ToyButton(tr("Actualizar", "Update"), { updating = true }, height = 44.dp)
                else if (latest != null) ToyButton(tr("Revisar", "Check"), { tries++ }, bg = Soft, height = 44.dp)
            }
            val activity = LocalActivity.current
            var theme by remember { mutableStateOf(Theme.saved(context)) }
            Column(Modifier.fillMaxWidth().toyCard(22.dp, 0.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Tema", "Theme"), style = Body.copy(fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Bold))
                Row(Modifier.fillMaxWidth().border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp)) {
                    Theme.entries.forEach { t ->
                        val on = t == theme
                        Surface(
                            onClick = { if (!on && activity != null) { theme = t; t.use(activity) } }, Modifier.weight(1f).semantics { selected = on },
                            shape = RoundedCornerShape(50), color = if (on) Ink else Color.Transparent,
                        ) { Text(t.label, Modifier.padding(vertical = 10.dp), style = Body.copy(color = if (on) Page else Ink, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)) }
                    }
                }
            }
            fun open(url: String) { runCatching { links.openUri(url) } }  // a phone without a browser has nothing to open it
            AboutCard(tr("Desarrollador", "Developer"), "Joseph (Jose94D)") {
                ToyButton(tr("Perfil", "Profile"), { open("https://github.com/Jose94D") }, bg = Soft, height = 44.dp)
            }
            AboutCard(tr("Página web", "Website"), "jose94d.github.io/OtamaTab") {
                ToyButton(tr("Abrir", "Open"), { open("https://jose94d.github.io/OtamaTab/") }, bg = Soft, height = 44.dp)
            }
            AboutCard(tr("Repositorio", "Repository"), "github.com/Jose94D/OtamaTab") {
                ToyButton(tr("Abrir", "Open"), { open(Update.REPO) }, bg = Soft, height = 44.dp)
            }
            if (updating && release != null) UpdateDialog(release) { updating = false }
        }
    }
}

@Composable
private fun AboutCard(label: String, value: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().toyCard(22.dp, 0.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = Body.copy(fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Bold))
            Text(value, style = Body.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold))
        }
        action()
    }
}
