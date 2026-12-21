package com.otamatab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class OtamatoneTest {
    @Test
    fun transposesBySemitonesAndKeepsTheRest() {
        val text = "// hola\n# Coro\nE0 A2 - | e3 . B1"
        assertEquals("// hola\n# Coro\nE1 A3 - | e4 . B2", Otamatone.transpose(text, 1))
        assertEquals(text, Otamatone.transpose(Otamatone.transpose(text, 1), -1))
        val notes = { t: String -> Otamatone.parse(t).filterIsInstance<Otamatone.Tok.Note>().map { it.midi } }
        assertEquals(notes(text).map { it + 5 }, notes(Otamatone.transpose(text, 5)))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { Otamatone.transpose(text, -1) }
    }

    @Test
    fun aSharedTabCanBePastedBack() {
        val guitar = "e0 e1 | e3 -\n# Coro\nB3 ."
        val r = Otamatone.convert(guitar)
        val msg = Otamatone.shareText("Prueba", 90, r, guitar)
        assert(msg.startsWith("// OtamaTab · Prueba · 90 BPM"))
        assert("1 = " in msg)
        assertEquals(r.tokens, Otamatone.convert(msg).tokens)
        assertEquals(90 to 1, Otamatone.sharedTempo(msg))
        assertEquals(94 to 4, Otamatone.sharedTempo(Otamatone.shareText("A · B", 94, r, guitar, perBeat = 4)))
        assertEquals(null, Otamatone.sharedTempo(guitar))
    }

    @Test
    fun plainIgnoresAccentsAndCase() {
        assert("cancion" in Otamatone.plain("Mi Canción"))
        assertEquals("arbol nino", Otamatone.plain("Árbol NIÑO"))
    }

    @Test
    fun countInComesBeforeTheSong() {
        val song = ShortArray(10000) { 100 }
        val out = Otamatone.withClicks(song, beat = 5000, countIn = 4, metronome = false, rate = 44100)
        assertEquals(30000, out.size)
        assertEquals(true, (0 until 50).any { out[it].toInt() != 0 })        // first click
        assertEquals(0, out[4000].toInt())                                     // quiet between clicks
        assertEquals(100, out[29000].toInt())                                  // song untouched without metronome
        val ticked = Otamatone.withClicks(song, beat = 5000, countIn = 0, metronome = true, rate = 44100)
        assertEquals(true, (5010 until 5060).any { ticked[it].toInt() != 100 }) // click on the song's 2nd beat
    }

    @Test
    fun synthKeepsRestsSilentAndStaysInRange() {
        val pcm = Otamatone.synth(listOf(Otamatone.Step(72, 2), Otamatone.Step(null, 1), Otamatone.Step(79, 1), Otamatone.Step(84, 3)), beat = 4410, rate = 44100)
        assertEquals(7 * 4410, pcm.size)
        assertEquals(0, (2 * 4410 until 3 * 4410).maxOf { kotlin.math.abs(pcm[it].toInt()) })
        val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
        assertEquals(true, peak in 3000..32000)
    }

    @Test
    fun followWaitsForTheRightNoteAndABreakBetweenRepeats() {
        val f = Otamatone.Follow(listOf(60, 60, 62))
        f.hear(62f); f.hear(62f)
        assertEquals(0, f.at)  // wrong note
        f.hear(60.3f); assertEquals(0, f.at)
        f.hear(59.8f); assertEquals(1, f.at)  // held twice, a bit out of tune
        f.hear(60f); f.hear(60f)
        assertEquals(1, f.at)  // still the same press: repeat needs a break
        f.hear(null); f.hear(60f); f.hear(60f)
        assertEquals(2, f.at)
        f.hear(62f); f.hear(62f)
        assertEquals(true, f.done)
    }

    @Test
    fun splitsIntoPartsOfFourBars() {
        val parts = Otamatone.parts(Otamatone.parse("e0 | e1 | e3 |\n e0 - | B3 | | B1"), barsPer = 4)
        assertEquals(2, parts.size)
        assertEquals(4, parts[0].tokens.count { it is Otamatone.Tok.Note })
        assertEquals(3, parts[0].tokens.count { it == Otamatone.Tok.Bar })
        assertEquals(listOf(Otamatone.Tok.At(5), Otamatone.Tok.Note(59 + 3), Otamatone.Tok.Bar, Otamatone.Tok.Note(59 + 1)), parts[1].tokens)
        assertEquals("c. 5–6", parts[1].label)
    }

    @Test
    fun splitsBySectionsWhenTheTabHasThem() {
        val parts = Otamatone.parts(Otamatone.parse("e0 | e1\n# Coro\ne3 | e0 | B3\n e1\n# Puente\nB1"))
        assertEquals(listOf("Inicio", "Coro", "Puente"), parts.map { it.label })
        assertEquals(4, parts[1].tokens.count { it is Otamatone.Tok.Note })
        assertEquals(7, Otamatone.bars(Otamatone.parse("e0 | e1\n# Coro\ne3 | e0 | B3\n e1\n# Puente\nB1")))
    }

    @Test
    fun splitsALongSectionIntoEvenPieces() {
        val coro = (1..9).joinToString(" | ") { "e$it" }
        val parts = Otamatone.parts(Otamatone.parse("# Intro\ne0 | e1\n# Coro\n$coro"))
        assertEquals(listOf("Intro", "Coro 1", "Coro 2"), parts.map { it.label })
        assertEquals(listOf(2, 5, 4), parts.map { p -> p.tokens.count { it is Otamatone.Tok.Note } })
    }

    @Test fun convertsTabToMarksAndShiftsOctave() {
        // G2 = A3, G1 = G#3, G4 = B3 -> moved up one octave
        val r = Otamatone.convert(". G2 G2 | G2 G2 G1 .\n. G4 G4 | G4 G2 G2 --")
        assertEquals(listOf("Sol#4", "La4", "Si4"), r.marks.map(Otamatone::noteName))
        assertEquals(". 2 2 | 2 2 1 .\n. 3 3 | 3 2 2 - -", r.tab)
    }

    @Test fun usesCalibratedRange() {
        // Range G4..G5 (67..79): melody A3..B3 must move up one octave and fit.
        val r = Otamatone.convert("G2 G4", low = 67, high = 79)
        assertEquals(listOf(69, 71), r.marks)
        assertEquals(true, r.fits)
        // Two octaves of melody cannot fit in a one-octave range.
        assertEquals(false, Otamatone.convert("E0 e0 e12", low = 67, high = 79).fits)
    }

    @Test fun changesTheKeyOnlyWhenNoOctaveFits() {
        // E2..A#3 (18 semitones) in a 20-semitone range starting at C4: octaves give E4 (top A#5 is out), so it goes down 2.
        val r = Otamatone.convert("E0 G3", low = 60, high = 80)
        assertEquals(listOf(62, 80), r.marks)
        assertEquals(-2, r.key)
        assertEquals(true, r.fits)
        assertEquals(0, Otamatone.convert("G2 G4", low = 67, high = 79).key)
        // Wider than the range: the key is left alone.
        assertEquals(0, Otamatone.convert("E0 e0 e12", low = 67, high = 79).key)
    }

    @Test fun recommendsTheSwitchPosition() {
        val factory = Setting.entries.associateWith { it.factory }
        assertEquals(Setting.Low, Otamatone.bestSetting("E0 E3 A2", factory))      // bass line
        assertEquals(Setting.Mid, Otamatone.bestSetting("e0 e3 B1", factory))      // sung melody
        assertEquals(Setting.Mid, Otamatone.bestSetting("E3 G0 D2", factory))      // low, but not a bass: Mid is preferred
        assertEquals(Setting.Mid, Otamatone.bestSetting("e20 e24", factory))       // Mid too, two octaves down
        // Two octaves and a bit only fit in Mid, however low they are written.
        assertEquals(Setting.Mid, Otamatone.bestSetting("E0 e3", factory))
        // Moving one semitone in Mid beats going down to Low.
        assertEquals(Setting.Mid, Otamatone.bestSetting("B1 e5", factory + (Setting.Mid to 62..80)))
        // A calibration too narrow for the song loses to a position where it fits.
        assertEquals(Setting.Low, Otamatone.bestSetting("E5 G2 D2", factory + (Setting.Mid to 70..74)))
        assertEquals(Setting.Mid, Otamatone.closestSetting(60..84))
    }

    @Test fun ornamentsAreHeard() {
        val rate = 44100
        fun heardAt(steps: List<Otamatone.Step>, sec: Double): Float {
            val pcm = Otamatone.synth(steps, rate, rate)
            val at = (sec * rate).toInt()
            return Otamatone.midiOf(Otamatone.detectPitch(FloatArray(4096) { pcm[at + it] / 32768f }, rate)!!)
        }
        assertEquals(74f, heardAt(listOf(Otamatone.Step(72, 1, "b")), 0.6), 0.35f)  // a bend ends a whole tone up
        assertEquals(72f, heardAt(listOf(Otamatone.Step(72, 1), Otamatone.Step(76, 1)), 0.8), 0.35f)
        assertTrue(heardAt(listOf(Otamatone.Step(72, 1, "/"), Otamatone.Step(76, 1)), 0.8) in 74.5f..76.2f)  // on its way to the next
    }

    @Test fun hearsEveryNoteOfTheThreePositions() {
        val rate = 44100
        for (midi in Setting.Low.factory.first..Setting.High.factory.last) {
            val pcm = Otamatone.synth(listOf(Otamatone.Step(midi, 1)), rate, rate)
            val x = FloatArray(4096) { pcm[5000 + it] / 32768f }  // after the scoop, before the vibrato
            val heard = Otamatone.midiOf(Otamatone.detectPitch(x, rate) ?: error("nothing heard at $midi"))
            assertEquals("note $midi", midi.toFloat(), heard, 0.1f)
        }
    }

    @Test fun startsAtTheChosenNoteOnTheBeat() {
        val toks = Otamatone.parse("e0 - | e1 e3")  // slots: e0 = 0-1, e1 = 2, e3 = 3
        val e1 = toks.indexOf(Otamatone.Tok.Note(65)); val e3 = toks.indexOf(Otamatone.Tok.Note(67))
        assertEquals(Otamatone.timeline(toks) to 0, Otamatone.timelineFrom(toks, -1, 2))
        assertEquals(listOf(Otamatone.Step(65, 1), Otamatone.Step(67, 1)) to 2, Otamatone.timelineFrom(toks, e1, 2))
        // e3 falls in the middle of a beat: half a beat of silence first.
        assertEquals(listOf(Otamatone.Step(null, 1), Otamatone.Step(67, 1)) to 2, Otamatone.timelineFrom(toks, e3, 2))
        assertEquals(1, Otamatone.Follow(listOf(60, 62), start = 1).at)
    }

    @Test fun placesMarksOnTheStem() {
        val bar = Otamatone.CLASSIC_STEM_MM
        assertEquals(0.0, Otamatone.stemMm(56, 56, 83, bar), 1e-9)
        assertEquals(bar, Otamatone.stemMm(83, 56, 83, bar), 1e-9)
        // Semitones get closer toward the face: about 10 mm at the top, under 3 mm at the bottom.
        val gaps = (56 until 83).map { Otamatone.stemMm(it + 1, 56, 83, bar) - Otamatone.stemMm(it, 56, 83, bar) }
        assertTrue(gaps.zipWithNext().all { (a, b) -> b < a } && gaps.first() in 9.0..11.0 && gaps.last() < 3.0)
    }

    @Test fun easyVersionKeepsTheMostPlayedNotes() {
        // e0..e7 once or twice each, plus e12 many times: e12 stays, the rarest notes move to the closest kept one.
        val text = "e0 e0 e1 e2 e2 e3 e3 e4 e4 e5 e5 e7 e12 e12 e12"
        val r = Otamatone.convert(text, simple = true)
        assertEquals(Otamatone.EASY_MARKS, r.marks.size)
        assertEquals(Otamatone.convert(text).marks.size, Otamatone.EASY_MARKS + 2)
        val notes = Otamatone.easy(Otamatone.parse(text)).filterIsInstance<Otamatone.Tok.Note>().map { it.midi - 64 }
        assertEquals(listOf(0, 0, 0, 2, 2, 3, 3, 4, 4, 5, 5, 5, 12, 12, 12), notes)  // e1 -> e0 (more played than e2), e7 -> e5
        // Turned on in a tab it is a comment line: saved with the tab, and the text turns back as it was.
        val on = Otamatone.withEasy(text, true)
        assertEquals(Otamatone.EASY_MARKS, Otamatone.convert(on).marks.size)
        assertEquals(text, Otamatone.withEasy(on, false))
    }

    @Test fun togglesTheMouthSign() {
        val text = "// compás 3\n# Coro\ne0 - B1h | G2"
        assertEquals("// compás 3\n# Coro\ne0 - B1ho | G2", Otamatone.toggleFx(text, 1, 'o'))
        assertEquals(text, Otamatone.toggleFx(Otamatone.toggleFx(text, 1, 'o'), 1, 'o'))
        assertEquals("o", Otamatone.convert(Otamatone.toggleFx(text, 2, 'o')).tokens.filterIsInstance<Otamatone.Tok.Note>()[2].fx)
    }

    @Test fun readsSixLineTabs() {
        val pasted = """
            [Intro]
            Am      G
            e|-------0-----|----------3h5-|
            B|---1-------1-|--3--5h6~-----|
            G|-2---2-------|--------------|
            D|-------------|--------------|
            A|-0-----------|--------------|
            E|-------------|--------------|
            la la la
        """.trimIndent()
        assertEquals("# Intro\nG2 B1 G2 e0 - B1 - | B3 - B5h B6~ - e3h e5 |", Otamatone.fromSixLines(pasted))
        assertEquals(null, Otamatone.fromSixLines(List(6) { "| G2 --- B1 | e0" }.joinToString("\n")))
        Otamatone.convert(Otamatone.fromSixLines(pasted)!!)  // the result is a tab the app reads
        // Typed a character at a time it stays as written; pasted whole, it is converted.
        val typed = pasted.indices.fold("") { old, i -> Otamatone.edited(old, pasted.substring(0, i + 1)) }
        assertEquals(pasted, typed)
        assertEquals(Otamatone.fromSixLines(pasted), Otamatone.edited("", pasted))
        assertEquals(Otamatone.fromSixLines(pasted), Otamatone.edited("e0 e1 ".repeat(40), pasted))  // pasted over a longer tab
        // The letters give each string's tuning: drop D goes below the low E, so the song moves up an octave.
        val drop = "e|------|\nB|------|\nG|------|\nD|------|\nA|------|\nD|-0--2-|"
        assertEquals("D0 D2 |", Otamatone.fromSixLines(drop))
        val down = "Eb|-0-----|\nBb|---1---|\nGb|-----0-|\nDb|-------|\nAb|-------|\nEb|-------|"
        assertEquals("B4 B0 D4 |", Otamatone.fromSixLines(down))  // half a step down: e0 is D#4, B1 is B3, G0 is F#3
    }

    @Test fun ornamentsSurviveEverything() {
        val text = "G7b~ - B8/ | e5h e0"
        assertEquals("e0b~ - e5/ | e7h e2", Otamatone.transpose(text, 2))
        val r = Otamatone.convert(text)
        assertEquals(listOf("b~", "/", "h", ""), r.tokens.filterIsInstance<Otamatone.Tok.Note>().map { it.fx })
        assertEquals(r.tokens, Otamatone.convert(Otamatone.shareText("X", 100, r, text)).tokens)
        assertEquals("ligada a la siguiente · vibrato", Otamatone.fxText("~h"))
    }

    @Test fun numbersBarsFromTheOneInTheText() {
        fun numbers(text: String) = Otamatone.measures(Otamatone.parse(text), 1).map { it.number }
        for (line in listOf("// compás 55", "// bar 55")) assertEquals(listOf(55, 56), numbers("$line\ne0 | e1"))
        assertEquals(listOf(1), numbers("// OtamaTab · compás 9 · 100 BPM\ne0"))
        // Bars 3 to 8, then back to 3: the repeated part is listed once, and each part keeps its numbers.
        val six = "e0 | e1 | e3 | B1 | B3 | e0"
        val toks = Otamatone.parse("// compás 3\n$six\n// compás 3\n$six | e5")
        val parts = Otamatone.parts(toks)
        assertEquals(listOf("3–6", "7–8", "7–9"), parts.map { it.label.substringAfter(' ') })
        assertEquals(listOf(7, 8), Otamatone.measures(parts[1].tokens, 1).map { it.number })
        assertEquals(13, Otamatone.bars(toks))
    }

    @Test fun barsAreLaidOutInRows() {
        val bars = Otamatone.measures(Otamatone.parse("e0 - e1 . | - . . e3\n# Coro\n. . | . . | e0 e1"), 1)
        assertEquals(listOf(1, 2, 3, 4, 5), bars.map { it.number })
        assertEquals(listOf(0 to 2, 2 to 1), bars[0].notes.map { it.at to it.len })
        assertEquals("Coro", bars[2].section)
        val rows = Otamatone.rows(bars) { true }
        assertEquals(listOf(listOf(1, 2), listOf(3, 4), listOf(5)), rows.map { r -> r.map { it.number } })
        // A note held over the bar line, and a tab without bar lines, cut every 8 beats.
        val held = Otamatone.measures(Otamatone.parse("e0 - | - e1"), 1)[1].notes
        assertEquals(listOf(true, false), held.map { it.held })
        val cut = Otamatone.measures(Otamatone.parse(List(10) { "e0" }.joinToString(" ")), 1)
        assertEquals(listOf(1 to 8, 0 to 2), cut.map { it.number to it.slots })
    }

    @Test fun timelineMergesHolds() {
        val t = Otamatone.timeline(Otamatone.parse("e0~ -- . B1"))
        assertEquals(listOf(Otamatone.Step(64, 3, "~"), Otamatone.Step(null, 1), Otamatone.Step(60, 1)), t)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsGarbage() {
        Otamatone.convert("G2 X9")
    }

    @Test fun detectsSinePitch() {
        val rate = 44100
        val x = FloatArray(4096) { (0.5 * sin(2 * PI * 440.0 * it / rate)).toFloat() }
        assertEquals(440f, Otamatone.detectPitch(x, rate)!!, 2f)
        assertNull(Otamatone.detectPitch(FloatArray(4096), rate))
    }

    private fun <T> inEnglish(f: () -> T): T {
        val before = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.ENGLISH)
        return try { f() } finally { java.util.Locale.setDefault(before) }
    }

    @Test
    fun speaksEnglishOutsideSpanish() {
        assertEquals("Do4", Otamatone.noteName(60))
        assertEquals("C4", inEnglish { Otamatone.noteName(60) })
        val shared = inEnglish { Otamatone.shareText("", 94, Otamatone.convert("e0 e1"), "e0 e1", 4) }
        assertTrue(shared, shared.startsWith("// OtamaTab · My tab · 94 BPM · 4 slots per beat"))
        // A tab shared from an English phone brings its tempo to a Spanish one.
        assertEquals(94 to 4, Otamatone.sharedTempo(shared))
        assertEquals(2, Otamatone.parse(shared).count { it is Otamatone.Tok.Note })
        val notes = "## Novedades\n- Hola.\n\n## What's new\n- Hello.\n\n## Instalar\nx"
        assertEquals("• Hola.", Update.notes(notes))
        assertEquals("• Hello.", inEnglish { Update.notes(notes) })
        assertEquals("• Hola.", inEnglish { Update.notes("## Novedades\n- Hola.") })
    }
}
