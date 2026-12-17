package com.koala.koalanotes

import android.speech.SpeechRecognizer
import org.junit.Assert.*
import org.junit.Test

class DicteeTest {
    private class Faux : Moteur { var ecoutes = 0; var detruit = false
        override fun ecouter() { ecoutes++ }; override fun arreter() {}; override fun detruire() { detruit = true } }
    private val m = Faux()
    private val d = Dictee({ _, f -> f() }) { m }

    @Test fun plusieursPhrasesSEnchainent() {
        d.demarrer(); d.entendu("penser au"); assertEquals("Penser au", d.tout)
        d.phrase("penser au pain"); d.phrase("et au lait.")
        d.phrase("appeler Cindy")
        assertEquals("Penser au pain et au lait. Appeler Cindy", d.texte); assertEquals(4, m.ecoutes); assertTrue(d.ecoute)
    }

    @Test fun leMicroSeCoupeApresDeuxSilences() {
        d.demarrer(); d.phrase("bonjour")
        d.echec(SpeechRecognizer.ERROR_SPEECH_TIMEOUT); assertTrue(d.ecoute)
        d.echec(SpeechRecognizer.ERROR_NO_MATCH); assertFalse(d.ecoute); assertNull(d.erreur); assertEquals("Bonjour", d.texte)
    }

    @Test fun uneErreurNePerdPasLeTexte() {
        d.demarrer(); d.phrase("un"); d.entendu("deux"); d.echec(SpeechRecognizer.ERROR_NETWORK)
        assertEquals("Un deux", d.texte); assertNotNull(d.erreur); assertFalse(d.ecoute)
    }

    @Test fun rienApresLaPauseOuLaFermeture() {
        d.demarrer(); d.entendu("abc"); d.pause(); d.phrase("abc"); assertEquals("Abc", d.texte)
        d.fermer(); d.demarrer(); assertTrue(m.detruit); assertEquals(1, m.ecoutes)
    }

    @Test fun microOccupeAbandonneApresQuelquesEssais() {
        d.demarrer(); repeat(6) { d.echec(SpeechRecognizer.ERROR_RECOGNIZER_BUSY) }
        assertFalse(d.ecoute); assertNotNull(d.erreur)
    }
}
