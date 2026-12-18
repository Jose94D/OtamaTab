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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Screen(val label: String, val icon: String) {
    Tab("Tab", Icons.NOTE), Mis("Mis tabs", Icons.BOOKMARK), Afinador("Afinador", Icons.MIC), Calibrar("Calibrar", Icons.SLIDERS)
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
                    Text(s.label, style = Body.copy(color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp))
                }
            }
        }
    }
}

@Composable
private fun RoundStep(text: String, desc: String, onClick: () -> Unit) {
    Surface(onClick = onClick, Modifier.size(44.dp).semantics { contentDescription = desc }, shape = CircleShape, color = Cream, border = BorderStroke(2.dp, Navy)) {
        Box(contentAlignment = Alignment.Center) { Text(text, style = Body.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)) }
    }
}

// ---------- Tab ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabScreen(
    text: String, onText: (String) -> Unit, result: Result<Otamatone.Result>,
    low: Int, high: Int, name: String, onSave: (String) -> Unit, onRange: () -> Unit,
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
                .onFailure { problem = "No pude guardar el archivo." }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    song = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }?.substringBeforeLast('.') ?: "Canción"
                    val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                    voice = 0; lowest = false
                    GuitarPro.read(bytes).also { file = bytes }
                }
            }.onSuccess { if (it.size == 1 && it[0].voices == 1 && !it[0].chords) pick(it[0], false) else choices = it }
             .onFailure { problem = (it as? IllegalArgumentException)?.message ?: "No pude abrir ese archivo." }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
                Text(name.ifEmpty { "Tu tab de guitarra" }, style = Title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
                if (!editing) result.getOrNull()?.let { r ->
                    Text("${r.tokens.count { it is Otamatone.Tok.Note }} notas · ${Otamatone.bars(r.tokens)} compases · $bpm BPM", style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = FontWeight.Bold))
                }
                if (editing) BasicTextField(
                    text, onText,
                    Modifier.fillMaxWidth().heightIn(min = 72.dp, max = 200.dp).background(Cream, RoundedCornerShape(14.dp))
                        .border(2.dp, Color(0xFFF0A27F), RoundedCornerShape(14.dp)).padding(12.dp)
                        .semantics { contentDescription = "Tab de guitarra" },
                    textStyle = Body.copy(fontFamily = FontFamily.Monospace, fontSize = 15.sp, lineHeight = 22.sp),
                )
                if (editing) Text("cuerda + traste · - alarga · . silencio · | compás", style = Body.copy(fontSize = 12.sp, color = Muted))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Guitar Pro files have no registered MIME type, so the picker shows everything.
                    ToyButton("Abrir Guitar Pro", { open.launch(arrayOf("*/*")) }, Modifier.weight(1f), height = 44.dp)
                    if (!editing) ToyButton("Editar", { editing = true }, bg = Color.White, height = 44.dp)
                    ToyButton("Guardar", { asking = true }, bg = Orange, fg = Color.White, border = null, height = 44.dp)
                }
            }

            result.onFailure { Text(it.message ?: "Error", style = Body.copy(color = OrangeDark, fontWeight = FontWeight.Bold)) }
            result.onSuccess { r ->
                if (!r.fits) Text("La melodía es más amplia que tu rango calibrado: algunas notas quedan fuera del tallo.", style = Body.copy(color = OrangeDark, fontWeight = FontWeight.Bold))
                val parts = remember(r) { Otamatone.parts(r.tokens) }
                var part by remember(parts.size) { mutableIntStateOf(-1) }  // -1 = whole song; kept when transposing
                val toks = if (part in parts.indices) parts[part].tokens else r.tokens
                if (parts.size > 1) {
                    Text("Partes", style = Title)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (-1 until parts.size).forEach { p ->
                            val on = p == part
                            Surface(
                                onClick = { job?.cancel(); part = p }, Modifier.size(74.dp, 60.dp).semantics { selected = on },
                                shape = RoundedCornerShape(18.dp), color = if (on) Navy else Color.White, border = BorderStroke(3.dp, Navy),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    val fg = if (on) Cream else Navy
                                    Text(if (p < 0) "Todo" else "${p + 1}", style = Title.copy(color = fg, fontSize = if (p < 0) 16.sp else 20.sp))
                                    Text(if (p < 0) "${parts.size} partes" else parts[p].label, Modifier.padding(horizontal = 4.dp), style = Body.copy(color = fg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold), maxLines = 1)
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
                var at by remember(toks) { mutableIntStateOf(0) }
                if (following) {
                    val (micOk, askMic) = rememberMic()
                    LaunchedEffect(Unit) { if (!micOk) askMic() }
                    if (micOk) {
                        var round by remember(toks) { mutableIntStateOf(0) }
                        val follow = remember(toks, round) { Otamatone.Follow(noteKs.map { (toks[it] as Otamatone.Tok.Note).midi }) }
                        val f = rememberPitch()
                        LaunchedEffect(f) {
                            heard = f
                            follow.hear(f?.let(Otamatone::midiOf))
                            at = follow.at
                            if (follow.done && loop) { delay(600); round++; at = 0 }
                        }
                    }
                }
                val sounding = if (following) noteKs.getOrNull(at) else soundAt.getOrElse(beat) { -1 }.takeIf { it >= 0 }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (part < 0) "Marcas en el tallo" else "Marcas de ${parts[part].label}", Modifier.weight(1f), style = Title)
                    // Rewrites the tab text a semitone at a time, so saving and sharing keep the new key.
                    fun shift(n: Int) = runCatching { onText(Otamatone.transpose(text, n)) }.onFailure { problem = it.message }
                    Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundStep("−", "Bajar medio tono") { shift(-1) }
                        Text("Tono", Modifier.padding(horizontal = 4.dp), style = Body.copy(fontWeight = FontWeight.Black, fontSize = 13.sp))
                        RoundStep("+", "Subir medio tono") { shift(1) }
                    }
                }
                val used = remember(toks) { toks.filterIsInstance<Otamatone.Tok.Note>().map { r.marks.indexOf(it.midi) }.distinct().sorted() }
                StemMarks(r.marks, sounding?.let { r.marks.indexOf((toks[it] as Otamatone.Tok.Note).midi) } ?: -1, used)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tab para Otamatone", Modifier.weight(1f), style = Title)
                    Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(3.dp)) {
                        listOf(false to "Filas", true to "Línea").forEach { (h, label) ->
                            Surface(
                                onClick = { horizontal = h }, Modifier.semantics { selected = horizontal == h },
                                shape = RoundedCornerShape(50), color = if (horizontal == h) Navy else Color.Transparent,
                            ) { Text(label, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = Body.copy(color = if (horizontal == h) Cream else Navy, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)) }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().toyCard(shadow = 0.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Fine grids (triplets, 32nds) have many slots per beat, so each slot draws narrower.
                    val slot = 22f * 4 / maxOf(4, perBeat)
                    // One drawn token. A note carries its holds as one bar, so a hold never wraps alone.
                    @Composable
                    fun Cell(k: Int) = when (val t = toks[k]) {
                        is Otamatone.Tok.Note -> Row(verticalAlignment = Alignment.CenterVertically) {
                            val i = r.marks.indexOf(t.midi)
                            MarkDot(i, 34.dp, filled = true, active = k == sounding)
                            if (holdsAfter[k] > 0) Box(Modifier.padding(start = 2.dp).size((holdsAfter[k] * slot - 2).dp, 8.dp).background(markColor(i), RoundedCornerShape(4.dp)))
                        }
                        Otamatone.Tok.Hold -> Box(Modifier.size(20.dp, 8.dp).background(Lilac, RoundedCornerShape(4.dp)))
                        Otamatone.Tok.Rest -> if (restRun[k] <= 1) Box(Modifier.size(10.dp).background(Lilac, CircleShape))
                            else Text("silencio", Modifier.border(2.dp, Lilac, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp), style = Body.copy(fontSize = 11.sp, color = Muted, fontWeight = FontWeight.ExtraBold))
                        Otamatone.Tok.Bar -> Box(Modifier.padding(horizontal = 4.dp).size(3.dp, 30.dp).background(Navy, RoundedCornerShape(2.dp)))
                        is Otamatone.Tok.Section -> Text(t.name, Modifier.background(Navy, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp), style = Body.copy(color = Cream, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold))
                        Otamatone.Tok.Newline -> {}
                    }
                    // Lazy lists: only what is on screen is built, and the list scrolls itself to the note being heard.
                    @Composable
                    fun Line(modifier: Modifier) {
                        val state = rememberLazyListState()
                        val at = flat.indexOf(sounding ?: -1)
                        LaunchedEffect(at) { if (at >= 0) state.animateScrollToItem((at - 2).coerceAtLeast(0)) }
                        LazyRow(modifier, state, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            items(flat, key = { it }) { Cell(it) }
                        }
                    }
                    val playRow: @Composable (Modifier) -> Unit = { m -> Row(m, verticalAlignment = Alignment.CenterVertically) {
                        ToyButton(
                            if (count > 0) "$count…" else if (playing) "Detener" else if (melody) "Escuchar" else "Empezar",
                            {
                                if (playing) job?.cancel()
                                else job = scope.launch {
                                    following = false
                                    playing = true
                                    try {
                                        var first = true
                                        do {
                                            play(
                                                Otamatone.timeline(toks), (bpm * perBeat * speed).roundToInt().coerceAtLeast(10), perBeat,
                                                countIn = if (first) 4 else 0, metronome = metronome, melody = melody, onCount = { count = it },
                                            ) { beat = it }
                                            first = false
                                        } while (loop)
                                    } finally { playing = false; beat = -1 }
                                }
                            },
                            bg = Orange, fg = Color.White, icon = if (playing) Icons.STOP else Icons.PLAY, iconFill = true,
                        )
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoundStep("−", "Más lento") { onTempo((bpm - 5).coerceAtLeast(30) to perBeat) }
                            Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$bpm", style = Body.copy(fontWeight = FontWeight.Black))
                                Text("BPM", style = Body.copy(fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold))
                            }
                            RoundStep("+", "Más rápido") { onTempo((bpm + 5).coerceAtMost(300) to perBeat) }
                        }
                    } }
                    val loopRow: @Composable (Modifier) -> Unit = { m -> FlowRow(m, itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { loop = !loop }, Modifier.semantics { selected = loop },
                            shape = RoundedCornerShape(50), color = if (loop) Navy else Color.White, border = BorderStroke(2.dp, Navy),
                        ) { Text("Bucle", Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = Body.copy(color = if (loop) Cream else Navy, fontWeight = FontWeight.ExtraBold)) }
                        Surface(
                            onClick = { metronome = !metronome }, Modifier.semantics { selected = metronome },
                            shape = RoundedCornerShape(50), color = if (metronome) Navy else Color.White, border = BorderStroke(2.dp, Navy),
                        ) { Text("Metrónomo", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = Body.copy(color = if (metronome) Cream else Navy, fontWeight = FontWeight.ExtraBold)) }
                        Surface(
                            onClick = { melody = !melody }, Modifier.semantics { selected = melody },
                            shape = RoundedCornerShape(50), color = if (melody) Navy else Color.White, border = BorderStroke(2.dp, Navy),
                        ) { Text("Melodía", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = Body.copy(color = if (melody) Cream else Navy, fontWeight = FontWeight.ExtraBold)) }
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(2.dp)) {
                            listOf(0.5f, 0.75f, 1f).forEach { v ->
                                val on = speed == v
                                Surface(onClick = { speed = v }, Modifier.semantics { selected = on }, shape = RoundedCornerShape(50), color = if (on) Navy else Color.Transparent) {
                                    Text("${(v * 100).roundToInt()}%", Modifier.padding(horizontal = 10.dp, vertical = 8.dp), style = Body.copy(color = if (on) Cream else Navy, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                                }
                            }
                        }
                    } }
                    val followRow: @Composable (Modifier) -> Unit = { m ->
                        Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ToyButton(
                                if (following) "Parar" else "Tocar yo", { job?.cancel(); following = !following; heard = null },
                                bg = if (following) Navy else Color.White, fg = if (following) Cream else Navy, icon = Icons.MIC, height = 44.dp,
                            )
                            Text(
                                when {
                                    !following -> "La tab espera a que toques cada nota"
                                    at >= noteKs.size -> "¡Terminaste! Elige otra parte o activa Bucle"
                                    else -> (toks[noteKs[at]] as Otamatone.Tok.Note).midi.let { n ->
                                        "Toca la marca ${r.marks.indexOf(n) + 1} (${Otamatone.noteName(n)})" +
                                            (heard?.let { " · oigo ${Otamatone.noteName(Otamatone.midiOf(it).roundToInt())}" } ?: "")
                                    }
                                },
                                Modifier.weight(1f), style = Body.copy(fontSize = 13.sp, color = Muted, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                    playRow(Modifier)
                    loopRow(Modifier)
                    followRow(Modifier)
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Track))
                    if (horizontal) Line(Modifier.fillMaxWidth().padding(vertical = 10.dp))
                    else {
                        val state = rememberLazyListState()
                        val lineOf = remember(lines) { IntArray(toks.size).also { a -> lines.forEachIndexed { li, l -> l.forEach { a[it] = li } } } }
                        val at = sounding?.let { lineOf[it] } ?: -1
                        LaunchedEffect(at) { if (at >= 0) state.animateScrollToItem((at - 1).coerceAtLeast(0)) }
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
                        Column(Modifier.fillMaxSize().background(Cream).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoundStep("‹", "Volver") { practice = false }
                                Text(name.ifBlank { "Modo práctica" }, Modifier.widthIn(max = 220.dp), style = Title.copy(fontSize = 18.sp), maxLines = 1)
                                followRow(Modifier.weight(1f))
                                if (parts.size > 1) Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RoundStep("‹", "Parte anterior") { job?.cancel(); part = (part - 1).coerceAtLeast(-1) }
                                    Text(if (part < 0) "Toda la canción" else "${parts[part].label} · ${part + 1}/${parts.size}", Modifier.padding(horizontal = 6.dp), style = Body.copy(fontWeight = FontWeight.Black))
                                    RoundStep("›", "Parte siguiente") { job?.cancel(); part = (part + 1).coerceAtMost(parts.size - 1) }
                                }
                            }
                            StemLine(r.marks, sounding?.let { r.marks.indexOf((toks[it] as Otamatone.Tok.Note).midi) } ?: -1, used)
                            Box(Modifier.fillMaxWidth().weight(1f).toyCard(radius = 22.dp, shadow = 0.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                                Line(Modifier.fillMaxWidth())
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { playRow(Modifier.weight(1f)); loopRow(Modifier.weight(1f)) }
                        }
                    }
                }
                ToyButton("Modo práctica", { practice = true }, Modifier.fillMaxWidth(), height = 56.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val msg = { Otamatone.shareText(name, bpm, r, text, perBeat) }
                    ToyButton("Compartir", { shareTab(context, name, msg()) }, Modifier.weight(1f), bg = Color.White, height = 48.dp)
                    ToyButton("Exportar .txt", { exporting = msg(); export.launch("${name.ifBlank { "tab" }}.txt") }, Modifier.weight(1f), bg = Color.White, height = 48.dp)
                }
            }
        }
    }

    if (choices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { choices = emptyList() },
            title = { Text(if (choices.size > 1) "¿Qué instrumento quieres tocar?" else "¿Qué quieres tocar?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable
                    fun Options(label: String, options: List<String>, sel: Int, onSel: (Int) -> Unit) =
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(label, Modifier.weight(1f), style = Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp))
                            Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(2.dp)) {
                                options.forEachIndexed { k, o ->
                                    Surface(onClick = { onSel(k) }, Modifier.semantics { selected = k == sel }, shape = RoundedCornerShape(50), color = if (k == sel) Navy else Color.Transparent) {
                                        Text(o, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = Body.copy(color = if (k == sel) Cream else Navy, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                                    }
                                }
                            }
                        }
                    val most = choices.maxOf { it.voices }
                    if (most > 1) Options("Voz", (1..most).map { "$it" }, voice) { voice = it; reread() }
                    if (choices.any { it.chords }) Options("En acordes, toca la nota…", listOf("Aguda", "Grave"), if (lowest) 1 else 0) { lowest = it == 1; reread() }
                    choices.forEachIndexed { i, t ->
                        Surface(onClick = { pick(t, choices.size > 1) }, shape = RoundedCornerShape(16.dp), color = Cream, border = BorderStroke(2.dp, Navy)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Face(36.dp, Edition.entries[i % Edition.entries.size], Mouth.Closed)
                                Column(Modifier.weight(1f)) {
                                    Text(t.name, style = Body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp))
                                    Text("${t.notes} notas" + (if (t.voices > 1) " · ${t.voices} voces" else "") + (if (t.chords) " · acordes" else ""), style = Body.copy(color = Muted, fontSize = 12.sp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choices = emptyList() }) { Text("Cancelar") } },
        )
    }

    problem?.let { msg ->
        AlertDialog(
            onDismissRequest = { problem = null },
            title = { Text("Ups") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { problem = null }) { Text("Entendido") } },
        )
    }

    if (asking) {
        var n by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Guardar tab") },
            text = { OutlinedTextField(n, { n = it }, label = { Text("Nombre") }, singleLine = true) },
            confirmButton = { TextButton(enabled = n.isNotBlank(), onClick = { onSave(n.trim()); asking = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancelar") } },
        )
    }
}

/** Opens Android's share sheet with the text of a tab (see [Otamatone.shareText]). */
private fun shareTab(context: android.content.Context, name: String, msg: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "OtamaTab · ${name.ifBlank { "Mi tab" }}").putExtra(Intent.EXTRA_TEXT, msg)
    context.startActivity(Intent.createChooser(send, "Compartir tab"))
}

// ---------- Mis tabs ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MisTabsScreen(
    saved: Map<String, String>, low: Int, high: Int, tempoOf: (String) -> Pair<Int, Int>, dateOf: (String) -> Long,
    onOpen: (String, String) -> Unit, onNew: () -> Unit, onDelete: (String) -> Unit,
    onBackup: () -> String, onRestore: (json: String) -> Int,
) {
    var confirm by remember { mutableStateOf<String?>(null) }
    var told by remember { mutableStateOf<Pair<String, String>?>(null) }  // (title, message) after a backup or restore
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = onBackup()
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } } }
                .onSuccess { told = "Listo" to "Guardé ${saved.size} ${if (saved.size == 1) "tab" else "tabs"} en el respaldo." }
                .onFailure { told = "Ups" to "No pude guardar el respaldo." }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) } } }
                .mapCatching { onRestore(it) }
                .onSuccess { told = "Listo" to "Recuperé $it ${if (it == 1) "tab" else "tabs"}." }
                .onFailure { told = "Ups" to ((it as? IllegalArgumentException)?.message ?: "No pude abrir ese archivo.") }
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var byName by rememberSaveable { mutableStateOf(false) }  // false = most recently saved first
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header {
            HeaderTitle("Mis tabs", Modifier.weight(1f))
            ToyButton("Nueva", onNew, bg = Orange, fg = Color.White, border = Cream, height = 44.dp, icon = Icons.PLUS)
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (saved.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Face(120.dp, Edition.Blanco, Mouth.Closed)
                    Text("Aún no guardas tabs", style = Title)
                    Text("Escribe una en Tab y toca Guardar.", style = Body.copy(color = Muted))
                }
            }
            if (saved.isNotEmpty()) {
                BasicTextField(
                    query, { query = it },
                    Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(50)).border(2.dp, Navy, RoundedCornerShape(50))
                        .padding(horizontal = 18.dp, vertical = 12.dp).semantics { contentDescription = "Buscar tab" },
                    singleLine = true, textStyle = Body.copy(fontSize = 16.sp),
                    decorationBox = { inner -> Box { if (query.isEmpty()) Text("Buscar por nombre…", style = Body.copy(color = Muted)); inner() } },
                )
                Row(Modifier.border(2.dp, Navy, RoundedCornerShape(50)).padding(2.dp)) {
                    listOf(false to "Recientes", true to "A–Z").forEach { (v, label) ->
                        Surface(onClick = { byName = v }, Modifier.semantics { selected = byName == v }, shape = RoundedCornerShape(50), color = if (byName == v) Navy else Color.Transparent) {
                            Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = Body.copy(color = if (byName == v) Cream else Navy, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                        }
                    }
                }
            }
            val shown = saved.entries.filter { Otamatone.plain(it.key).contains(Otamatone.plain(query.trim())) }
                .let { l -> if (byName) l.sortedBy { Otamatone.plain(it.key) } else l.sortedWith(compareByDescending<Map.Entry<String, String>> { dateOf(it.key) }.thenBy { Otamatone.plain(it.key) }) }
            if (saved.isNotEmpty() && shown.isEmpty()) Text("Ninguna tab se llama así.", Modifier.fillMaxWidth().padding(top = 16.dp), style = Body.copy(color = Muted, textAlign = TextAlign.Center))
            val bodies = Edition.entries
            val mouths = listOf(Mouth.Open, Mouth.Closed, Mouth.Smile)
            shown.forEach { (n, t) ->
                val i = saved.keys.indexOf(n)  // same face and colour whatever the order
                val (bpm, perBeat) = tempoOf(n)
                val r = remember(t, low, high) { runCatching { Otamatone.convert(t, low, high) } }.getOrNull()
                val meta = r?.let { "${it.marks.size} marcas · ${Otamatone.noteName(it.marks.first())}–${Otamatone.noteName(it.marks.last())}\n$bpm BPM" } ?: "Tiene errores"
                Row(
                    Modifier.fillMaxWidth().toyCard(shadow = 4.dp)
                        .combinedClickable(onClickLabel = "Abrir", onLongClickLabel = "Borrar", onLongClick = { confirm = n }) { onOpen(n, t) }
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
                        Modifier.size(44.dp).semantics { contentDescription = "Compartir $n" }, shape = CircleShape, color = Cream, border = BorderStroke(2.dp, Navy),
                    ) { Box(contentAlignment = Alignment.Center) { SvgIcon(Icons.SHARE, Navy, 20.dp, stroke = 2.4f) } }
                    Box(Modifier.size(44.dp).background(Yellow, CircleShape).border(2.dp, Navy, CircleShape), contentAlignment = Alignment.Center) { SvgIcon(Icons.CHEVRON, Navy, 18.dp, stroke = 3f) }
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved.isNotEmpty()) ToyButton("Respaldar", { backup.launch("OtamaTab-respaldo-${java.time.LocalDate.now()}.json") }, Modifier.weight(1f), bg = Color.White, height = 48.dp)
                ToyButton("Restaurar", { restore.launch(arrayOf("*/*")) }, Modifier.weight(1f), bg = Color.White, height = 48.dp)
            }
            Text("Respaldar guarda todas tus tabs en un archivo; Restaurar las recupera en este u otro teléfono.", Modifier.fillMaxWidth(), style = Body.copy(fontSize = 13.sp, color = Muted, textAlign = TextAlign.Center))
            if (saved.isNotEmpty()) Text("Mantén presionada una tab para borrarla.", Modifier.fillMaxWidth().padding(top = 8.dp), style = Body.copy(fontSize = 13.sp, color = Muted, textAlign = TextAlign.Center))
        }
    }
    confirm?.let { n ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("¿Borrar \"$n\"?") },
            text = { Text("No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { onDelete(n); confirm = null }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } },
        )
    }
    told?.let { (title, msg) ->
        AlertDialog(
            onDismissRequest = { told = null },
            title = { Text(title) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { told = null }) { Text("Entendido") } },
        )
    }
}

// ---------- Afinador ----------

@Composable
fun AfinadorScreen(marks: List<Int>?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header { HeaderTitle("Afinador") }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (marks.isNullOrEmpty()) {
                Text("Escribe una tab válida en la pantalla Tab para tener marcas que afinar.", style = Body)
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
                        onClick = { sel = if (sel == i) null else i }, modifier = Modifier.size(56.dp).semantics { selected = on; contentDescription = "Marca ${i + 1}" },
                        shape = CircleShape, color = if (on) markColor(i) else Color.White, border = BorderStroke(4.dp, if (on) Navy else markColor(i)),
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text("${i + 1}", style = Body.copy(fontSize = 18.sp, fontWeight = FontWeight.Black, color = if (on) Color.White else Navy)) }
                    }
                }
            }
            Text(if (sel == null) "Automático: sigo la marca más cercana" else "Toca otra vez la marca para volver a automático", style = Body.copy(fontSize = 12.sp, color = Muted))

            Column(Modifier.fillMaxWidth().toyCard(32.dp, 6.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Objetivo · marca ${target + 1}", style = Body.copy(color = Muted, fontWeight = FontWeight.Bold))
                Text(Otamatone.noteName(marks[target]), style = Title.copy(fontSize = 44.sp))
                Gauge(cents, if (f == null) Mouth.Closed else if (tuned) Mouth.Smile else Mouth.Open)
                Text(
                    if (m == null) "Toca una nota en el Otamatone…"
                    else "Oigo ${Otamatone.noteName(m.roundToInt())} · ${if (cents!! > 0) "+" else ""}$cents cents",
                    style = Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
            }

            val (icon, title, sub) = when {
                !micOk -> Triple(Icons.MIC, "Necesito el micrófono", "para escuchar tu Otamatone")
                cents == null -> Triple(Icons.MIC, "Toca la marca ${target + 1}", "presiona el tallo y te escucho")
                tuned -> Triple(Icons.CHECK, "¡Afinado!", "pega la cinta aquí")
                cents < 0 -> Triple(Icons.DOWN, "Baja un poco el dedo", "hacia la cara, hasta que sonría")
                else -> Triple(Icons.UP, "Sube un poco el dedo", "hacia la cabeza, hasta que sonría")
            }
            Row(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SvgIcon(icon, Yellow, 36.dp, stroke = 3f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = Title.copy(color = Cream, fontSize = 19.sp))
                    Text(sub, style = Body.copy(color = Lilac))
                }
            }
            if (!micOk) ToyButton("Dar permiso de micrófono", askMic)
        }
    }
}

// ---------- Calibrar ----------

@Composable
fun CalibrarScreen(low0: Int, high0: Int, onSave: (Int, Int) -> Unit) {
    var low by remember { mutableIntStateOf(low0) }
    var high by remember { mutableIntStateOf(high0) }
    val (micOk, askMic) = rememberMic()
    LaunchedEffect(Unit) { if (!micOk) askMic() }
    val heard = if (micOk) rememberPitch() else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header { HeaderTitle("Calibra tu Otamatone") }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CalibStem()
                Column(Modifier.weight(1f).height(290.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    StepCard("1 · Arriba", "Presiona junto a la cabeza: es la nota más grave.", Orange, OrangeDark)
                    StepCard("2 · Abajo", "Presiona cerca de la cara: es la nota más aguda.", Teal, TealDark)
                }
            }
            Row(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SvgIcon(Icons.MIC, Yellow, 24.dp)
                Text("Oigo", Modifier.weight(1f), style = Body.copy(color = Cream, fontWeight = FontWeight.Bold))
                Text(heard?.let { Otamatone.noteName(Otamatone.midiOf(it).roundToInt()) } ?: "—", style = Title.copy(color = Cream, fontSize = 28.sp))
            }
            if (!micOk) ToyButton("Dar permiso de micrófono", askMic)
            RangeRow("Grave", low, { low = it }, heard, OrangeDark)
            RangeRow("Aguda", high, { high = it }, heard, TealDark)
            if (low >= high) Text("La más grave tiene que ser menor que la más aguda.", style = Body.copy(color = OrangeDark, fontWeight = FontWeight.Bold))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToyButton("Guardar", { onSave(low, high) }, Modifier.weight(1f), enabled = low < high, height = 52.dp)
                ToyButton("De fábrica", { low = Otamatone.LOW; high = Otamatone.HIGH }, bg = Color.Transparent, height = 52.dp)
            }
        }
    }
}

@Composable
private fun StepCard(title: String, text: String, border: Color, titleColor: Color) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).border(3.dp, border, RoundedCornerShape(20.dp)).padding(12.dp)) {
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
        RoundStep("−", "Bajar nota $label") { set((value - 1).coerceAtLeast(24)) }
        Text(Otamatone.noteName(value), Modifier.width(56.dp), style = Title.copy(fontSize = 20.sp, textAlign = TextAlign.Center))
        RoundStep("+", "Subir nota $label") { set((value + 1).coerceAtMost(108)) }
        // Both rows say "Usar", so the screen reader also hears which note it sets.
        ToyButton("Usar", { heard?.let { set(Otamatone.midiOf(it).roundToInt()) } }, Modifier.weight(1f).semantics { contentDescription = "Usar la nota que oigo como nota ${label.lowercase()}" }, bg = color, fg = Color.White, border = null, height = 44.dp, enabled = heard != null)
    }
}
