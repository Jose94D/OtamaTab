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
        // serenade.gp with its capo moved from 0 to fret 2.
        val original = javaClass.getResource("/gp/serenade.gp")!!.readBytes()
        val tmp = java.io.File.createTempFile("serenade", ".gp").apply { deleteOnExit(); writeBytes(original) }
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            java.util.zip.ZipFile(tmp).use { zip -> zip.entries().toList().forEach { e ->
                var data = zip.getInputStream(e).readBytes()
                if (e.name == "Content/score.gpif") data = String(data).replace(Regex("(name=\"CapoFret\">\\s*<Fret>)0")) { it.groupValues[1] + "2" }.toByteArray()
                z.putNextEntry(java.util.zip.ZipEntry(e.name)); z.write(data); z.closeEntry()
            } }
        }
        fun midis(t: GuitarPro.Track) = Otamatone.parse(t.text).filterIsInstance<Otamatone.Tok.Note>().map { it.midi }
        val plain = midis(read("serenade.gp").first())
        val capo = midis(GuitarPro.read(out.toByteArray()).first())
        assertEquals(plain.size, capo.size)
        val diff = plain.zip(capo) { a, b -> b - a }.distinct()
        assertEquals(1, diff.size)
        assertEquals(2, Math.floorMod(diff.single(), 12))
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
        assertEquals("A2 - A4 - D1 - D2 -\n# Marker\nA4 - .. ..", text)
        assertEquals(listOf("Inicio", "Marker"), Otamatone.parts(Otamatone.parse(text)).map { it.label })
    }

    @Test
    fun readsGp5FirstVoiceOnly() = assertEquals("E1 - E2 - E3 - E4 - | A3 ------- | .. G0 - .. G0 -", read("Voices.gp5").single().text)

    @Test
    fun readsGp7WithTuplets() {
        // Quarter-note triplets get even slots on a grid of 3 per quarter, instead of 1-2-1 on 8ths.
        val t = read("tuplets.gp").single()
        assertEquals(3, t.perBeat)
        assertEquals("A3 - A3 - A3 - ...... | A1 - A1 -- A1 - A1 -- A1 -", t.text)
    }

    @Test
    fun plainRhythmsKeepACoarseGrid() = assertEquals(2, read("serenade.gp").first { it.name == "Bass" }.perBeat)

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
