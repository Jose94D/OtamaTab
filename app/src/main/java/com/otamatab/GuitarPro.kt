package com.otamatab

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Reads Guitar Pro files (.gp3 .gp4 .gp5, the .gpx of Guitar Pro 6 and the zipped-XML .gp of Guitar Pro 7/8) and turns one
 * instrument's melody into the app's tab text (string+fret, "-", ".", "|"). Pure Kotlin, no Android.
 */
object GuitarPro {
    /** One melodic instrument. [text] goes into the tab editor; [bpm] is the song's tempo and [perBeat] the tab slots in one beat. */
    /** [voices] = voices with notes, [chords] = some beat has several notes (so lowest/highest matters). */
    class Track(val name: String, val notes: Int, val text: String, val bpm: Int, val perBeat: Int, val voices: Int, val chords: Boolean)

    private class Hit(val midi: Int, val fx: String)
    // A beat of one voice: the notes struck (empty = rest, or only a tie when [tie], whose ornaments are in [tieFx]).
    private class Ev(val len: Double, val notes: List<Hit>, val tie: Boolean, val tieFx: String = "")

    private fun fx(legato: Boolean, slide: Boolean, bend: Boolean, vibrato: Boolean) =
        (if (legato) "h" else "") + (if (slide) "/" else "") + (if (bend) "b" else "") + (if (vibrato) "~" else "")
    // voices[v] = beats of voice v. marker = section name (Intro, Coro…).
    // number = its place in the file, section = the marker it is under; both are set by unfold().
    private class Bar(val len: Double, val voices: List<List<Ev>>, val marker: String? = null, val number: Int = 0, val section: String? = null)
    private class Raw(val name: String, val drums: Boolean, val bars: List<Bar>)

    /**
     * [voice] = which voice to follow (0 = the first that has notes; tracks with fewer voices use their first),
     * [low] = take the lowest note of each chord instead of the highest (the Otamatone plays one note).
     */
    fun read(bytes: ByteArray, voice: Int = 0, low: Boolean = false): List<Track> {
        val (raws, tempo) = try {
            when {
                String(bytes, 0, minOf(4, bytes.size), Charsets.ISO_8859_1) == "MThd" -> readMidi(bytes)
                bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() -> readGpif(unzipGpif(bytes))
                String(bytes, 0, minOf(4, bytes.size), Charsets.ISO_8859_1).startsWith("BCF") -> readGpif(gpxGpif(bytes))
                else -> readBinary(bytes)
            }
        } catch (e: IndexOutOfBoundsException) {
            throw IllegalArgumentException(tr("El archivo está dañado o es de una versión que no conozco.", "The file is damaged or from a version I don't know."), e)
        }
        val tracks = raws.filter { !it.drums }.mapNotNull { toTrack(it, tempo, voice, low) }
        require(tracks.isNotEmpty()) { tr("El archivo no tiene instrumentos con notas.", "The file has no instruments with notes.") }
        return tracks
    }

    /**
     * Repeat signs of a bar: [start] opens a repeat, [times] > 1 closes it (how often it is played), [endings] = passes
     * that play it (bit 0 = first, 0 = all), [marks] = its jump signs with Guitar Pro 6+ names (Segno, Coda, Fine,
     * DaCapo, DaSegnoAlCoda, DaCoda...).
     */
    class Signs(val start: Boolean, val times: Int, val endings: Int, val marks: Set<String> = emptySet())

    private const val MAX_BARS = 5000

    /** The jump signs in Guitar Pro 5's order, which stores the bar of each one. */
    val GP5_MARKS = listOf("Coda", "DoubleCoda", "Segno", "SegnoSegno", "Fine") +
        listOf("DaCapo", "DaSegno", "DaSegnoSegno").flatMap { listOf(it, it + "AlCoda", it + "AlDoubleCoda", it + "AlFine") } +
        listOf("DaCoda", "DaDoubleCoda")

    /**
     * The bars in the order they are heard: repeats (also inside other repeats), alternate endings, D.C., D.S., Coda
     * and Fine, played the way Guitar Pro plays them.
     */
    fun playOrder(signs: List<Signs>) = PlayOrder.of(signs, MAX_BARS)

    private fun unfold(bars: List<Bar>, order: List<Int>): List<Bar> {
        val sections = bars.runningFold(null as String?) { s, b -> b.marker ?: s }.drop(1)
        return order.map { i -> bars[i].let { Bar(it.len, it.voices, it.marker, i + 1, sections[i]) } }
    }

    /** Tab slots per quarter note, coarsest first: 24 covers 64ths (16), 32nd triplets with 32nds (24) and quintuplets (5, 10, 20). */
    const val MAX_PER_BEAT = 24
    private val GRIDS = (2..MAX_PER_BEAT).toList()

    private val OPEN = listOf('e' to 64, 'B' to 59, 'G' to 55, 'D' to 50, 'A' to 45, 'E' to 40)

    private class One(val len: Double, val midi: Int?, val tie: Boolean, var fx: String)
    private class OneBar(val len: Double, val evs: List<One>, val marker: String?, val number: Int, val section: String?)

    private fun toTrack(full: Raw, tempo: Double, voice: Int, lowest: Boolean): Track? {
        val voiced = (0 until 4).filter { v -> full.bars.any { b -> b.voices.getOrNull(v)?.any { it.notes.isNotEmpty() } == true } }
        if (voiced.isEmpty()) return null
        val v = voiced.getOrElse(voice) { voiced.first() }
        val chords = full.bars.any { b -> b.voices.getOrNull(v)?.any { it.notes.size > 1 } == true }
        val raw = object {
            val name = full.name
            val bars = full.bars.map { b ->
                OneBar(b.len, b.voices.getOrNull(v).orEmpty().map { e ->
                    val hit = if (lowest) e.notes.minByOrNull { it.midi } else e.notes.maxByOrNull { it.midi }
                    One(e.len, hit?.midi ?: if (e.tie) 0 else null, hit == null && e.tie, hit?.fx ?: e.tieFx)
                }, b.marker, b.number, b.section)
            }
        }
        val notes = raw.bars.flatMap { it.evs }.filter { it.midi != null && !it.tie }
        if (notes.isEmpty()) return null
        // A tied stretch is the same note for the player, so its ornaments go to the note that started it.
        var struck: One? = null
        for (ev in raw.bars.flatMap { it.evs }) when {
            !ev.tie -> struck = ev.takeIf { it.midi != null }
            else -> struck?.let { n -> n.fx = Otamatone.FX.filter { it in n.fx || it in ev.fx } }
        }
        // Whole-octave shift so every note can be written on a standard-tuned string; convert() re-centres later.
        val low = notes.minOf { it.midi!! }
        val shift = if (low < 40) 12 * ((40 - low + 11) / 12) else 0
        // The coarsest grid (slots per quarter note) where every note starts and ends exactly: 2 for 8ths, 3 for 8th
        // triplets, 4 for 16ths, 12 for 16ths mixed with triplets, 5 for quintuplets… Only figures no grid up to 24 can
        // hold (128ths, septuplets of 32nds) snap to the closest one.
        val times = raw.bars.flatMap { b -> b.evs.runningFold(0.0) { t, e -> t + e.len } }
        fun off(per: Int) = times.sumOf { abs(it * per - (it * per).roundToInt()) }
        val per = GRIDS.firstOrNull { off(it) < 1e-6 } ?: GRIDS.minBy { off(it) }
        val unit = 1.0 / per
        val used = raw.bars.indices.filter { b -> raw.bars[b].evs.any { it.midi != null } }
        val bars = raw.bars.subList(used.first(), used.last() + 1)
        val cells = bars.map { bar ->
                val toks = mutableListOf<String>()
                var t = 0.0
                for (ev in bar.evs) {
                    val n = ((t + ev.len) / unit).roundToInt() - (t / unit).roundToInt()
                    t += ev.len
                    if (n <= 0) continue
                    when {
                        ev.midi == null -> toks += ".".repeat(n)
                        ev.tie -> toks += "-".repeat(n)
                        else -> {
                            val m = ev.midi + shift
                            val (s, open) = OPEN.first { it.second <= m }
                            toks += "$s${m - open}${ev.fx}"
                            if (n > 1) toks += "-".repeat(n - 1)
                        }
                    }
                }
                if (bar.evs.isEmpty()) toks += ".".repeat((bar.len / unit).roundToInt().coerceAtLeast(1))
                toks.joinToString(" ")
        }
        // "# Name" lines mark sections; inside one, 4 bars per line. The bars keep the numbers they have in the file, so a
        // "// compás 5" line goes before the first one (the silent lead-in is left out) and wherever a repeat jumps.
        val text = buildString {
            var inLine = 0
            cells.forEachIndexed { i, cell ->
                val bar = bars[i]; val before = bars.getOrNull(i - 1)
                val jump = bar.number != (before?.number ?: 0) + 1
                val section = bar.section.takeIf { bar.marker != null || it != before?.section }
                if (jump || section != null || inLine == 4) { if (isNotEmpty()) append('\n'); inLine = 0 }
                if (jump) append(Otamatone.barLine(bar.number)).append('\n')
                if (section != null) append("# ").append(section.trim().ifEmpty { tr("Sección", "Section") }).append('\n')
                if (inLine > 0) append(" | ")
                append(cell); inLine++
            }
        }
        return Track(raw.name.trim().ifEmpty { tr("Pista", "Track") }, notes.size, text, tempo.roundToInt().coerceIn(30, 300), (1 / unit).roundToInt(), voiced.size, chords)
    }

    // ---------- MIDI (.mid): one instrument per track and channel ----------

    private fun readMidi(bytes: ByteArray): Pair<List<Raw>, Double> {
        var p = 0
        fun u8() = bytes[p++].toInt() and 0xFF
        fun u16() = (u8() shl 8) or u8()
        fun u32() = (u16() shl 16) or u16()
        fun vlq(): Int { var v = 0; repeat(4) { val b = u8(); v = (v shl 7) or (b and 0x7F); if (b < 0x80) return v }; return v }
        need(u32() == 0x4D546864); val headLen = u32()
        u16(); val count = u16(); val division = u16(); p += headLen - 6
        require(division in 1..0x7FFF) { tr("Este MIDI mide el tiempo en cuadros de video; no lo puedo leer.", "This MIDI counts time in video frames; I can't read it.") }
        class N(val start: Double, var end: Double, val midi: Int)
        class Part(val name: String, val drums: Boolean, val notes: List<N>)
        val parts = mutableListOf<Part>()
        var tempo = 0.0
        val signs = sortedMapOf(0.0 to (4 to 4))  // quarter where it starts -> time signature
        val marks = sortedMapOf<Double, String>()
        repeat(count) { t ->
            if (p + 8 > bytes.size) return@repeat
            val id = u32(); val len = u32(); val end = p + len
            need(len >= 0 && end <= bytes.size)
            if (id != 0x4D54726B) { p = end; return@repeat }  // not MTrk
            var tick = 0L; var status = 0; var name = ""
            val open = HashMap<Int, N>()  // channel * 128 + key
            val byChannel = sortedMapOf<Int, MutableList<N>>()
            while (p < end) {
                tick += vlq()
                val q = tick.toDouble() / division
                var s = u8()
                if (s < 0x80) { s = status; p-- } else if (s < 0xF0) status = s  // running status
                when {
                    s == 0xFF -> {
                        val type = u8(); val l = vlq(); val at = p
                        when (type) {
                            0x03 -> if (name.isEmpty()) name = String(bytes, at, l, Charsets.ISO_8859_1)
                            0x06 -> marks[q] = String(bytes, at, l, Charsets.ISO_8859_1)
                            0x51 -> if (tempo == 0.0 && l == 3) tempo = 60_000_000.0 / ((u8() shl 16) or u16())
                            0x58 -> if (l >= 2) signs[q] = u8() to (1 shl u8().coerceAtMost(6))
                        }
                        p = at + l
                    }
                    s == 0xF0 || s == 0xF7 -> p += vlq()
                    s < 0x80 -> need(false)
                    else -> {
                        val ch = s and 0x0F
                        when (s and 0xF0) {
                            0x80, 0x90 -> {
                                val key = u8(); val vel = u8()
                                open.remove(ch * 128 + key)?.let { it.end = q }
                                if (s and 0xF0 == 0x90 && vel > 0) N(q, q, key).also { open[ch * 128 + key] = it; byChannel.getOrPut(ch) { mutableListOf() } += it }
                            }
                            0xC0, 0xD0 -> u8()
                            else -> { u8(); u8() }
                        }
                    }
                }
            }
            p = end
            for ((ch, notes) in byChannel) {
                val label = name.trim().ifEmpty { tr("Pista ${t + 1}", "Track ${t + 1}") }
                parts += Part(if (byChannel.size > 1) "$label · " + tr("canal ${ch + 1}", "channel ${ch + 1}") else label, ch == 9, notes.filter { it.end > it.start })
            }
        }
        // Notes played by hand never land exactly on the beat: snap them to the coarsest grid that is close.
        val all = parts.flatMap { it.notes }
        fun err(g: Int) = all.sumOf { abs(it.start * g - (it.start * g).roundToInt()) } / all.size.coerceAtLeast(1)
        val fixed = listOf(1, 2, 4, 3, 6, 8, 12, 16, 24).firstOrNull { err(it) < 0.02 }
        /** Grid of each beat: one for the whole song when it fits, else (played in) the one that fits each beat best. */
        class Grid(notes: List<N>) {
            private fun beat(q: Double) = floor(q + 0.1).toInt()  // a note played a bit early belongs to the next beat
            private val perBeat: Map<Int, Int> = if (fixed != null) emptyMap() else notes.map { it.start }.sorted()
                .fold(mutableListOf<Double>()) { l, q -> if (l.isEmpty() || q - l.last() > 0.04) l += q; l }  // a chord played by hand is one onset
                .groupBy { beat(it) }.mapValues { (b, qs) ->
                    // Swing and triplets fit 3, straight notes 2 or 4; finer grids cost a bit so the coarsest close one wins,
                    // and two onsets landing on the same point cost a lot.
                    listOf(1, 2, 4, 3).minBy { g ->
                        val k = qs.map { ((it - b) * g).roundToInt() }
                        qs.zip(k).sumOf { (q, n) -> abs(q - b - n.toDouble() / g) } + 0.015 * g * qs.size + (qs.size - k.distinct().size)
                    }
                }
            fun step(q: Double) = 1.0 / (fixed ?: perBeat[beat(q)] ?: 4)
            fun snap(q: Double) = beat(q) + ((q - beat(q)) / step(q)).roundToInt() * step(q)
        }
        val grids = parts.map { Grid(it.notes) }
        val last = parts.indices.maxOfOrNull { i -> parts[i].notes.maxOfOrNull { grids[i].snap(it.end) } ?: 0.0 } ?: 0.0
        // Bar starts in quarters, following the time signatures.
        val starts = mutableListOf(0.0)
        while (starts.last() < last && starts.size < 100_000) {
            val (num, den) = signs.headMap(starts.last() + 1e-9).let { it[it.lastKey()]!! }
            starts += starts.last() + num * 4.0 / den
        }
        if (starts.size < 2) starts += 4.0
        val raws = parts.mapIndexed { pi, part ->
            val grid = grids[pi]
            fun snap(q: Double) = grid.snap(q)
            // One beat per onset: every note starting there, until the next onset or until they all stop (then a rest).
            val onsets = part.notes.groupBy { snap(it.start) }.toSortedMap()
            val evs = mutableListOf<Triple<Double, Double, List<Hit>>>()  // start, end, notes (empty = rest)
            val keys = onsets.keys.toList()
            for ((i, at) in keys.withIndex()) {
                val next = keys.getOrNull(i + 1) ?: Double.MAX_VALUE
                val stop = minOf(next, maxOf(at + grid.step(at), onsets.getValue(at).maxOf { snap(it.end) }))
                evs += Triple(at, stop, onsets.getValue(at).map { Hit(it.midi, "") })
                if (next != Double.MAX_VALUE && stop < next) evs += Triple(stop, next, emptyList())
            }
            val bars = starts.zipWithNext().map { (from, to) ->
                // A beat across the bar line goes on as a tie; a rest before the first beat fills the gap.
                val inBar = mutableListOf<Ev>()
                var t = from
                for ((a, b, hits) in evs) {
                    if (b <= from || a >= to) continue
                    if (a > t) inBar += Ev(a - t, emptyList(), false)
                    val s = maxOf(a, from); val e = minOf(b, to)
                    inBar += if (a < from) Ev(e - s, emptyList(), hits.isNotEmpty()) else Ev(e - s, hits, false)
                    t = e
                }
                if (t < to && inBar.isNotEmpty()) inBar += Ev(to - t, emptyList(), false)
                Bar(to - from, listOf(inBar), marks.subMap(from - 1e-9, to - 1e-9).values.firstOrNull())
            }
            Raw(part.name, part.drums, unfold(bars, bars.indices.toList()))
        }
        return raws to (if (tempo > 0) tempo else 120.0)
    }

    // ---------- Guitar Pro 7/8: zip with Content/score.gpif ----------

    private fun unzipGpif(bytes: ByteArray): ByteArray {
        // ZipFile (central directory) rather than ZipInputStream: Guitar Pro writes local headers with wrong sizes.
        val tmp = File.createTempFile("score", ".gp")
        return try {
            tmp.writeBytes(bytes)
            ZipFile(tmp).use { z -> z.getEntry("Content/score.gpif")?.let { e -> z.getInputStream(e).use { it.readBytes() } } }
        } finally { tmp.delete() } ?: throw IllegalArgumentException(tr("No es un archivo de Guitar Pro.", "This is not a Guitar Pro file."))
    }

    // ---------- Guitar Pro 6 (.gpx): "BCFZ" = compressed "BCFS", a tiny file system of 4 KB sectors ----------
    // Layout as documented by alphaTab (GpxFileSystem) and TuxGuitar.

    private fun gpxGpif(bytes: ByteArray): ByteArray {
        fun int(b: ByteArray, at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or
            ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)
        val head = String(bytes, 0, 4, Charsets.ISO_8859_1)
        val fs = when (head) {
            "BCFS" -> bytes.copyOfRange(4, bytes.size)
            "BCFZ" -> {
                val size = int(bytes, 4)
                need(size in 4..64_000_000)
                val out = ByteArray(size); var n = 0
                var pos = 8 * 8  // bit position, after the 8-byte header
                // Past the end reads as 0: some files stop a few bits short of the stated size (in the padding).
                fun bit(): Int = if (pos / 8 >= bytes.size) 0.also { pos++ } else (bytes[pos / 8].toInt() shr (7 - pos % 8) and 1).also { pos++ }
                fun bits(n: Int): Int { var v = 0; repeat(n) { v = (v shl 1) or bit() }; return v }
                fun bitsReversed(n: Int): Int { var v = 0; for (i in 0 until n) v = v or (bit() shl i); return v }
                while (n < size && pos / 8 < bytes.size) {
                    if (bit() == 1) {  // copy from what was already written
                        val word = bits(4)
                        val offset = bitsReversed(word); val len = bitsReversed(word)
                        val from = n - offset
                        need(offset > 0 && from >= 0)
                        repeat(minOf(offset, len, size - n)) { out[n++] = out[from + it] }
                    } else repeat(bitsReversed(2)) { if (n < size) out[n++] = bits(8).toByte() else bits(8) }
                }
                out.copyOfRange(4, size)  // drop the inner "BCFS"
            }
            else -> throw IllegalArgumentException(tr("No es un archivo de Guitar Pro.", "This is not a Guitar Pro file."))
        }
        val sector = 0x1000
        var offset = sector
        while (offset + 3 < fs.size) {
            if (int(fs, offset) == 2) {  // a file entry
                val nameEnd = (offset + 4 until minOf(offset + 4 + 127, fs.size)).firstOrNull { fs[it].toInt() == 0 } ?: (offset + 4 + 127)
                val name = String(fs, offset + 4, nameEnd - offset - 4, Charsets.ISO_8859_1)
                val fileSize = int(fs, offset + 0x8C)
                val data = java.io.ByteArrayOutputStream()
                var k = 0
                while (true) {
                    val s = int(fs, offset + 0x94 + 4 * k++)
                    if (s == 0) break
                    val at = s * sector
                    need(at < fs.size)
                    data.write(fs, at, minOf(sector, fs.size - at))
                }
                if (name == "score.gpif") return data.toByteArray().copyOf(minOf(fileSize, data.size()))
            }
            offset += sector
        }
        throw IllegalArgumentException(tr("El archivo .gpx no trae la partitura.", "The .gpx file has no score inside."))
    }

    private fun readGpif(xml: ByteArray): Pair<List<Raw>, Double> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(xml)).documentElement

        fun Element.kids(tag: String) = (0 until childNodes.length).map { childNodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == tag }
        fun Element.kid(tag: String) = kids(tag).firstOrNull()
        fun Element.text(tag: String) = kid(tag)?.textContent?.trim()
        fun Element.prop(name: String) = kid("Properties")?.kids("Property")?.firstOrNull { it.getAttribute("name") == name }
        fun ids(s: String?) = s?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }?.map { it.toInt() }.orEmpty()
        fun byId(section: String, tag: String) = root.kid(section)?.kids(tag).orEmpty().associateBy { it.getAttribute("id").toInt() }

        val bars = byId("Bars", "Bar"); val voices = byId("Voices", "Voice"); val beats = byId("Beats", "Beat")
        val notes = byId("Notes", "Note"); val rhythms = byId("Rhythms", "Rhythm")
        val tempo = root.kid("MasterTrack")?.kid("Automations")?.kids("Automation")
            ?.firstOrNull { it.text("Type") == "Tempo" }?.text("Value")?.split(" ")?.first()?.toDoubleOrNull() ?: 120.0
        val masters = root.kid("MasterBars")?.kids("MasterBar").orEmpty()
        val order = playOrder(masters.map { mb ->
            val rep = mb.kid("Repeat")
            val times = if (rep?.getAttribute("end") == "true") rep.getAttribute("count").toIntOrNull() ?: 1 else 1
            val marks = mb.kid("Directions")?.let { d -> (d.kids("Target") + d.kids("Jump")).map { it.textContent.trim() }.toSet() }.orEmpty()
            Signs(rep?.getAttribute("start") == "true", times, ids(mb.text("AlternateEndings")).filter { it in 1..8 }.sumOf { 1 shl (it - 1) }, marks)
        })
        val steps = mapOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "B" to 11)

        val raws = root.kid("Tracks")?.kids("Track").orEmpty().mapIndexed { ti, track ->
            val staff = track.kid("Staves")?.kid("Staff") ?: track  // GP7 keeps these on the staff, GP6 on the track
            // Frets count from the capo, so it raises every string. A partial capo changes nothing: Guitar Pro writes
            // absolute frets for the strings under it (its own docs say partial-capo frets are absolute).
            val capo = staff.prop("CapoFret")?.text("Fret")?.toIntOrNull() ?: 0
            val tuning = ids(staff.prop("Tuning")?.text("Pitches")).map { it + capo }
            fun pitch(n: Element): Int? {
                // String + fret first (like alphaTab), so tuning and capo count; Midi for notes without a string.
                val s = n.prop("String")?.text("String")?.toIntOrNull()
                val f = n.prop("Fret")?.text("Fret")?.toIntOrNull()
                if (s != null && f != null && s < tuning.size) return tuning[s] + f
                n.prop("Midi")?.text("Number")?.toIntOrNull()?.let { return it }
                val p = n.prop("ConcertPitch")?.kid("Pitch") ?: return null
                val acc = when (p.text("Accidental")) { "#" -> 1; "b" -> -1; "##" -> 2; "bb" -> -2; else -> 0 }
                return (p.text("Octave")?.toIntOrNull() ?: return null) * 12 + (steps[p.text("Step")] ?: return null) + acc
            }
            val drums = track.kid("InstrumentSet")?.text("Type")?.contains("drum", ignoreCase = true) == true ||
                track.kid("GeneralMidi")?.text("PrimaryChannel") == "9" ||  // GP6
                track.kid("Instrument")?.getAttribute("ref")?.startsWith("drm") == true
            Raw(track.text("Name").orEmpty(), drums, unfold(masters.map { mb ->
                val (num, den) = (mb.text("Time") ?: "4/4").split("/").map { it.toInt() }
                val bar = bars[ids(mb.text("Bars")).getOrNull(ti)]
                Bar(num * 4.0 / den, marker = mb.kid("Section")?.text("Text"), voices = ids(bar?.text("Voices")).filter { it >= 0 }.map { vid -> ids(voices[vid]?.text("Beats")).mapNotNull { beats[it] }
                    .filter { it.kid("GraceNotes") == null }  // grace notes take no time in the bar
                    .map { beat ->
                        val r = rhythms[beat.kid("Rhythm")?.getAttribute("ref")?.toIntOrNull()]
                        var len = when (r?.text("NoteValue")) {
                            "Whole" -> 4.0; "Half" -> 2.0; "Eighth" -> 0.5; "16th" -> 0.25; "32nd" -> 0.125
                            "64th" -> 0.0625; "128th" -> 0.03125; else -> 1.0
                        }
                        when (r?.kid("AugmentationDot")?.getAttribute("count")) { "1" -> len *= 1.5; "2" -> len *= 1.75 }
                        r?.kid("PrimaryTuplet")?.let { len *= it.getAttribute("den").toDouble() / it.getAttribute("num").toDouble() }
                        val ns = ids(beat.text("Notes")).mapNotNull { notes[it] }
                        val shaken = beat.prop("VibratoWTremBar") != null
                        fun fxOf(n: Element) = fx(
                            n.prop("HopoOrigin") != null, (n.prop("Slide")?.text("Flags")?.toIntOrNull() ?: 0) and 3 != 0,  // 1, 2 = to the next note
                            n.prop("Bended") != null, shaken || n.kid("Vibrato") != null,
                        )
                        val (tied, struck) = ns.partition { it.kid("Tie")?.getAttribute("destination") == "true" }
                        val fresh = struck.mapNotNull { n -> pitch(n)?.let { Hit(it, fxOf(n)) } }
                        Ev(len, fresh, fresh.isEmpty() && ns.isNotEmpty(), tied.joinToString("") { fxOf(it) })
                    } })
            }, order))
        }
        return raws to tempo
    }

    // ---------- Guitar Pro 3/4/5: little-endian binary ----------

    /** A broken or unknown file ends up here; read() turns it into a friendly message. */
    private fun need(ok: Boolean) { if (!ok) throw IndexOutOfBoundsException() }

    private class Bin(val b: ByteArray) {
        var p = 0
        fun u8() = b[p++].toInt() and 0xFF
        fun i8() = b[p++].toInt()
        fun i16() = (u8() or (u8() shl 8)).toShort().toInt()
        fun i32() = u8() or (u8() shl 8) or (u8() shl 16) or (u8() shl 24)
        fun skip(n: Int) { need(n >= 0 && p + n <= b.size); p += n }
        private fun chars(size: Int, len: Int): String {
            val s = String(b, p, len.coerceIn(0, size), Charsets.ISO_8859_1); skip(size); return s
        }
        fun byteStr(size: Int) = u8().let { chars(size, it) }
        fun intByteStr(): String { val total = i32(); val len = u8(); return chars(if (total - 1 < 0) len else total - 1, len) }
        fun intStr() = chars(i32(), Int.MAX_VALUE)
    }

    private fun readBinary(bytes: ByteArray): Pair<List<Raw>, Double> {
        val r = Bin(bytes)
        val ver = r.byteStr(30)
        val major = Regex("GUITAR PRO v(\\d)").find(ver)?.groupValues?.get(1)?.toInt()
        require(major != null && major in 3..5) { tr("No es un archivo de Guitar Pro (3 a 8) ni MIDI.", "This is not a Guitar Pro (3 to 8) or MIDI file.") }
        val v510 = major == 5 && !ver.contains("5.00")

        repeat(if (major == 5) 9 else 8) { r.intByteStr() }  // title, artist, album, ...
        repeat(r.i32()) { r.intByteStr() }  // notice lines
        if (major < 5) r.u8()  // triplet feel
        if (major >= 4) { r.i32(); repeat(5) { r.i32(); r.intStr() } }  // lyrics
        if (major == 5) {
            if (v510) r.skip(19)  // RSE master effect
            r.skip(30); repeat(10) { r.intByteStr() }  // page setup
            r.intByteStr()  // tempo name
        }
        val tempo = r.i32().toDouble()
        if (v510) r.u8()
        when (major) { 3 -> r.i32(); 4 -> { r.i32(); r.i8() }; else -> { r.i8(); r.i32() } }  // key, octave
        r.skip(64 * 12)  // MIDI channels
        // The bar (from 1, -1 = none) of each jump sign, then the master reverb.
        val marksAt = if (major == 5) GP5_MARKS.map { it to r.i16() }.also { r.skip(4) } else emptyList()
        val measureCount = r.i32(); val trackCount = r.i32()
        need(measureCount in 1..100_000 && trackCount in 1..128)

        var num = 4; var den = 4
        val markers = arrayOfNulls<String>(measureCount)
        val signs = mutableListOf<Signs>()
        val barLen = DoubleArray(measureCount) { i ->
            var times = 1; var endings = 0
            if (major == 5 && i > 0) r.skip(1)
            val f = r.u8()
            if (f and 0x01 != 0) num = r.i8()
            if (f and 0x02 != 0) den = r.i8()
            if (f and 0x08 != 0) times = r.i8() + (if (major < 5) 1 else 0)  // repeat close
            if (major < 5 && f and 0x10 != 0) {
                // "Up to ending N": the passes the earlier endings of this repeat have not taken.
                val before = signs.indices.reversed().takeWhile { !signs[it].start && (it == i - 1 || signs[it].times < 2) }
                endings = (1 shl r.u8().coerceAtMost(8)) - 1 and before.fold(0) { m, b -> m or signs[b].endings }.inv()
            }
            if (f and 0x20 != 0) { markers[i] = r.intByteStr(); r.skip(4) }  // marker name, colour
            if (f and 0x40 != 0) r.skip(2)  // key
            if (major == 5) {
                if (f and 0x10 != 0) endings = r.u8()
                if (f and 0x03 != 0) r.skip(4)  // beams
                if (f and 0x10 == 0) r.skip(1)
                r.u8()  // triplet feel
            }
            signs += Signs(f and 0x04 != 0, times, endings, marksAt.filter { it.second == i + 1 }.map { it.first }.toSet())
            num * 4.0 / den
        }

        class T(val name: String, val drums: Boolean, val tuning: List<Int>)
        val tracks = List(trackCount) { t ->
            if (major == 5 && (t == 0 || !v510)) r.skip(1)
            val flags = r.u8()
            val name = r.byteStr(40)
            val strings = r.i32()
            val tuning = List(7) { r.i32() }.take(strings.coerceIn(0, 7))
            r.i32(); val channel = r.i32(); r.i32()  // port, channel, effect channel
            r.i32(); val capo = r.i32(); r.skip(4)  // frets, capo, color
            if (major == 5) { r.skip(if (v510) 49 else 44); if (v510) { r.intByteStr(); r.intByteStr() } }
            T(name, flags and 0x01 != 0 || channel == 10, tuning.map { it + capo.coerceIn(0, 24) })  // frets count from the capo
        }
        if (major == 5) r.skip(if (v510) 1 else 2)

        fun bend() { r.skip(5); repeat(r.i32()) { r.skip(9) } }
        fun chord() {
            val newFormat = r.u8() and 0x01 != 0
            when {
                !newFormat -> { r.intByteStr(); if (r.i32() != 0) r.skip(24) }
                major == 3 -> { r.skip(25); r.byteStr(34); r.skip(4 + 24 + 36) }
                else -> { r.skip(16); r.byteStr(21); r.skip(4 + 4 + 28 + 32) }
            }
        }
        /** True when the whole beat has vibrato. */
        fun beatEffects(): Boolean {
            if (major == 3) {
                val f = r.u8(); if (f and 0x20 != 0) r.skip(5); if (f and 0x40 != 0) r.skip(2)
                return f and 0x03 != 0
            } else {
                val f1 = r.u8(); val f2 = r.u8()
                if (f1 and 0x20 != 0) r.skip(1)
                if (f2 and 0x04 != 0) bend()
                if (f1 and 0x40 != 0) r.skip(2)
                if (f2 and 0x02 != 0) r.skip(1)
                return f1 and 0x03 != 0
            }
        }
        fun mixTable() {
            r.i8()
            if (major == 5) r.skip(16)
            val v = List(6) { r.i8() }
            if (major == 5) r.intByteStr()
            val tempoChange = r.i32()
            v.forEach { if (it >= 0) r.skip(1) }
            if (tempoChange >= 0) r.skip(if (v510) 2 else 1)
            if (major >= 4) r.skip(1)
            if (major == 5) { r.skip(1); if (v510) { r.intByteStr(); r.intByteStr() } }
        }
        fun noteEffects(): String {
            if (major == 3) {
                val f = r.u8(); if (f and 0x01 != 0) bend(); if (f and 0x10 != 0) r.skip(4)
                return fx(f and 0x02 != 0, f and 0x04 != 0, f and 0x01 != 0, false)
            }
            val f1 = r.u8(); val f2 = r.u8()
            if (f1 and 0x01 != 0) bend()
            if (f1 and 0x10 != 0) r.skip(if (major == 5) 5 else 4)  // grace note
            if (f2 and 0x04 != 0) r.skip(1)
            val slide = if (f2 and 0x08 != 0) r.i8() else 0  // to the next note: 1 or 2, in GP5 those bits among others
            if (f2 and 0x10 != 0) { val h = r.i8(); if (major == 5) r.skip(when (h) { 2 -> 3; 3 -> 1; else -> 0 }) }
            if (f2 and 0x20 != 0) r.skip(2)
            return fx(f1 and 0x02 != 0, if (major == 5) slide and 3 != 0 else slide == 1 || slide == 2, f1 and 0x01 != 0, f2 and 0x40 != 0)
        }
        /** Returns (fret, note type, ornaments): type 2 = tied, 3 = dead. */
        fun note(): Triple<Int, Int, String> {
            val f = r.u8()
            val type = if (f and 0x20 != 0) r.u8() else 1
            if (major < 5 && f and 0x01 != 0) r.skip(2)
            if (f and 0x10 != 0) r.i8()
            val fret = if (f and 0x20 != 0) r.i8() else 0
            if (f and 0x80 != 0) r.skip(2)
            if (major == 5) { if (f and 0x01 != 0) r.skip(8); r.skip(1) }
            return Triple(fret, type, if (f and 0x08 != 0) noteEffects() else "")
        }
        val tupletTimes = mapOf(3 to 2, 5 to 4, 6 to 4, 7 to 4, 9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8)
        fun beat(t: T): Ev {
            val f = r.u8()
            if (f and 0x40 != 0) r.u8()  // empty / rest status
            var len = 4.0 / (1 shl (r.i8() + 2).coerceIn(0, 8))
            if (f and 0x01 != 0) len *= 1.5
            if (f and 0x20 != 0) { val n = r.i32(); len *= (tupletTimes[n] ?: n).toDouble() / n }
            if (f and 0x02 != 0) chord()
            if (f and 0x04 != 0) r.intByteStr()
            val shaken = f and 0x08 != 0 && beatEffects()
            if (f and 0x10 != 0) mixTable()
            val strings = r.u8()
            val fresh = mutableListOf<Hit>(); var tied = false; var tiedFx = ""
            for (s in 1..7) if (strings and (1 shl (7 - s)) != 0) {
                val (fret, type, own) = note()
                val fx = if (shaken && '~' !in own) "$own~" else own
                when {
                    type == 2 -> { tied = true; tiedFx += fx }
                    type != 3 && s <= t.tuning.size -> fresh += Hit(t.tuning[s - 1] + fret, fx)
                }
            }
            if (major == 5) { r.skip(1); if (r.u8() and 0x08 != 0) r.skip(1) }
            return Ev(len, fresh, fresh.isEmpty() && tied, tiedFx)
        }

        val evs = List(trackCount) { List(measureCount) { List(2) { mutableListOf<Ev>() } } }
        for (m in 0 until measureCount) for (t in 0 until trackCount) {
            repeat(if (major == 5) 2 else 1) { v ->
                val n = r.i32()
                need(n in 0..1000)
                repeat(n) { evs[t][m][v] += beat(tracks[t]) }
            }
            if (major == 5) r.p = minOf(r.p + 1, bytes.size)  // line-break byte, missing after the very last measure
        }
        val order = playOrder(signs)
        return tracks.mapIndexed { t, tr -> Raw(tr.name, tr.drums, unfold(List(measureCount) { Bar(barLen[it], evs[t][it], markers[it]) }, order)) } to tempo
    }
}
