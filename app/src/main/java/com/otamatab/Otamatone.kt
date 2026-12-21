package com.otamatab

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The text in the phone's language: Spanish, or English for any other. Both versions sit together where they are used,
 * and it works in the pure Kotlin code too (its error messages reach the screen).
 */
fun tr(es: String, en: String) = if (java.util.Locale.getDefault().language == "es") es else en

/**
 * The pitch switch on the back of the Otamatone, with the names printed on it. [factory] is used until the user
 * calibrates that position: the notes that both a Standard and a Deluxe reach, as measured in
 * lesswrong.com/posts/WahFJkcXZBM936rLh (each model reaches a few more; units differ a little).
 */
enum class Setting(val label: String, val factory: IntRange) {
    Low("Low", 34..60), Mid("Mid", 56..83), High("High", 82..106)
}

/** Converts guitar tab (string + fret) into numbered Otamatone stem marks. Pure Kotlin, no Android. */
object Otamatone {
    // Standard tuning, MIDI numbers. Lowercase e = high E string.
    private val OPEN = mapOf('E' to 40, 'A' to 45, 'D' to 50, 'G' to 55, 'B' to 59, 'e' to 64)
    private val NAMES = listOf("Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
    private val LETTERS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    /** Ornaments, written after the fret: h = tied to the next note, / = slides to it, b = bend, ~ = vibrato, o = open the mouth. */
    const val FX = "h/b~o"
    /**
     * Length of the black stem: the Classic's from Maywa Denki's real-size practice sheets (otamatone.jp); the Deluxe's
     * scaled by the height of the two instruments, 440 and 270 mm.
     * shortcut: the Deluxe stem is not measured anywhere, upgrade when someone measures one.
     */
    const val CLASSIC_STEM_MM = 142.0
    const val DELUXE_STEM_MM = CLASSIC_STEM_MM * 440 / 270

    /**
     * Where [midi] sits, in mm from the top (tail end) of a [bar] mm stem whose ends play [low] and [high].
     * The stem is a resistor and the circuit an RC oscillator, so the period of the sound grows with the length:
     * each semitone takes a bit less room than the one before. That model fits both official practice sheets
     * within 3 mm, and puts 29.7 semitones on the Classic stem, as measured in lesswrong.com/posts/WahFJkcXZBM936rLh.
     */
    fun stemMm(midi: Int, low: Int, high: Int, bar: Double): Double {
        fun rise(s: Int) = 1 - Math.pow(2.0, -s / 12.0)
        return (bar * rise(midi - low) / rise(high - low)).coerceIn(0.0, bar)
    }

    /** Marks left by the easy version. */
    const val EASY_MARKS = 6
    private val NOTE = Regex("^([EADGBe])(\\d{1,2})([$FX]*)$")

    /** What the ornaments in [fx] ask the player to do, or "" when there are none. */
    fun fxText(fx: String): String = FX.filter { it in fx }.map {
        when (it) {
            'h' -> tr("ligada a la siguiente", "tied to the next")
            '/' -> tr("desliza a la siguiente", "slide to the next")
            'b' -> tr("estirón", "bend")
            'o' -> tr("abre la boca", "open the mouth")
            else -> "vibrato"
        }
    }.joinToString(" · ")

    sealed interface Tok {
        /** [fx] = its ornaments, letters of [FX]. */
        data class Note(val midi: Int, val fx: String = "") : Tok
        data object Hold : Tok
        data object Rest : Tok
        data object Bar : Tok
        data object Newline : Tok
        /** "# Coro" line: a named section, used as a practice part. */
        data class Section(val name: String) : Tok
        /** "// compás 18" line: the next bar is number [bar] of the song (the tab starts later, or a repeat goes back). */
        data class At(val bar: Int) : Tok
    }

    /**
     * fits = false when the melody is wider than the instrument range.
     * key = semitones the song was moved on top of whole octaves to fit (0 = it kept its key).
     */
    data class Result(val marks: List<Int>, val tab: String, val tokens: List<Tok>, val fits: Boolean, val key: Int = 0)

    /** Lowercase without accents, so "cancion" finds "Canción" and "Árbol" sorts with the a's. */
    fun plain(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

    fun marksText(n: Int) = if (n == 1) tr("1 marca", "1 mark") else tr("$n marcas", "$n marks")
    fun barsText(n: Int) = if (n == 1) tr("1 compás", "1 bar") else tr("$n compases", "$n bars")

    fun noteName(midi: Int) = tr(NAMES[midi % 12], LETTERS[midi % 12]) + (midi / 12 - 1)

    fun parse(text: String): List<Tok> = buildList {
        for (line in text.lines()) {
            if (line.trimStart().startsWith("//")) {  // comment, e.g. the header of a shared tab
                AT.matchEntire(line.trim())?.let { add(Tok.At(it.groupValues[1].toInt().coerceAtLeast(1))) }
                continue
            }
            if (line.trimStart().startsWith("#")) { add(Tok.Section(line.trim().removePrefix("#").trim())); continue }
            for (t in line.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
                val m = NOTE.matchEntire(t)
                when {
                    m != null -> add(Tok.Note(OPEN.getValue(m.groupValues[1][0]) + m.groupValues[2].toInt(), m.groupValues[3]))
                    t.all { it == '-' } -> repeat(t.length) { add(Tok.Hold) }
                    t.all { it == '.' } -> repeat(t.length) { add(Tok.Rest) }
                    t == "|" -> add(Tok.Bar)
                    else -> throw IllegalArgumentException(tr("No entiendo \"$t\". Usa cuerda+traste (ej. G2, e0), -, . o |", "I don't understand \"$t\". Use string+fret (e.g. G2, e0), -, . or |"))
                }
            }
            add(Tok.Newline)
        }
    }

    private val ROW = Regex("""^\s*([A-Ga-g][#b]?)?\s*[|:]([-0-9|:hpbrsvx~/\\()*<>. ]*)$""")  // only tab signs, so this app's own "| G2" lines never match

    /**
     * Turns pasted six-line tab blocks ("e|--0--3--|" and five more lines, high string on top) into this
     * app's text; null when there is none. Chords keep their highest note, [Coro] lines become sections,
     * and other text that isn't a tab line (lyrics, chord names) is dropped. The letter before each line is
     * the string's tuning (D| in drop D, Eb| tuned down): each string takes the octave closest to standard.
     * shortcut: the length of each note is guessed from the spacing, upgrade if people paste rhythm marks.
     */
    fun fromSixLines(text: String): String? {
        val lines = text.lines()
        fun block(i: Int) = i + 6 <= lines.size && (i until i + 6).all { ROW.matches(lines[it]) && lines[it].count { c -> c == '-' } >= 3 }
        if (lines.indices.none(::block)) return null
        val strings6 = "eBGDAE"
        class Hit(val midi: Int, val name: String?, val fx: String)  // name = as written, when the string is in standard tuning
        val out = mutableListOf<Any>()  // a line of text, or a block's tokens: Hit or String
        var i = 0
        while (i < lines.size) {
            if (!block(i)) {
                val line = lines[i++].trim()
                when {
                    line.startsWith("[") && line.endsWith("]") -> out += "# " + line.trim('[', ']').trim()
                    runCatching { parse(line) }.isSuccess -> out += line
                }
                continue
            }
            val matches = (0 until 6).map { ROW.matchEntire(lines[i + it])!! }
            val rows = matches.map { it.groupValues[2] }
            val strings = strings6
            val open = matches.mapIndexed { s, m ->
                val standard = OPEN.getValue(strings[s])
                val label = m.groupValues[1].takeIf { it.isNotEmpty() } ?: return@mapIndexed standard
                val pc = (LETTERS.indexOf(label.take(1).uppercase()) + when (label.getOrNull(1)) { '#' -> 1; 'b' -> -1; else -> 0 } + 12) % 12
                standard + ((pc - standard % 12 + 18) % 12) - 6  // the same note closest to the standard string
            }
            i += 6
            // (column, slot) of each note onset, highest string first so it wins a chord.
            val hits = sortedMapOf<Int, Hit>()
            val bars = sortedSetOf<Int>()
            val width = rows.maxOf { it.length }
            for (c in 0 until width) if (rows.count { it.getOrNull(c) == '|' } >= 4) bars += c
            for ((s, row) in rows.withIndex()) {
                var c = 0
                while (c < row.length) {
                    if (!row[c].isDigit()) { c++; continue }
                    val end = (c + 1 until minOf(c + 2, row.length)).firstOrNull { !row[it].isDigit() } ?: minOf(c + 2, row.length)
                    var fx = when (row.getOrNull(end)) { 'h', 'p' -> "h"; '/', '\\', 's' -> "/"; 'b' -> "b"; '~', 'v' -> "~"; else -> "" }
                    if (fx == "b") { var e = end + 1; while (e < row.length && row[e].isDigit()) e++; if (row.getOrNull(e) == '~') fx += "~" }
                    val fret = row.substring(c, end)
                    val hit = Hit(open[s] + fret.toInt(), if (open[s] == OPEN.getValue(strings[s])) "${strings[s]}$fret" else null, fx)
                    if ((hits[c]?.midi ?: -1) < hit.midi) hits[c] = hit
                    c = end
                    continue
                    c = end
                }
            }
            if (hits.isEmpty()) continue
            fun pos(c: Int) = c - bars.count { it < c }  // bar lines take a column but no time
            val gaps = hits.keys.zipWithNext { a, b -> pos(b) - pos(a) }
            val unit = gaps.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 1
            val next = hits.keys.toList()
            out.add(buildList {
                for ((k, c) in next.withIndex()) {
                    if (bars.any { it < c && (k == 0 || it > next[k - 1]) } && k > 0) add("|")
                    add(hits.getValue(c))  // a Hit, written once the whole text is read
                    val len = if (k + 1 < next.size) ((pos(next[k + 1]) - pos(c)).toDouble() / unit).roundToInt().coerceIn(1, 8) else 1
                    if (len > 1) add("-".repeat(len - 1))
                }
                if (bars.any { it > next.last() }) add("|")
            })
        }
        // Below a standard E string (drop tunings) the text has no string to write it on: the song moves up whole octaves.
        val low = out.flatMap { (it as? List<*>).orEmpty() }.filterIsInstance<Hit>().minOfOrNull { it.midi } ?: 40
        val shift = if (low < 40) 12 * ((40 - low + 11) / 12) else 0
        fun write(h: Hit) = (h.name.takeIf { shift == 0 } ?: (h.midi + shift).let { m ->
            val s = strings6.first { OPEN.getValue(it) <= m }
            "$s${m - OPEN.getValue(s)}"
        }) + h.fx
        return out.joinToString("\n") { if (it is List<*>) it.joinToString(" ") { t -> if (t is Hit) write(t) else t.toString() } else it.toString() }
            .replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /**
     * The easy version: only the [EASY_MARKS] most played notes keep a mark, and every other note moves to the
     * closest of them (the more played one on a tie). The tune bends a little, but there are fewer marks to learn.
     */
    fun easy(tokens: List<Tok>): List<Tok> {
        val uses = tokens.filterIsInstance<Tok.Note>().groupingBy { it.midi }.eachCount()
        val kept = uses.entries.sortedByDescending { it.value }.take(EASY_MARKS).map { it.key }
        fun near(m: Int) = kept.minWith(compareBy<Int> { abs(it - m) }.thenByDescending { uses.getValue(it) })
        return tokens.map { if (it is Tok.Note && it.midi !in kept) it.copy(midi = near(it.midi)) else it }
    }

    /** [text] with the ornament [c] put on, or taken off, its note number [j] (counted from 0, in the order parse() reads them). */
    fun toggleFx(text: String, j: Int, c: Char): String {
        var seen = 0
        return text.lines().joinToString("\n") { line ->
            if (line.trimStart().startsWith("//") || line.trimStart().startsWith("#")) line
            else Regex("\\S+").replace(line) { m ->
                val n = NOTE.matchEntire(m.value) ?: return@replace m.value
                if (seen++ != j) m.value
                else n.groupValues[1] + n.groupValues[2] + FX.filter { it in n.groupValues[3] != (it == c) }
            }
        }
    }

    /**
     * [new] after an edit of [old]: six-line tab blocks are converted only when they arrive at once, as when
     * pasting. Typing one by hand would otherwise convert it at the sixth line's third dash, half written.
     * The smallest block (six lines of "e|---") is 30 characters. Counts what was inserted, so a paste over a longer text counts too.
     */
    fun edited(old: String, new: String): String {
        val start = old.commonPrefixWith(new).length
        val end = minOf(old.length, new.length) - start
        val inserted = new.length - start - old.takeLast(end).commonSuffixWith(new.takeLast(end)).length
        return if (inserted >= 30) fromSixLines(new) ?: new else new
    }

    private val EASY_LINES = setOf("// versión fácil", "// easy version")

    /** The easy version is a comment line in the tab, so it is saved and shared with it and older versions skip it. */
    fun isEasy(text: String) = text.lineSequence().any { it.trim() in EASY_LINES }
    fun withEasy(text: String, on: Boolean): String {
        val rest = text.lines().filter { it.trim() !in EASY_LINES }.joinToString("\n")
        return if (on) tr("// versión fácil", "// easy version") + "\n" + rest else rest
    }

    fun convert(text: String, low: Int = Setting.Mid.factory.first, high: Int = Setting.Mid.factory.last, simple: Boolean = isEasy(text)): Result {
        require(low < high) { tr("La nota más grave debe ser menor que la más aguda.", "The lowest note must be below the highest one.") }
        val parsed = parse(text).let { if (simple) easy(it) else it }
        val notes = parsed.filterIsInstance<Tok.Note>().map { it.midi }
        require(notes.isNotEmpty()) { tr("Escribe al menos una nota.", "Write at least one note.") }
        // Move by whole octaves so the melody's center sits at the center of the Otamatone range.
        val octaves = octaves(notes.min(), notes.max(), low, high)
        // When no octave fits but the range is wide enough, change the key by as few semitones as possible.
        val lowest = low - notes.min(); val highest = high - notes.max()
        val shift = if (lowest <= highest) octaves.coerceIn(lowest, highest) else octaves
        val tokens = parsed.map { if (it is Tok.Note) it.copy(midi = it.midi + shift) else it }
        val marks = notes.map { it + shift }.distinct().sorted()
        val tab = buildString {
            for (t in tokens) when (t) {
                is Tok.Note -> append(marks.indexOf(t.midi) + 1).append(t.fx).append(' ')
                Tok.Hold -> append("- ")
                Tok.Rest -> append(". ")
                Tok.Bar -> append("| ")
                Tok.Newline -> { while (isNotEmpty() && last() == ' ') setLength(length - 1); append('\n') }
                is Tok.Section -> append("# ").append(t.name).append('\n')
                is Tok.At -> {}
            }
        }.trim()
        return Result(marks, tab, tokens, marks.first() >= low && marks.last() <= high, shift - octaves)
    }

    private fun octaves(min: Int, max: Int, low: Int, high: Int) = 12 * (((low + high) / 2.0 - (min + max) / 2.0) / 12).roundToInt()

    fun closestSetting(range: IntRange) = Setting.entries.minBy { abs((it.factory.first + it.factory.last) - (range.first + range.last)) }

    /**
     * The switch position that suits a guitar tab best, given the [ranges] calibrated for each one: Mid, or Low when
     * the song is written very low (its middle is under C3, like a bass line). Another one only wins when it leaves
     * fewer semitones out.
     */
    fun bestSetting(text: String, ranges: Map<Setting, IntRange>): Setting {
        val notes = parse(text).filterIsInstance<Tok.Note>().map { it.midi }
        if (notes.isEmpty()) return Setting.Mid
        val min = notes.min(); val max = notes.max()
        val usual = if ((min + max) / 2.0 < 48) Setting.Low else Setting.Mid
        return ranges.entries.minWith(compareBy(
            { (_, r) -> maxOf(0, (max - min) - (r.last - r.first)) },
            { (s, _) -> if (s == usual) 0 else 1 },
            { (_, r) -> abs((r.first + r.last) - (min + max)) },
        )).key
    }

    /**
     * The message for "Compartir" / "Exportar": the Otamatone tab and its marks for people, then the guitar tab.
     * Everything but the guitar tab is a // comment, so the whole message can be pasted back into OtamaTab.
     */
    fun shareText(title: String, bpm: Int, r: Result, guitar: String, perBeat: Int = 1): String = buildString {
        appendLine("// OtamaTab · ${title.ifBlank { tr("Mi tab", "My tab") }} · $bpm BPM" + if (perBeat > 1) tr(" · $perBeat casillas por pulso", " · $perBeat slots per beat") else "")
        appendLine(tr("// Marcas: ", "// Marks: ") + r.marks.mapIndexed { i, m -> "${i + 1} = ${noteName(m)}" }.joinToString(" · "))
        val fx = r.tokens.filterIsInstance<Tok.Note>().joinToString("") { it.fx }
        if (fx.isNotEmpty()) appendLine(tr("// Adornos: ", "// Ornaments: ") + FX.filter { it in fx }.map { "$it ${fxText("$it")}" }.joinToString(" · "))
        appendLine(tr("// Tab para Otamatone:", "// Otamatone tab:"))
        r.tab.trim().lines().forEach { appendLine("// $it") }
        appendLine(tr("// Tab de guitarra (pega este mensaje entero en OtamaTab para abrirla):", "// Guitar tab (paste this whole message into OtamaTab to open it):"))
        append(guitar.trim())
    }

    private val SHARED = Regex("""^// OtamaTab · .* · (\d+) BPM(?: · (\d+) (?:casillas por pulso|slots per beat))?$""", RegexOption.MULTILINE)

    /** The (BPM, slots per beat) written in the header of a shared tab, or null when the text has none. */
    fun sharedTempo(text: String): Pair<Int, Int>? = SHARED.find(text)?.let { m ->
        m.groupValues[1].toInt().coerceIn(30, 300) to (m.groupValues[2].toIntOrNull() ?: 1).coerceIn(1, GuitarPro.MAX_PER_BEAT)
    }

    private val AT = Regex("""// (?:compás|bar) (\d{1,5})""")

    /** The line that gives the next bar its number in the song ([Tok.At]). A comment, so any version of the app can open the tab. */
    fun barLine(n: Int) = tr("// compás $n", "// bar $n")

    /**
     * Moves every note of a guitar tab [n] semitones, rewriting it as string+fret (on the highest string that can
     * play it). The text is changed, so saving and sharing keep the new key. Comments and "# sections" stay.
     */
    fun transpose(text: String, n: Int): String = text.lines().joinToString("\n") { line ->
        if (line.trimStart().startsWith("#") || line.trimStart().startsWith("//")) line
        else line.replace(Regex("(?<=^|\\s)([EADGBe])(\\d{1,2})(?=[$FX]*(?:\\s|$))")) { m ->
            val midi = OPEN.getValue(m.groupValues[1][0]) + m.groupValues[2].toInt() + n
            require(midi >= 40) { tr("No se puede bajar más: la nota más grave ya es Mi2 (cuerda E al aire).", "Can't go lower: the lowest note is already E2 (open E string).") }
            val (s, open) = OPEN.entries.sortedByDescending { it.value }.first { it.value <= midi }
            require(midi - open <= 99) { tr("No se puede subir más.", "Can't go higher.") }
            "$s${midi - open}"
        }
    }

    class Part(val label: String, val tokens: List<Tok>)

    /**
     * Splits a tab into practice parts: by its "# Section" lines when it has them, else every [barsPer] bars.
     * A line break also ends a bar. Bars before the first section form "Inicio". A section longer than [maxBars]
     * is cut into even pieces ("Coro 1", "Coro 2"…), so 9 bars become 5 + 4, not 8 + 1. A repeated part is listed once.
     */
    fun parts(tokens: List<Tok>, barsPer: Int = 4, maxBars: Int = 8): List<Part> {
        class B(val section: String?, val toks: MutableList<Tok> = mutableListOf(), var number: Int = 0)
        val bars = mutableListOf(B(null))
        var next = 1
        for (t in tokens) when (t) {
            Tok.Bar, Tok.Newline -> if (bars.last().toks.isNotEmpty()) bars += B(null)
            is Tok.Section -> if (bars.last().toks.isEmpty()) bars[bars.lastIndex] = B(t.name) else bars += B(t.name)
            is Tok.At -> { if (bars.last().toks.isNotEmpty()) bars += B(null); next = t.bar }
            else -> bars.last().let { if (it.toks.isEmpty()) it.number = next++; it.toks += t }
        }
        fun join(group: List<B>) = group.flatMapIndexed { i, b ->
            val at = if (b.number == (if (i == 0) 0 else group[i - 1].number) + 1) emptyList() else listOf(Tok.At(b.number))
            (if (i == 0) emptyList() else listOf(Tok.Bar)) + at + b.toks
        }
        fun List<Part>.once() = distinctBy { it.label to it.tokens }
        if (bars.any { it.section != null }) {
            val groups = mutableListOf<Pair<String, MutableList<B>>>()
            for (b in bars) if (b.section != null || groups.isEmpty()) groups += (b.section ?: tr("Inicio", "Start")) to mutableListOf(b) else groups.last().second += b
            return groups.flatMap { (name, g) ->
                val full = g.filter { it.toks.isNotEmpty() }
                val label = name.ifEmpty { tr("Sección", "Section") }
                val pieces = (full.size + maxBars - 1) / maxBars
                when (pieces) {
                    0 -> emptyList()
                    1 -> listOf(Part(label, join(full)))
                    else -> full.chunked((full.size + pieces - 1) / pieces).mapIndexed { i, c -> Part("$label ${i + 1}", join(c)) }
                }
            }.once()
        }
        val full = bars.filter { it.toks.isNotEmpty() }
        val runs = mutableListOf<MutableList<B>>()  // a jump back starts a new group, so every label is a real range
        for (b in full) runs.lastOrNull()?.takeIf { it.size < barsPer && it.last().number + 1 == b.number }?.add(b) ?: runs.add(mutableListOf(b))
        return runs.map { g -> Part(tr("c.", "b.") + " ${g.first().number}" + (if (g.size > 1) "–${g.last().number}" else ""), join(g)) }.once()
    }

    /** Number of bars, whatever the sections. */
    fun bars(tokens: List<Tok>) = measures(tokens, 1).count { it.number > 0 }

    /** A note inside a bar: its token [k], the slot where it starts and how many it lasts. [held] = it started in the bar before. */
    data class NoteAt(val k: Int, val at: Int, val len: Int, val held: Boolean = false)

    /** One bar as it is drawn. [number] is 0 when it continues the one before; [section] is the name that starts here. */
    data class Measure(val number: Int, val section: String?, val slots: Int, val notes: List<NoteAt>) {
        /** Slots between the two closest notes: how tight the bar is. */
        val gap = (notes.filter { !it.held }.map { it.at } + slots).zipWithNext { a, b -> b - a }.minOrNull()?.coerceAtLeast(1) ?: slots
    }

    /** The bars of [tokens], numbered from 1 or as their [Tok.At] say. A bar longer than 8 beats (a tab typed without "|") is cut every 8 beats. */
    fun measures(tokens: List<Tok>, perBeat: Int): List<Measure> {
        val out = mutableListOf<Measure>()
        var section: String? = null
        var notes = mutableListOf<NoteAt>()
        var slots = 0
        var number = 1
        var goesOn = false
        var last = -1  // the note sounding, or -1
        fun close() {
            if (slots == 0) return
            out += Measure(if (goesOn) 0 else number, section, slots, notes)
            section = null; notes = mutableListOf(); slots = 0; goesOn = true
        }
        fun end() { close(); if (goesOn) { number++; goesOn = false } }
        tokens.forEachIndexed { k, t ->
            when (t) {
                Tok.Bar, Tok.Newline -> end()
                is Tok.Section -> { end(); section = t.name }
                is Tok.At -> { end(); number = t.bar }
                else -> {
                    if (slots == 8 * perBeat) close()
                    if (t is Tok.Note) { last = k; notes += NoteAt(k, slots, 1) }
                    else if (t == Tok.Rest) last = -1
                    else if (last >= 0) {
                        val n = notes.lastOrNull()
                        if (n?.k == last) notes[notes.lastIndex] = n.copy(len = n.len + 1) else notes += NoteAt(last, slots, 1, held = true)
                    }
                    slots++
                }
            }
        }
        end()
        return out
    }

    /** Bars in rows: two together when both are [narrow], a run of silent bars in a single row, and each section on its own row. */
    fun rows(bars: List<Measure>, narrow: (Measure) -> Boolean): List<List<Measure>> {
        val out = mutableListOf<MutableList<Measure>>()
        for (m in bars) {
            val row = out.lastOrNull()
            val silent = m.notes.isEmpty() && row?.all { it.notes.isEmpty() } == true
            if (row != null && m.section == null && (silent || row.size == 1 && narrow(row[0]) && narrow(m))) row += m else out += mutableListOf(m)
        }
        return out
    }

    /** (midi or null for silence, beats) for playback. */
    /** One sound of the timeline: [midi] (null = silence) for [slots] tab slots, with the note's ornaments [fx]. */
    data class Step(val midi: Int?, val slots: Int, val fx: String = "")

    fun timeline(tokens: List<Tok>): List<Step> {
        val out = mutableListOf<Step>()
        for (t in tokens) when (t) {
            is Tok.Note -> out += Step(t.midi, 1, t.fx)
            Tok.Rest -> out += Step(null, 1)
            Tok.Hold -> if (out.isEmpty()) out += Step(null, 1) else out[out.lastIndex] = out.last().let { it.copy(slots = it.slots + 1) }
            else -> {}
        }
        return out
    }

    /**
     * What to play to start at the note [k] of [tokens], and the slot where that begins. A note in the middle of a beat
     * gets the rest of its beat as silence before it, so the count-in and the metronome stay on the beat.
     */
    fun timelineFrom(tokens: List<Tok>, k: Int, perBeat: Int): Pair<List<Step>, Int> {
        if (k <= 0) return timeline(tokens) to 0
        val slot = timeline(tokens.subList(0, k)).sumOf { it.slots }
        val lead = slot % perBeat
        return (if (lead > 0) listOf(Step(null, lead)) else emptyList()) + timeline(tokens.subList(k, tokens.size)) to slot - lead
    }

    fun midiOf(freq: Float) = 69 + 12 * log2(freq / 440f)
    fun freqOf(midi: Int) = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    /** YIN-style pitch detector. Returns Hz, or null when quiet or unpitched. */
    /**
     * Otamatone-like voice: a buzzy pulse through a resonant "mouth" filter that opens on each note (the wah),
     * a short scoop up into the note, a slide from the previous note when they touch, and vibrato that comes in late.
     * The ornaments change that: ~ a wide vibrato from the start, b bends up a whole tone, / slides all the way to the
     * next note, h and / go on to the next note without a new attack, o opens the mouth wide (the wah).
     * shortcut: a bend always rises a whole tone, upgrade if the Guitar Pro reader keeps the bend's amount.
     * [beat] = samples per timeline slot.
     */
    fun synth(timeline: List<Step>, beat: Int, rate: Int): ShortArray {
        val pcm = ShortArray(timeline.sumOf { it.slots } * beat)
        var pos = 0
        var phase = 0.0
        var lp = 0.0; var bp = 0.0  // filter state
        var prev: Double? = null    // pitch (MIDI) of the note right before, for the slide
        var tied = false            // the note before goes on into this one: no new attack
        for ((i, step) in timeline.withIndex()) {
            val (midi, beats, fx) = step
            val len = beats * beat
            if (midi == null) { pos += len; prev = null; tied = false; lp = 0.0; bp = 0.0; continue }
            val next = timeline.getOrNull(i + 1)?.midi
            val into = next != null && ('h' in fx || '/' in fx)  // goes on into the next note
            val from = prev ?: (midi - 0.8)          // slide from the last note, or a small scoop from below
            val glide = rate * (if (tied) 0.015 else if (prev != null) 0.045 else 0.06)
            val slideAt = 0.4 * len                  // a slide to the next note takes the last 60% of this one
            for (k in 0 until len) {
                val t = k.toDouble() / rate
                val g = min(1.0, k / glide)
                val vib = if ('~' in fx) min(1.0, t / 0.08) * 0.5 * sin(2 * PI * 6.0 * t)
                    else min(1.0, maxOf(0.0, (t - 0.18) / 0.25)) * 0.22 * sin(2 * PI * 5.6 * t)
                val bend = if ('b' in fx) 2 * min(1.0, maxOf(0.0, (t - 0.06) / min(0.25, 0.4 * len / rate))) else 0.0
                val slide = if ('/' in fx && next != null && k > slideAt) (next - midi) * ((k - slideAt) / (len - slideAt)).let { it * it * (3 - 2 * it) } else 0.0
                val note = from + (midi - from) * (1 - (1 - g) * (1 - g)) + vib + bend + slide
                val hz = 440.0 * 2.0.pow((note - 69) / 12)
                phase = (phase + hz / rate) % 1.0
                val pulse = if (phase < 0.32) 1.0 else -0.47  // narrow pulse, zero mean
                // Mouth: opens fast, then settles half-closed; with o it opens slowly all the way ("woo" to "wah").
                val open = if ('o' in fx) min(1.0, t / 0.22) else if (tied) 0.55 else min(1.0, t / 0.05) * (0.55 + 0.45 * kotlin.math.exp(-t / 0.18))
                // The floor keeps the Low notes audible on a phone speaker, which cannot play their fundamental.
                val fc = min(4500.0, maxOf(1200 * open, hz * (1.5 + 5.0 * open)))
                val f = 2 * sin(PI * fc / rate)
                lp += f * bp
                val hp = pulse - lp - 0.35 * bp
                bp += f * hp
                val amp = (if (tied) 1.0 else min(1.0, k / (rate * 0.012))) * (if (into) 1.0 else min(1.0, (len - k) / (rate * 0.025)))
                pcm[pos + k] = (amp * 5200 * (lp + 0.3 * bp)).coerceIn(-32000.0, 32000.0).toInt().toShort()
            }
            prev = if ('/' in fx && next != null) next.toDouble() else midi.toDouble()
            tied = into
            pos += len
        }
        return pcm
    }

    /**
     * Puts [countIn] beats of clicks before [pcm] and, with [metronome], a click on every beat of the song too.
     * [beat] = samples per beat. The first click of the count is higher so you hear where it starts.
     */
    fun withClicks(pcm: ShortArray, beat: Int, countIn: Int, metronome: Boolean, rate: Int): ShortArray {
        val pre = countIn * beat
        val out = ShortArray(pre + pcm.size)
        pcm.copyInto(out, pre)
        val beats = if (metronome) (out.size + beat - 1) / beat else countIn
        val len = rate / 30  // ~33 ms tick
        for (b in 0 until beats) {
            val hz = if (b == 0) 2000.0 else 1400.0
            val at = b * beat
            for (k in 0 until min(len, out.size - at)) {
                val tick = 7000 * kotlin.math.exp(-k / (len / 5.0)) * sin(2 * PI * hz * k / rate)
                out[at + k] = (out[at + k] + tick).coerceIn(-32000.0, 32000.0).toInt().toShort()
            }
        }
        return out
    }

    /**
     * "Sigue la nota": waits for the player. [hear] takes each mic reading (MIDI, null when quiet) and moves to the
     * next note once the expected one is heard [need] times in a row, within [tolerance] semitones.
     * The same note twice in a row needs a break (silence or another pitch) in between.
     */
    class Follow(private val notes: List<Int>, private val need: Int = 2, private val tolerance: Float = 0.6f, start: Int = 0) {
        var at = start; private set
        val done get() = at >= notes.size
        private var hits = 0
        private var armed = true
        fun hear(midi: Float?) {
            if (done) return
            if (midi == null || abs(midi - notes[at]) > tolerance) { hits = 0; armed = true; return }
            if (!armed || ++hits < need) return
            hits = 0
            at++
            armed = done || notes[at] != notes[at - 1]
        }
    }

    fun detectPitch(x: FloatArray, rate: Int): Float? {
        var energy = 0.0
        for (v in x) energy += v * v
        if (sqrt(energy / x.size) < 0.01) return null
        // From below the lowest note of Low to above the highest one of High.
        val minLag = rate / 4500
        val maxLag = rate / 50
        val n = x.size - maxLag
        if (n <= 0) return null
        val c = FloatArray(maxLag + 1) { 1f }
        var running = 0.0
        for (lag in 1..maxLag) {
            var s = 0.0
            for (i in 0 until n) { val d = x[i] - x[i + lag]; s += d * d }
            running += s
            c[lag] = if (running == 0.0) 1f else (s * lag / running).toFloat()
        }
        var lag = minLag
        while (lag < maxLag) {
            if (c[lag] < 0.15f) {
                while (lag + 1 < maxLag && c[lag + 1] < c[lag]) lag++
                val den = c[lag - 1] - 2 * c[lag] + c[lag + 1]
                val better = if (abs(den) > 1e-9f) lag + (c[lag - 1] - c[lag + 1]) / (2 * den) else lag.toFloat()
                return rate / better
            }
            lag++
        }
        return null
    }
}
