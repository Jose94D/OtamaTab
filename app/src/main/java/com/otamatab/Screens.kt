package com.otamatab

import android.content.Intent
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

// ---------- Tab ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabScreen(
    text: String, onText: (String) -> Unit, result: Result<Otamatone.Result>,
    low: Int, high: Int, name: String, setting: Setting, best: Setting?, onSetting: (Setting) -> Unit,
    onSave: (String) -> Unit, onRange: () -> Unit,
    onImport: (text: String, name: String) -> Unit,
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
    var horizontal by rememberSaveable { mutableStateOf(false) }
    var practice by rememberSaveable { mutableStateOf(false) }
    var loop by remember { mutableStateOf(false) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var asking by remember { mutableStateOf(false) }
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

    fun pick(t: GuitarPro.Track, many: Boolean) {
        onImport(t.text, if (many) "$song · ${t.name}" else song)
        onTempo(t.bpm to t.perBeat)
        editing = false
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
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    song = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }?.substringBeforeLast('.') ?: tr("Canción", "Song")
                    val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                    voice = 0; lowest = false
                    GuitarPro.read(bytes).also { file = bytes }
                }
            }.onSuccess { if (it.size == 1 && it[0].voices == 1 && !it[0].chords) pick(it[0], false) else choices = it }
             .onFailure { problem = (it as? IllegalArgumentException)?.message ?: tr("No pude abrir ese archivo.", "I couldn't open that file.") }
        }
    }

    // The hands are on the Otamatone, not on the phone: the screen stays on while a song plays or waits for notes.
    Column((if (playing || following) Modifier.keepScreenOn() else Modifier).fillMaxSize().verticalScroll(rememberScrollState())) {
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
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.fillMaxWidth().toyCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(name.ifEmpty { tr("Tu tab de guitarra", "Your guitar tab") }, style = Title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
                if (!editing) result.getOrNull()?.let { r ->
                    Text(tr("${r.tokens.count { it is Otamatone.Tok.Note }} notas · ${Otamatone.bars(r.tokens)} compases · $bpm BPM", "${r.tokens.count { it is Otamatone.Tok.Note }} notes · ${Otamatone.bars(r.tokens)} bars · $bpm BPM"), style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = FontWeight.Bold))
                }
                if (editing) BasicTextField(
                    text, onText,
                    Modifier.fillMaxWidth().heightIn(min = 72.dp, max = 200.dp).background(Soft, RoundedCornerShape(14.dp))
                        .border(2.dp, Color(0xFFF0A27F), RoundedCornerShape(14.dp)).padding(12.dp)
                        .semantics { contentDescription = tr("Tab de guitarra", "Guitar tab") },
                    textStyle = Body.copy(fontFamily = FontFamily.Monospace, fontSize = 15.sp, lineHeight = 22.sp), cursorBrush = SolidColor(Ink),
                )
                if (editing) Text(tr("cuerda + traste · - alarga · . silencio · | compás", "string + fret · - holds · . rest · | bar"), style = Body.copy(fontSize = 12.sp, color = Muted))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Guitar Pro files have no registered MIME type, so the picker shows everything.
                    ToyButton(tr("Abrir Guitar Pro", "Open Guitar Pro"), { open.launch(arrayOf("*/*")) }, Modifier.weight(1f), height = 44.dp)
                    if (!editing) ToyButton(tr("Editar", "Edit"), { editing = true }, bg = Card, height = 44.dp)
                    ToyButton(tr("Guardar", "Save"), { asking = true }, bg = Orange, fg = Color.White, border = null, height = 44.dp)
                }
            }

            result.onFailure { Text(it.message ?: "Error", style = Body.copy(color = OrangeText, fontWeight = FontWeight.Bold)) }
            result.onSuccess { r ->
                if (!r.fits) Text(tr("La melodía es más amplia que tu rango calibrado: algunas notas quedan fuera del tallo.", "The melody is wider than your calibrated range: some notes fall off the stem."), style = Body.copy(color = OrangeText, fontWeight = FontWeight.Bold))
                Column(Modifier.fillMaxWidth().toyCard(shadow = 0.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Interruptor", "Switch"), Modifier.weight(1f), style = Title)
                        SettingPicker(setting, best) { job?.cancel(); onSetting(it) }
                    }
                    if (best != null) Text(
                        if (best == setting) tr("${best.label} es la mejor posición para esta canción.", "${best.label} is the best position for this song.")
                        else tr("Para esta canción conviene más ${best.label}.", "${best.label} suits this song better."),
                        style = Body.copy(fontWeight = FontWeight.Bold, color = if (best == setting) TealText else OrangeText),
                    )
                    if (r.key != 0) {
                        val n = abs(r.key)
                        Text(
                            if (r.key > 0) tr("Subí el tono $n ${if (n == 1) "semitono" else "semitonos"} para que quepa en tu calibración.", "I raised the key $n ${if (n == 1) "semitone" else "semitones"} to fit your calibration.")
                            else tr("Bajé el tono $n ${if (n == 1) "semitono" else "semitonos"} para que quepa en tu calibración.", "I lowered the key $n ${if (n == 1) "semitone" else "semitones"} to fit your calibration."),
                            style = Body.copy(color = Muted),
                        )
                    }
                }
                val parts = remember(r) { Otamatone.parts(r.tokens) }
                var part by remember(parts.size) { mutableIntStateOf(-1) }  // -1 = whole song; kept when transposing
                val toks = if (part in parts.indices) parts[part].tokens else r.tokens
                if (parts.size > 1) {
                    Text(tr("Partes", "Parts"), style = Title)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (-1 until parts.size).forEach { p ->
                            val on = p == part
                            Surface(
                                onClick = { job?.cancel(); part = p }, Modifier.size(74.dp, 60.dp).semantics { selected = on },
                                shape = RoundedCornerShape(18.dp), color = if (on) Ink else Card, border = BorderStroke(3.dp, Edge),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    val fg = if (on) Page else Ink
                                    Text(if (p < 0) tr("Todo", "All") else "${p + 1}", style = Title.copy(color = fg, fontSize = if (p < 0) 16.sp else 20.sp))
                                    Text(if (p < 0) tr("${parts.size} partes", "${parts.size} parts") else parts[p].label, Modifier.padding(horizontal = 4.dp), style = Body.copy(color = fg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold), maxLines = 1)
                                }
                            }
                        }
                    }
                }
                // Beat where each token starts (same counting as Otamatone.timeline) and the mark sounding now.
                // Per-token facts, each in one pass (long songs have thousands of tokens).
                val holdsAfter = remember(toks) { IntArray(toks.size).also { h -> for (k in toks.size - 2 downTo 0) if (toks[k + 1] == Otamatone.Tok.Hold) h[k] = h[k + 1] + 1 } }
                val restRun = remember(toks) {  // rests in the run of rests/holds starting at k
                    IntArray(toks.size).also { c -> for (k in toks.indices.reversed()) if (toks[k] == Otamatone.Tok.Rest || toks[k] == Otamatone.Tok.Hold) c[k] = (if (k + 1 < toks.size) c[k + 1] else 0) + (if (toks[k] == Otamatone.Tok.Rest) 1 else 0) }
                }
                val soundAt = remember(toks) {  // beat slot -> index of the note sounding then, or -1
                    val out = mutableListOf<Int>(); var last = -1
                    toks.forEachIndexed { k, t -> when (t) { is Otamatone.Tok.Note -> { last = k; out += k }; Otamatone.Tok.Hold -> out += last; Otamatone.Tok.Rest -> { last = -1; out += -1 }; else -> {} } }
                    out.toIntArray()
                }
                // What gets drawn: token indices, one line per line of the tab ("# Section" starts its own line).
                val lines = remember(toks) {
                    val ls = mutableListOf(mutableListOf<Int>())
                    toks.forEachIndexed { k, t ->
                        val shown = when (t) {
                            Otamatone.Tok.Newline -> { if (ls.last().isNotEmpty()) ls += mutableListOf<Int>(); false }
                            is Otamatone.Tok.Section -> { if (ls.last().isNotEmpty()) ls += mutableListOf<Int>(); true }
                            Otamatone.Tok.Hold -> k == 0 || toks[k - 1] != Otamatone.Tok.Hold && toks[k - 1] !is Otamatone.Tok.Note && toks[k - 1] != Otamatone.Tok.Rest
                            Otamatone.Tok.Rest -> k == 0 || toks[k - 1] != Otamatone.Tok.Rest
                            else -> true
                        }
                        if (shown) ls.last() += k
                    }
                    ls.filter { it.isNotEmpty() }
                }
                val flat = remember(lines) { lines.flatten() }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (part < 0) tr("Marcas en el tallo", "Marks on the stem") else tr("Marcas de ${parts[part].label}", "Marks for ${parts[part].label}"), Modifier.weight(1f), style = Title)
                    // Rewrites the tab text a semitone at a time, so saving and sharing keep the new key.
                    fun shift(n: Int) = runCatching { onText(Otamatone.transpose(text, n)) }.onFailure { problem = it.message }
                    Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundStep("−", tr("Bajar medio tono", "Down a semitone")) { shift(-1) }
                        Text(tr("Tono", "Key"), Modifier.padding(horizontal = 4.dp), style = Body.copy(fontWeight = FontWeight.Black, fontSize = 13.sp))
                        RoundStep("+", tr("Subir medio tono", "Up a semitone")) { shift(1) }
                    }
                }
                val used = remember(toks) { toks.filterIsInstance<Otamatone.Tok.Note>().map { r.marks.indexOf(it.midi) }.distinct().sorted() }
                StemMarks(r.marks, sounding?.let { r.marks.indexOf((toks[it] as Otamatone.Tok.Note).midi) } ?: -1, used)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Tab para Otamatone", "Otamatone tab"), Modifier.weight(1f), style = Title)
                    Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(3.dp)) {
                        listOf(false to tr("Filas", "Rows"), true to tr("Línea", "Line")).forEach { (h, label) ->
                            Surface(
                                onClick = { horizontal = h }, Modifier.semantics { selected = horizontal == h },
                                shape = RoundedCornerShape(50), color = if (horizontal == h) Ink else Color.Transparent,
                            ) { Text(label, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = Body.copy(color = if (horizontal == h) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)) }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().toyCard(shadow = 0.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Fine grids (triplets, 32nds) have many slots per beat, so each slot draws narrower.
                    val slot = 22f * 4 / maxOf(4, perBeat)
                    // One drawn token. A note carries its holds as one bar, so a hold never wraps alone.
                    @Composable
                    fun Cell(k: Int) = when (val t = toks[k]) {
                        is Otamatone.Tok.Note -> Row(Modifier.clickable(null, indication = null, onClickLabel = tr("Empezar aquí", "Start here")) { goTo(k) }, verticalAlignment = Alignment.CenterVertically) {
                            val i = r.marks.indexOf(t.midi)
                            MarkDot(i, 34.dp, filled = true, active = k == sounding)
                            if (holdsAfter[k] > 0) Box(Modifier.padding(start = 2.dp).size((holdsAfter[k] * slot - 2).dp, 8.dp).background(markColor(i), RoundedCornerShape(4.dp)))
                        }
                        Otamatone.Tok.Hold -> Box(Modifier.size(20.dp, 8.dp).background(Lilac, RoundedCornerShape(4.dp)))
                        Otamatone.Tok.Rest -> if (restRun[k] <= 1) Box(Modifier.size(10.dp).background(Lilac, CircleShape))
                            else Text(tr("silencio", "rest"), Modifier.border(2.dp, Lilac, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp), style = Body.copy(fontSize = 11.sp, color = Muted, fontWeight = FontWeight.ExtraBold))
                        Otamatone.Tok.Bar -> Box(Modifier.padding(horizontal = 4.dp).size(3.dp, 30.dp).background(Ink, RoundedCornerShape(2.dp)))
                        is Otamatone.Tok.Section -> Text(t.name, Modifier.background(Ink, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp), style = Body.copy(color = Page, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold))
                        Otamatone.Tok.Newline -> {}
                    }
                    // Lazy lists: only what is on screen is built, and the list scrolls itself to the note being heard.
                    @Composable
                    fun Line(modifier: Modifier) {
                        val at = flat.indexOf(sounding ?: -1)
                        val state = rememberLazyListState((at - 2).coerceAtLeast(0))
                        LaunchedEffect(at) { if (at >= 0 && (playing || following)) state.animateScrollToItem((at - 2).coerceAtLeast(0)) }
                        LazyRow(modifier, state, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            items(flat, key = { it }) { Cell(it) }
                        }
                    }
                    val playRow: @Composable (Modifier) -> Unit = { m -> Row(m, verticalAlignment = Alignment.CenterVertically) {
                        val moved = playing || following || startK >= 0  // then there is a way back to the beginning
                        if (moved) {
                            Surface(
                                onClick = { if (playing) listen(-1, 0); cursor = -1; round++ }, Modifier.size(44.dp).semantics { contentDescription = tr("Volver al inicio", "Back to the beginning") },
                                shape = CircleShape, color = Soft, border = BorderStroke(2.dp, Edge),
                            ) { Box(contentAlignment = Alignment.Center) { SvgIcon(Icons.REWIND, Ink, 18.dp, fill = true) } }
                            Spacer(Modifier.width(8.dp))
                        }
                        val label = if (playing) tr("Pausa", "Pause") else if (melody) tr("Escuchar", "Listen") else tr("Empezar", "Start")
                        ToyButton(
                            if (count > 0) "$count…" else if (moved) "" else label,
                            { if (playing) pause() else listen(startK, 4) },
                            Modifier.semantics { contentDescription = label },
                            bg = Orange, fg = Color.White, icon = if (playing) Icons.PAUSE else Icons.PLAY, iconFill = true,
                        )
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoundStep("−", tr("Más lento", "Slower")) { onTempo((bpm - 5).coerceAtLeast(30) to perBeat) }
                            Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$bpm", style = Body.copy(fontWeight = FontWeight.Black))
                                Text("BPM", style = Body.copy(fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold))
                            }
                            RoundStep("+", tr("Más rápido", "Faster")) { onTempo((bpm + 5).coerceAtMost(300) to perBeat) }
                        }
                    } }
                    val loopRow: @Composable (Modifier) -> Unit = { m -> FlowRow(m, itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { loop = !loop }, Modifier.semantics { selected = loop },
                            shape = RoundedCornerShape(50), color = if (loop) Ink else Card, border = BorderStroke(2.dp, Edge),
                        ) { Text(tr("Bucle", "Loop"), Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = Body.copy(color = if (loop) Page else Ink, fontWeight = FontWeight.ExtraBold)) }
                        Surface(
                            onClick = { metronome = !metronome }, Modifier.semantics { selected = metronome },
                            shape = RoundedCornerShape(50), color = if (metronome) Ink else Card, border = BorderStroke(2.dp, Edge),
                        ) { Text(tr("Metrónomo", "Metronome"), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = Body.copy(color = if (metronome) Page else Ink, fontWeight = FontWeight.ExtraBold)) }
                        Surface(
                            onClick = { melody = !melody }, Modifier.semantics { selected = melody },
                            shape = RoundedCornerShape(50), color = if (melody) Ink else Card, border = BorderStroke(2.dp, Edge),
                        ) { Text(tr("Melodía", "Melody"), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = Body.copy(color = if (melody) Page else Ink, fontWeight = FontWeight.ExtraBold)) }
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.border(2.dp, Edge, RoundedCornerShape(50)).padding(2.dp)) {
                            listOf(0.5f, 0.75f, 1f).forEach { v ->
                                val on = speed == v
                                Surface(onClick = { speed = v }, Modifier.semantics { selected = on }, shape = RoundedCornerShape(50), color = if (on) Ink else Color.Transparent) {
                                    Text("${(v * 100).roundToInt()}%", Modifier.padding(horizontal = 10.dp, vertical = 8.dp), style = Body.copy(color = if (on) Page else Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                                }
                            }
                        }
                    } }
                    val followRow: @Composable (Modifier, Color) -> Unit = { m, hint ->
                        Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ToyButton(
                                if (following) tr("Parar", "Stop") else tr("Tocar yo", "Play along"), { if (following) cursor = noteKs.getOrElse(at) { -1 } else if (playing) pause(); following = !following; heard = null },
                                bg = if (following) Ink else Card, fg = if (following) Page else Ink, icon = Icons.MIC, height = 44.dp,
                            )
                            Text(
                                when {
                                    !following -> tr("La tab espera a que toques cada nota", "The tab waits for you to play each note")
                                    at >= noteKs.size -> tr("¡Terminaste! Elige otra parte o activa Bucle", "You finished! Pick another part or turn on Loop")
                                    else -> (toks[noteKs[at]] as Otamatone.Tok.Note).midi.let { n ->
                                        tr("Toca la marca ${r.marks.indexOf(n) + 1} (${Otamatone.noteName(n)})", "Play mark ${r.marks.indexOf(n) + 1} (${Otamatone.noteName(n)})") +
                                            (heard?.let { tr(" · oigo ${Otamatone.noteName(Otamatone.midiOf(it).roundToInt())}", " · I hear ${Otamatone.noteName(Otamatone.midiOf(it).roundToInt())}") } ?: "")
                                    }
                                },
                                Modifier.weight(1f), style = Body.copy(fontSize = 13.sp, color = hint, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                    playRow(Modifier)
                    loopRow(Modifier)
                    followRow(Modifier, Muted)
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Track))
                    if (horizontal) Line(Modifier.fillMaxWidth().padding(vertical = 10.dp))
                    else {
                        val lineOf = remember(lines) { IntArray(toks.size).also { a -> lines.forEachIndexed { li, l -> l.forEach { a[it] = li } } } }
                        val at = sounding?.let { lineOf[it] } ?: -1
                        val state = rememberLazyListState((at - 1).coerceAtLeast(0))
                        LaunchedEffect(at) { if (at >= 0 && (playing || following)) state.animateScrollToItem((at - 1).coerceAtLeast(0)) }
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp), state, contentPadding = PaddingValues(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(lines) { _, line ->
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                    line.forEach { Cell(it) }
                                }
                            }
                        }
                    }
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
                                followRow(Modifier.weight(1f), Lilac)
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
                                StemLine(r.marks, sounding?.let { r.marks.indexOf((toks[it] as Otamatone.Tok.Note).midi) } ?: -1, used)
                                Box(Modifier.fillMaxWidth().weight(1f).toyCard(radius = 22.dp, shadow = 0.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                                    Line(Modifier.fillMaxWidth())
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { playRow(Modifier.weight(1f)); loopRow(Modifier.weight(1.65f)) }
                            }
                        }
                    }
                }
                ToyButton(tr("Modo práctica", "Practice mode"), { practice = true }, Modifier.fillMaxWidth(), height = 56.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val msg = { Otamatone.shareText(name, bpm, r, text, perBeat) }
                    ToyButton(tr("Compartir", "Share"), { shareTab(context, name, msg()) }, Modifier.weight(1f), bg = Card, height = 48.dp)
                    ToyButton(tr("Exportar .txt", "Export .txt"), { exporting = msg(); export.launch("${name.ifBlank { "tab" }}.txt") }, Modifier.weight(1f), bg = Card, height = 48.dp)
                }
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
                val meta = r?.let { tr("${it.marks.size} marcas · ${Otamatone.noteName(it.marks.first())}–${Otamatone.noteName(it.marks.last())}\n$bpm BPM", "${it.marks.size} marks · ${Otamatone.noteName(it.marks.first())}–${Otamatone.noteName(it.marks.last())}\n$bpm BPM") } ?: tr("Tiene errores", "Has errors")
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
