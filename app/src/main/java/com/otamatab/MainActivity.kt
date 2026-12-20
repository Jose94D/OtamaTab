package com.otamatab

import android.Manifest
import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

// Ode to Joy (public domain) as a starting example.
private const val EXAMPLE = "e0 e0 e1 e3 | e3 e1 e0 B3 | B1 B1 B3 e0 | e0 - B3 B3 -"
private const val RATE = 44100

class MainActivity : ComponentActivity() {
    private var incoming by mutableStateOf<Uri?>(null)  // file opened or shared from another app, until the Tab screen takes it

    /** The file of an "open with" or "share"; null for anything else, like coming back from the recent apps. */
    private fun fileIn(i: Intent): Uri? = when {
        i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> null
        i.action == Intent.ACTION_VIEW -> i.data
        i.action == Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
    }?.takeIf { it.scheme == "content" }  // a file:// address could point at the app's own data

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        fileIn(intent)?.let { incoming = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Navy header and menu sit under the system bars, so their icons must be light.
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) incoming = fileIn(intent)
        dark = when (Theme.saved(this)) {
            Theme.System -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            Theme.Light -> false
            Theme.Dark -> true
        }
        setContent {
            val t = Typography()
            MaterialTheme(
                colorScheme = if (dark) darkColorScheme(primary = Yellow, secondary = Orange, background = Page, surface = Page, surfaceContainerHigh = Card, onSurface = Ink, onSurfaceVariant = Muted)
                    else lightColorScheme(primary = Navy, secondary = Orange, background = Cream, surface = Cream),
                // Dialogs and text fields use the same fonts as the rest of the app.
                typography = t.copy(
                    headlineSmall = t.headlineSmall.copy(fontFamily = ZenMaru, fontWeight = FontWeight.Black),
                    bodyLarge = t.bodyLarge.copy(fontFamily = Nunito),
                    bodyMedium = t.bodyMedium.copy(fontFamily = Nunito),
                    bodySmall = t.bodySmall.copy(fontFamily = Nunito),
                    labelLarge = t.labelLarge.copy(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold),
                ),
            ) {
                var intro by rememberSaveable { mutableStateOf(true) }
                if (intro) Intro { intro = false } else App(incoming) { incoming = null }
            }
        }
    }
}

/** Light or dark, whatever the phone uses, or the phone's own choice. */
enum class Theme(private val es: String, private val en: String, private val night: Int) {
    System("Sistema", "System", UiModeManager.MODE_NIGHT_AUTO), Light("Claro", "Light", UiModeManager.MODE_NIGHT_NO), Dark("Oscuro", "Dark", UiModeManager.MODE_NIGHT_YES);

    val label get() = tr(es, en)

    /** Saves the choice and restarts the activity when the colours change. */
    fun use(activity: Activity) {
        activity.getSharedPreferences("otamatab", Context.MODE_PRIVATE).edit().putString("theme", name).apply()
        // Android 12+ keeps it too, so its splash screen matches, and restarts the activity itself.
        if (Build.VERSION.SDK_INT >= 31) activity.getSystemService(UiModeManager::class.java).setApplicationNightMode(night)
        else activity.recreate()
    }

    companion object {
        fun saved(context: Context) = context.getSharedPreferences("otamatab", Context.MODE_PRIVATE).getString("theme", null).let { t -> entries.find { it.name == t } ?: System }
    }
}

/** Everything the app keeps between uses, in SharedPreferences. */
private class Store(context: Context) {
    private val p = context.getSharedPreferences("otamatab", Context.MODE_PRIVATE)
    var current: String
        get() = p.getString("current", EXAMPLE)!!
        set(v) = p.edit().putString("current", v).apply()
    /** Name of the tab in the editor ("" while it has none). */
    var name: String
        get() = p.getString("name", "")!!
        set(v) = p.edit().putString("name", v).apply()
    /** Where the Otamatone's pitch switch is. */
    var setting: Setting
        get() = Setting.entries.find { it.name == p.getString("setting", null) } ?: Setting.Mid
        set(v) = p.edit().putString("setting", v.name).apply()
    /** Calibrated range of each switch position (the factory one until it is calibrated). */
    var ranges: Map<Setting, IntRange>
        get() = Setting.entries.associateWith { p.getInt("low${it.name}", it.factory.first)..p.getInt("high${it.name}", it.factory.last) }
        set(v) = p.edit().apply { v.forEach { (s, r) -> if (r != s.factory) putInt("low${s.name}", r.first).putInt("high${s.name}", r.last) else remove("low${s.name}").remove("high${s.name}") } }.apply()

    init {
        // Up to 0.1.9 there was a single calibration: it belongs to the position whose notes are closest.
        if (p.contains("low") && p.contains("high")) {
            val old = p.getInt("low", 0)..p.getInt("high", 0)
            val s = Otamatone.closestSetting(old)
            ranges = ranges + (s to old)
            setting = s
            p.edit().remove("low").remove("high").apply()
        }
    }

    /** The easy version, with fewer marks, for every tab. */
    var easy: Boolean
        get() = p.getBoolean("easy", false)
        set(v) = p.edit().putBoolean("easy", v).apply()

    /** Tempo of the tab in the editor: (BPM, tab slots per beat). */
    var tempo: Pair<Int, Int>
        get() = p.getInt("bpm", 100) to p.getInt("perBeat", 1)
        set(v) = p.edit().putInt("bpm", v.first).putInt("perBeat", v.second).apply()

    /** Saved tempo of a tab; tabs saved before tempos were kept play at 100 BPM, one slot per beat. */
    fun tempoOf(name: String): Pair<Int, Int> =
        JSONObject(p.getString("tempos", "{}")!!).optJSONArray(name)?.let { it.getInt(0) to it.getInt(1) } ?: (100 to 1)

    fun tabs(): Map<String, String> {
        val o = JSONObject(p.getString("tabs", "{}")!!)
        return o.keys().asSequence().sorted().associateWith { o.getString(it) }
    }
    fun saveTab(name: String, text: String, tempo: Pair<Int, Int>) {
        edit("tabs") { it.put(name, text) }
        edit("tempos") { it.put(name, JSONArray(listOf(tempo.first, tempo.second))) }
        edit("dates") { it.put(name, System.currentTimeMillis()) }
    }
    fun deleteTab(name: String) { edit("tabs") { it.remove(name) }; edit("tempos") { it.remove(name) }; edit("dates") { it.remove(name) } }
    /** Keeps the tempo and the date, so the tab stays in its place under "Recientes". */
    fun renameTab(old: String, new: String) = listOf("tabs", "tempos", "dates").forEach { key ->
        edit(key) { o -> o.opt(old)?.let { o.put(new, it); o.remove(old) } }
    }
    /** When a tab was last saved (0 for tabs saved before dates were kept). */
    fun dateOf(name: String): Long = JSONObject(p.getString("dates", "{}")!!).optLong(name, 0)
    /** Every saved tab with its tempo and date, as one file for "Respaldar". */
    fun backup(): String = JSONObject().put("otamatab", 1)
        .put("tabs", obj("tabs")).put("tempos", obj("tempos")).put("dates", obj("dates")).toString(2)

    /** Adds the tabs of a backup file (a tab with the same name is replaced) and returns how many. */
    fun restore(json: String): Int {
        val o = runCatching { JSONObject(json) }.getOrNull()
        val tabs = o?.optJSONObject("tabs")
        require(o != null && o.has("otamatab") && tabs != null) { tr("Ese archivo no es un respaldo de OtamaTab.", "That file is not an OtamaTab backup.") }
        val tempos = o.optJSONObject("tempos") ?: JSONObject()
        val dates = o.optJSONObject("dates") ?: JSONObject()
        val names = tabs.keys().asSequence().filter { it.isNotBlank() && tabs.opt(it) is String }.toList()
        edit("tabs") { t -> names.forEach { t.put(it, tabs.getString(it)) } }
        edit("tempos") { t ->
            names.forEach { n ->
                // A broken tempo would crash Mis tabs later, so only a sane one is kept.
                val a = tempos.optJSONArray(n)?.takeIf { it.length() == 2 && it.optInt(0) in 10..400 && it.optInt(1) in 1..GuitarPro.MAX_PER_BEAT }
                if (a != null) t.put(n, a) else t.remove(n)
            }
        }
        edit("dates") { t -> names.forEach { t.put(it, dates.optLong(it, 0)) } }
        return names.size
    }
    private fun obj(key: String) = JSONObject(p.getString(key, "{}")!!)
    private fun edit(key: String, f: (JSONObject) -> Unit) {
        val o = JSONObject(p.getString(key, "{}")!!)
        f(o)
        p.edit().putString(key, o.toString()).apply()
    }
}

@Composable
private fun App(incoming: Uri?, onIncoming: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store(context) }
    var screen by rememberSaveable { mutableStateOf(Screen.Tab) }
    var text by remember { mutableStateOf(store.current) }
    var name by remember { mutableStateOf(store.name) }
    fun rename(n: String) { name = n; store.name = n }
    var setting by remember { mutableStateOf(store.setting) }
    var ranges by remember { mutableStateOf(store.ranges) }
    val low = ranges.getValue(setting).first
    val high = ranges.getValue(setting).last
    fun pickSetting(s: Setting) { setting = s; store.setting = s }
    var saved by remember { mutableStateOf(store.tabs()) }
    var tempo by remember { mutableStateOf(store.tempo) }
    fun setTempo(t: Pair<Int, Int>) { tempo = t; store.tempo = t }
    var easy by remember { mutableStateOf(store.easy) }
    val result = remember(text, low, high, easy) { runCatching { Otamatone.convert(text, low, high, easy) } }
    val best = remember(text, ranges) { runCatching { Otamatone.bestSetting(text, ranges) }.getOrNull() }

    var replacing by remember { mutableStateOf<(() -> Unit)?>(null) }  // opens another tab, once the user says what to do with this one
    fun replace(action: () -> Unit) { if (text.isBlank() || text == EXAMPLE || text in saved.values) action() else replacing = action }
    fun save(n: String) { store.saveTab(n, text, tempo); saved = store.tabs(); rename(n) }

    LaunchedEffect(incoming) { if (incoming != null) screen = Screen.Tab }
    BackHandler(screen != Screen.Tab) { screen = Screen.Tab }
    Column(Modifier.fillMaxSize().dots().imePadding()) {
        Box(Modifier.weight(1f)) {
            when (screen) {
                Screen.Tab -> TabScreen(
                    text, { typed ->
                        val it = Otamatone.fromSixLines(typed) ?: typed
                        // Pasting a shared tab brings its tempo; typing in it afterwards leaves the BPM alone.
                        val shared = Otamatone.sharedTempo(it)
                        if (shared != null && shared != Otamatone.sharedTempo(text)) setTempo(shared)
                        text = it; store.current = it
                    }, result, low, high, name, setting, best, ::pickSetting,
                    onSave = ::save,
                    onRange = { screen = Screen.Calibrar },
                    onImport = { t, n -> text = t; store.current = t; rename(n) },
                    incoming = incoming, onIncoming = onIncoming, onReplace = ::replace,
                    tempo = tempo, onTempo = ::setTempo,
                    easy = easy, onEasy = { easy = it; store.easy = it },
                )
                Screen.Mis -> MisTabsScreen(
                    saved, low, high, tempoOf = store::tempoOf, dateOf = store::dateOf,
                    // Read again: the user may have just saved over the tab being opened.
                    onOpen = { n, t -> replace { text = saved[n] ?: t; store.current = text; rename(n); setTempo(store.tempoOf(n)); screen = Screen.Tab } },
                    onNew = { replace { text = ""; store.current = ""; rename(""); setTempo(100 to 1); screen = Screen.Tab } },
                    onDelete = { store.deleteTab(it); saved = store.tabs() },
                    onRename = { old, new -> store.renameTab(old, new); saved = store.tabs(); if (name == old) rename(new) },
                    onBackup = store::backup,
                    onRestore = { json -> store.restore(json).also { saved = store.tabs() } },
                )
                Screen.Afinador -> AfinadorScreen(result.getOrNull()?.marks)
                Screen.Acerca -> AcercaScreen()
                Screen.Calibrar -> CalibrarScreen(setting, ranges) { s, r ->
                    pickSetting(s); ranges = r; store.ranges = r
                    screen = Screen.Tab
                }
            }
        }
        Menu(screen) { screen = it }
    }
    replacing?.let { go ->
        var n by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { replacing = null },
            title = { Text(tr("¿Guardar la tab actual?", "Save the current tab?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("Tiene cambios sin guardar. Si sigues sin guardarla, se pierden.", "It has unsaved changes. If you go on without saving, they are lost."))
                    OutlinedTextField(
                        n, { n = it }, label = { Text(tr("Nombre", "Name")) }, singleLine = true,
                        supportingText = if (n.trim() in saved) { { Text(tr("Reemplaza la tab guardada con ese nombre.", "Replaces the saved tab with that name.")) } } else null,
                    )
                }
            },
            confirmButton = { TextButton(enabled = n.isNotBlank(), onClick = { replacing = null; save(n.trim()); go() }) { Text(tr("Guardar", "Save")) } },
            dismissButton = {
                TextButton(onClick = { replacing = null }) { Text(tr("Cancelar", "Cancel")) }
                TextButton(onClick = { replacing = null; go() }) { Text(tr("No guardar", "Don't save")) }
            },
        )
    }
    UpdateCheck()
}

/** Mic permission state plus a button-friendly way to ask for it. */
@Composable
fun rememberMic(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    return granted to { launcher.launch(Manifest.permission.RECORD_AUDIO) }
}

/** Live pitch from the mic (Hz), null while quiet. Only call once RECORD_AUDIO is granted. */
@Composable
fun rememberPitch(): Float? {
    var heard by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            @Suppress("MissingPermission")
            val rec = AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, 8192))
            val buf = ShortArray(4096)
            try {
                rec.startRecording()
                while (isActive) {
                    var n = 0
                    while (n < buf.size && isActive) n += rec.read(buf, n, buf.size - n).coerceAtLeast(0)
                    val f = Otamatone.detectPitch(FloatArray(buf.size) { buf[it] / 32768f }, RATE)
                    withContext(Dispatchers.Main) { heard = f }
                }
            } finally {
                rec.release()
            }
        }
    }
    return heard
}

/** Synthesizes the melody with a soft square-ish wave (Otamatone-like) and plays it. */
/** Plays the melody; [onBeat] gets the beat (token slot) being heard, then -1 at the end. */
/** [bpm] counts tab slots; [perBeat] slots make one beat for the [countIn] clicks and the metronome. [onCount] gets 4, 3, 2, 1, then 0. */
suspend fun play(
    timeline: List<Pair<Int?, Int>>, bpm: Int, perBeat: Int = 1, countIn: Int = 0, metronome: Boolean = false, melody: Boolean = true,
    onCount: (Int) -> Unit = {}, onBeat: (Int) -> Unit = {},
) = withContext(Dispatchers.Default) {
    val beat = RATE * 60 / bpm
    // Without the melody the tab still advances, so the player plays along to the highlight (and clicks, if on).
    val song = if (melody) Otamatone.synth(timeline, beat, RATE) else ShortArray(timeline.sumOf { it.second } * beat)
    if (song.isEmpty()) return@withContext
    val pre = countIn * perBeat * beat
    val pcm = Otamatone.withClicks(song, perBeat * beat, countIn, metronome, RATE)
    val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        // Streamed in small pieces: a long song would need a huge static buffer, which some phones refuse.
        .setTransferMode(AudioTrack.MODE_STREAM)
        .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE))  // ~0.5 s
        .build()
    try {
        var written = 0
        var stopped = false
        var lastHead = -1; var still = 0
        track.play()
        while (true) {
            if (written < pcm.size) written += track.write(pcm, written, pcm.size - written, AudioTrack.WRITE_NON_BLOCKING).coerceAtLeast(0)
            else if (!stopped) { track.stop(); stopped = true }  // in stream mode stop() lets the rest play out
            val head = track.playbackHeadPosition
            if (head >= pcm.size) break
            if (stopped) { if (head == lastHead) { if (++still > 20) break } else still = 0 }  // safety: never hang at the end
            lastHead = head
            if (head < pre) onCount(countIn - head / (perBeat * beat)) else { onCount(0); onBeat((head - pre) / beat) }
            delay(25)
        }
    } finally {
        onCount(0)
        onBeat(-1)
        track.release()
    }
}
