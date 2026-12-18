package com.otamatab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(Update.newer("v0.1.7", "0.1.6"))
        assertTrue(Update.newer("v0.1.10", "0.1.9"))
        assertTrue(Update.newer("v1.0", "0.9.9"))
        assertFalse(Update.newer("v0.1.6", "0.1.6"))
        assertFalse(Update.newer("v0.1.5", "0.1.6"))
        assertFalse(Update.newer("v0.1", "0.1.0"))
    }

    @Test fun notesKeepOnlyTheFirstSectionAsPlainText() {
        val body = "## Novedades\r\n\r\n- **Aviso:** con `Actualizar` se instala.\r\n- Otra cosa.\r\n\r\n## Instalar\r\n\r\nDescarga el APK."
        assertEquals("• Aviso: con Actualizar se instala.\n• Otra cosa.", Update.notes(body))
        assertEquals("Solo texto.", Update.notes("Solo texto."))
        assertEquals("", Update.notes(""))
    }

    @Test fun laterWaitsADayForTheSameVersion() {
        val day = 24 * 60 * 60 * 1000L
        assertTrue(Update.waiting("0.1.9", "0.1.9", 0, day - 1))
        assertFalse(Update.waiting("0.1.9", "0.1.9", 0, day))       // a day later it asks again
        assertFalse(Update.waiting("0.1.10", "0.1.9", 0, 1))        // a newer version is offered at once
        assertFalse(Update.waiting("0.1.9", null, 0, 1))
        assertFalse(Update.waiting("0.1.9", "0.1.9", day, 0))       // clock moved back: ask
    }
}
