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

    @Test fun leMicroResteOuvertEntreLesPhrases() {
        d.demarrer(); d.entendu("acheter du"); d.segment("Acheter du pain."); d.entendu("et appeler"); d.segment("Et appeler Cindy.")
        assertEquals("Acheter du pain. Et appeler Cindy.", d.texte); assertEquals(1, m.ecoutes); assertTrue(d.ecoute)
        d.finSession(); assertEquals(2, m.ecoutes)
        d.finSession(); d.finSession(); assertFalse(d.ecoute)
        assertEquals("Acheter du pain. Et appeler Cindy.", d.texte)
    }

    @Test fun rienEnDoubleSiLeMoteurRepeteTout() {
        d.demarrer(); d.segment("Acheter du pain."); d.entendu("acheter du pain et du lait")
        assertEquals("Acheter du pain. Et du lait", d.tout)
        d.segment("Acheter du pain, et du lait"); d.phrase("acheter du pain et du lait")
        assertEquals("Acheter du pain. Et du lait", d.texte)
    }

    @Test fun uneErreurApresUnePhraseRelance() {
        d.demarrer(); d.segment("un deux trois"); d.echec(SpeechRecognizer.ERROR_NO_MATCH)
        d.echec(SpeechRecognizer.ERROR_NO_MATCH); assertTrue(d.ecoute); assertEquals("Un deux trois", d.texte)
    }

    @Test fun googleAvantLeMoteurDuTelephone() {
        val s = "com.samsung.x" to "S"; val t = "com.google.android.tts" to "T"; val g = "com.google.android.googlequicksearchbox" to "G"
        assertEquals(listOf(g, t, null), ordreServices(listOf(s, t, g))); assertEquals(listOf(null), ordreServices(listOf(s)))
    }

    @Test fun decoupageSansRienPerdre() {
        val t = "Première phrase. Une deuxième, plus longue ! Et la fin\navec une ligne. " + "mot ".repeat(300)
        for (max in listOf(30, 120, 400)) { val l = decouper(t, max); assertEquals(t, l.joinToString("")); assertTrue(l.all { it.length <= max }) }
    }

    @Test fun seulesLesVraiesCorrectionsSontAcceptees() {
        assertTrue(correctionPlausible("il faut acheter du pin et du lait", "Il faut acheter du pain et du lait."))
        assertTrue(correctionPlausible("appelé Cindy", "Appeler Cindy"))
        assertFalse(correctionPlausible("il faut acheter du pin et du lait", "Voici le texte corrigé : courses à faire demain matin"))
        assertFalse(correctionPlausible("il faut acheter du pin et du lait pour demain", "Il faut acheter."))
        assertFalse(correctionPlausible("bonjour", ""))
    }
}
