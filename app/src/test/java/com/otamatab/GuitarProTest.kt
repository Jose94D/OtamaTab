package com.otamatab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GuitarProTest {
    private fun read(name: String) = GuitarPro.read(javaClass.getResource("/gp/$name")!!.readBytes())

    @Test
    fun picksAnotherVoiceOrTheLowestNote() {
        val bytes = javaClass.getResource("/gp/Voices.gp5")!!.readBytes()
        val first = GuitarPro.read(bytes).single()
        assertEquals(2, first.voices)
        assert(GuitarPro.read(bytes, voice = 1).single().text != first.text)
        val chords = javaClass.getResource("/gp/Chords.gp3")!!.readBytes()
        val high = GuitarPro.read(chords).single()
        assert(high.chords)
        assert(GuitarPro.read(chords, low = true).single().text != high.text)
        assertEquals(high.text, GuitarPro.read(chords, voice = 5).single().text)  // missing voice falls back to the first
    }

    @Test
    fun readsGpxLikeTheSameSongInGp7() {
        val gpx = read("serenade.gpx")
        val gp7 = read("serenade.gp")
        assertEquals(gp7.map { it.name }, gpx.map { it.name })
        assertEquals(gp7.first().text.lines().take(8), gpx.first().text.lines().take(8))
        assert(read("notes.gpx").isNotEmpty())
    }

    @Test
    fun theCapoRaisesEveryNote() {
        // serenade.gp with its capo moved from 0 to fret 2: frets count from the capo.
        val diff = midis(read("serenade.gp").first()).zip(midis(edited("CapoFret", "Fret", 2))) { a, b -> b - a }.distinct()
        assertEquals(1, diff.size)
        assertEquals(2, Math.floorMod(diff.single(), 12))
    }

    @Test
    fun aPartialCapoKeepsThePitch() {
        // Guitar Pro writes absolute frets under a partial capo, so a partial capo on every string changes nothing.
        val partial = GuitarPro.read(edited("PartialCapoFret", "Fret", 3, "PartialCapoStringFlags" to "63"))
        assertEquals(midis(read("serenade.gp").first()), midis(partial.first()))
    }

    private fun midis(t: GuitarPro.Track) = Otamatone.parse(t.text).filterIsInstance<Otamatone.Tok.Note>().map { it.midi }
    private fun midis(gp: ByteArray) = midis(GuitarPro.read(gp).first())

    /** serenade.gp with the value of property [name] (inside its <[tag]>) set to [value]; [flags] also sets a <Flags> property. */
    private fun edited(name: String, tag: String, value: Int, flags: Pair<String, String>? = null): ByteArray {
        val original = javaClass.getResource("/gp/serenade.gp")!!.readBytes()
        val tmp = java.io.File.createTempFile("serenade", ".gp").apply { deleteOnExit(); writeBytes(original) }
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            java.util.zip.ZipFile(tmp).use { zip -> zip.entries().toList().forEach { e ->
                var data = zip.getInputStream(e).readBytes()
                if (e.name == "Content/score.gpif") {
                    var x = String(data).replace(Regex("(name=\"$name\">\\s*<$tag>)0")) { it.groupValues[1] + value }
                    if (flags != null) x = x.replace(Regex("(name=\"${flags.first}\">\\s*<Flags>)0")) { it.groupValues[1] + flags.second }
                    check(Regex("name=\"$name\">\\s*<$tag>$value<").containsMatchIn(x)) { "$name was not set" }
                    data = x.toByteArray()
                }
                z.putNextEntry(java.util.zip.ZipEntry(e.name)); z.write(data); z.closeEntry()
            } }
        }
        return out.toByteArray()
    }

    @Test
    fun keepsTheRealTempo() {
        val t = read("serenade.gp").first()
        assertEquals(94, t.bpm)
        assertEquals(12, t.perBeat)  // the lead mixes 16ths with 16th triplets ("B3 - B4 - B3 -")
    }

    @Test
    fun readsGp3() = assertTrue(read("Chords.gp3").single().text.startsWith("e0 --- e0 --- | e0 --- e0 ---"))

    @Test
    fun readsGp4WithItsSectionMarker() {
        val text = read("Measure_Header.gp4").single().text
        assertEquals("A2 - A4 - D1 - D2 -\n// compás 1\nA2 - A4 - D1 - D2 -\n# Marker\nA4 - .. ..", text)
        assertEquals(listOf("Inicio", "Marker"), Otamatone.parts(Otamatone.parse(text)).map { it.label })
    }

    @Test
    fun readsGp5FirstVoiceOnly() = assertEquals("E1 - E2 - E3 - E4 - | A3 ------- | .. G0 - .. G0 -", read("Voices.gp5").single().text)

    @Test
    fun readsGp7WithTuplets() {
        // Quarter-note triplets get even slots on a grid of 3 per quarter, instead of 1-2-1 on 8ths.
        val t = read("tuplets.gp").single()
        // Quarter-note triplets, then five notes in one 4/4 bar (quintuplets): 15 slots per beat holds both exactly.
        assertEquals(15, t.perBeat)
        val triplet = "A3 ---------"; val quintuplet = "A1 -----------"
        assertEquals("$triplet $triplet $triplet ${".".repeat(30)} | " + List(5) { quintuplet }.joinToString(" "), t.text)
    }

    @Test
    fun plainRhythmsKeepACoarseGrid() = assertEquals(2, read("serenade.gp").first { it.name == "Bass" }.perBeat)

    private fun numbers(t: GuitarPro.Track) = Otamatone.measures(Otamatone.parse(t.text), t.perBeat).map { it.number }.filter { it > 0 }

    @Test
    fun followsRepeatsAndAlternateEndings() {
        // "[" opens, "xN" closes after N times, "eN" = only on pass N, capitalised words are jump signs.
        fun order(vararg bars: String) = GuitarPro.playOrder(bars.map { b ->
            GuitarPro.Signs('[' in b, Regex("x(\\d)").find(b)?.groupValues?.get(1)?.toInt() ?: 1, Regex("e(\\d)").findAll(b).sumOf { 1 shl (it.groupValues[1].toInt() - 1) },
                b.split(" ").filter { it.firstOrNull()?.isUpperCase() == true }.toSet())
        }).map { it + 1 }
        assertEquals(listOf(1, 2, 3, 2, 3, 4), order("", "[", "x2", ""))
        assertEquals(listOf(1, 2, 1, 2, 3), order("", "x2", ""))  // no start sign: from the beginning
        assertEquals(listOf(1, 1, 1, 2), order("[x3", ""))
        assertEquals(listOf(1, 2, 1, 3, 4), order("[", "e1 x2", "e2", ""))
        assertEquals(listOf(1, 2, 1, 2, 1, 3, 4), order("[", "e1 e2 x3", "e3", ""))
        assertEquals(listOf(1, 1, 2, 3, 2, 3), order("[x2", "[", "x2"))
        assertEquals(listOf(1, 2), order("[", ""))  // never closed
        assertEquals(listOf(1, 1, 2, 1, 1, 2), order("[x2", "x2"))  // the second sign repeats the first one too
        // Expected orders from alphaTab's own tests (bars counted from 1 here).
        assertEquals(listOf(1, 2, 3, 2, 3, 4, 5, 1, 2, 3, 2, 3, 4, 5, 6, 7, 8, 9, 8, 9, 10, 11, 7, 8, 9, 8, 9, 10, 11),
            order("[", "[", "x2", "", "x2", "", "[", "[", "x2", "", "x2"))  // repeats inside repeats
        assertEquals(listOf(1, 2, 1, 3, 4, 5, 4, 6, 4, 6, 4, 6, 7), order("[", "e1", "e2 x2", "[", "e1", "e2 e3 e4 x4", ""))
        assertEquals(listOf(1, 2, 1, 2, 3, 1, 2, 3, 4), order("[", "x2", "DaCapo", ""))
        assertEquals(listOf(1, 2, 1, 2, 3, 4, 1, 2, 3), order("[", "x2", "Fine", "DaCapoAlFine", ""))
        assertEquals(listOf(1, 2, 1, 2, 3, 4, 1, 2, 3, 5), order("[", "x2", "DaCoda", "DaCapoAlCoda", "Coda"))
        assertEquals(listOf(1, 2, 1, 2, 3, 4, 5, 5, 6, 7, 8, 9, 4, 5, 6, 11, 12, 13, 13),
            order("[", "x2", "", "Segno", "[x2", "DaCoda", "", "", "DaSegnoAlCoda", "", "Coda", "", "[x2"))
        assertEquals(listOf(1, 2, 3, 1, 2, 3, 1, 2, 4), order("[", "DaCoda", "x2 DaCapoAlCoda", "Coda"))  // the jump waits for the last pass
        assertEquals(listOf(1, 2, 3, 2, 4, 5), order("", "[", "e1 x2 DaCapo", "e2", ""))  // not in an ending that is skipped
        assertEquals(listOf(1, 2, 3, 4, 1, 2, 3, 4, 5), order("", "DaCoda", "Coda", "DaCapoAlCoda", ""))
        assertEquals(listOf(1, 2, 3, 4, 2, 3, 4), order("", "Segno", "", "DaSegno"))  // no endless loop: each jump is followed once
        // A real file with one jump sign on each bar: the D.C. of bar 6 is the first one followed, then it plays to the end.
        assertEquals((1..6) + (1..19), numbers(read("Directions.gp5").first()))
        // The same song in three formats; the order is the one alphaTab's own tests expect.
        for (f in listOf("endings.gp5", "endings.gpx", "endings.gp")) assertEquals(f, listOf(1, 2, 1, 3, 4, 1, 2, 1, 5), numbers(read(f).single()))
        assertEquals(4000, GuitarPro.playOrder(List(4000) { GuitarPro.Signs(true, 100, 0) }).size)
    }

    @Test
    fun readsMidi() {
        fun vlq(n: Int) = if (n < 128) listOf(n) else listOf(0x80 or (n shr 7), n and 0x7F)
        fun track(vararg events: List<Int>) = events.flatMap { it }.let { e ->
            listOf(0x4D, 0x54, 0x72, 0x6B, 0, 0, e.size shr 8, e.size and 0xFF) + e
        }
        fun on(delta: Int, key: Int, ch: Int = 0) = vlq(delta) + listOf(0x90 + ch, key, 90)
        fun off(delta: Int, key: Int, ch: Int = 0) = vlq(delta) + listOf(0x90 + ch, key, 0)
        val end = listOf(0, 0xFF, 0x2F, 0)
        val head = listOf(0x4D, 0x54, 0x68, 0x64, 0, 0, 0, 6, 0, 1, 0, 3, 0x01, 0xE0)  // format 1, 3 tracks, 480 per quarter
        val song = track(
            listOf(0, 0xFF, 0x51, 3, 0x09, 0x27, 0xC0),  // 100 BPM
            listOf(0, 0xFF, 0x58, 4, 3, 2, 24, 8),  // 3/4
            vlq(1440) + listOf(0xFF, 0x06, 4) + "Coro".map { it.code }, end,
        )
        val flute = track(
            listOf(0, 0xFF, 0x03, 6) + "Flauta".map { it.code },
            on(5, 72), off(470, 72), on(5, 76), off(470, 76), on(10, 79), off(470, 79),  // played by hand, a bit late
            on(0, 72), on(0, 76), off(480, 72), off(0, 76),  // a chord
            on(0, 79), off(1440, 79), end,  // a half note and a quarter into the next bar
        )
        val drums = track(on(0, 36, 9), off(480, 36, 9), end)
        val t = GuitarPro.read((head + song + flute + drums).map { it.toByte() }.toByteArray()).single()
        assertEquals("Flauta", t.name); assertEquals(100, t.bpm); assertTrue(t.chords)
        assertEquals("e8 - e12 - e15 -\n# Coro\ne12 - e15 --- | -- ....", t.text)
    }

    @Test
    fun playedInMidiKeepsTripletsAndSwing() {
        // 480 ticks a quarter, 4/4, every note a few ticks off: a quarter, swung eighths, a triplet, four sixteenths.
        val starts = listOf(6, 480 - 8, 480 + 330, 960 + 4, 960 + 165, 960 + 310, 1440 - 5, 1440 + 128, 1440 + 236, 1440 + 365)
        val keys = listOf(72, 74, 76, 77, 76, 74, 72, 74, 76, 77)
        val ev = mutableListOf<Int>(); var tick = 0
        fun at(t: Int, vararg e: Int) { val d = t - tick; tick = t; ev += (if (d < 128) listOf(d) else listOf(0x80 or (d shr 7), d and 0x7F)) + e.toList() }
        for (i in starts.indices) { at(starts[i], 0x90, keys[i], 90); at((starts.getOrNull(i + 1) ?: 1920) - 20, 0x90, keys[i], 0) }
        ev += listOf(0, 0xFF, 0x2F, 0)
        val bytes = listOf(0x4D, 0x54, 0x68, 0x64, 0, 0, 0, 6, 0, 0, 0, 1, 0x01, 0xE0, 0x4D, 0x54, 0x72, 0x6B, 0, 0, ev.size shr 8, ev.size and 0xFF) + ev
        val t = GuitarPro.read(bytes.map { it.toByte() }.toByteArray()).single()
        assertEquals(12, t.perBeat)  // thirds and quarters of a beat
        assertEquals("e8 ----------- e10 ------- e12 --- e13 --- e12 --- e10 --- e8 -- e10 -- e12 -- e13 --", t.text)
    }

    @Test
    fun readsOrnaments() {
        val expected = mapOf(
            "slides" to "B1/ - B2 - A1/ - A2 - | B1 - B2 - B3 - B4 -",  // slides in from or out to nowhere are left out
            "hammer" to "B1 - B2 - e0h - e1 - | e4h - e5h - e6 - e10h - e11 -",
            "bends" to "G3b --- G3b --- | e1b -------",
            "vibrato" to "B3~ - B3~ - B4~ - B4~ -",  // two on the note, two on the whole beat
        )
        for ((name, text) in expected) for (ext in listOf("gp5", "gp")) assertEquals("$name.$ext", text, read("$name.$ext").single().text)
        val old = read("Effects.gp4").single().text.replace("\n", " ")
        for (note in listOf("A2h", "A3b", "D0/", "D1/", "B4~", "G2~")) assertTrue("$note: $old", " $note " in old)
        assertTrue("D4 - G0 -" in old)  // GP4 slides out of the note, not to the next one
    }

    @Test
    fun barsKeepTheNumbersOfTheFile() =
        assertEquals(listOf(1, 18, 1, 30), read("serenade.gp").map { numbers(it).first() })

    @Test
    fun listsInstrumentsAndSkipsDrums() {
        assertEquals(listOf("Lead", "Rhythm", "Bass", "Keyboard"), read("serenade.gp").map { it.name })
        assertEquals(listOf("Electric Bass"), read("001_Funky_Guy.gp5").map { it.name })  // its drum kit is left out
        assertThrows(IllegalArgumentException::class.java) { read("drum-tabs.gp") }
    }

    @Test
    fun everyTrackConvertsToOtamatone() {
        val files = listOf(
            "001_Funky_Guy.gp5", "Demo_v5.gp5", "Chords.gp3", "Effects.gp4", "Voices.gp5", "Tie.gp5", "Directions.gp5",
            "Duration.gp3", "Measure_Header.gp4", "Unknown_Chord_Extension.gp5", "serenade.gp", "notes.gp", "tuplets.gp",
        )
        for (f in files) for (t in read(f)) assertTrue("$f ${t.name}", Otamatone.convert(t.text).marks.isNotEmpty())
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(IllegalArgumentException::class.java) { GuitarPro.read("hola, esto no es un tab".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { GuitarPro.read("BCFZ....".toByteArray()) }
    }
}
