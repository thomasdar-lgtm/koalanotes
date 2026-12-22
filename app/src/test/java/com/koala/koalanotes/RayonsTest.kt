package com.koala.koalanotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RayonsTest {
    private fun r(t: String) = RAYONS[rayon(t)]

    @Test fun reconnaitLesArticles() {
        mapOf(
            "Pommes" to "Fruits et légumes", "pommes de terre" to "Fruits et légumes", "2 kg de carottes" to "Fruits et légumes",
            "Laitue" to "Fruits et légumes", "Lait" to "Crèmerie", "Yaourts à la fraise" to "Crèmerie", "Œufs" to "Crèmerie",
            "Baguette" to "Boulangerie", "Pâtes" to "Épicerie salée", "Pâté" to "Boucherie et poissonnerie", "Jus d'orange" to "Boissons",
            "Papier toilette" to "Hygiène et beauté", "Liquide vaisselle" to "Entretien", "Croquettes chat" to "Animaux",
            "Glace vanille" to "Surgelés", "Café" to "Épicerie sucrée", "Thé" to "Épicerie sucrée", "Steak haché" to "Boucherie et poissonnerie",
            "Ampoule" to "Entretien", "Cadeau pour Cindy" to "Autres", "Sirop de menthe" to "Épicerie sucrée",
        ).forEach { (t, attendu) -> assertEquals(t, attendu, r(t)) }
    }

    @Test fun rangeLaListe() {
        val n = Note("c", "T", "thomas", "Courses", liste = true, items = listOf(
            Item("a", "Lessive", ordre = 1.0), Item("b", "Pain", ordre = 2.0), Item("c", "Tomates", ordre = 3.0),
            Item("d", "Beurre", true, ordre = 4.0), Item("e", "Cadeau", ordre = 5.0), Item("f", "Lait", ordre = 6.0),
        ))
        assertNull(groupesRayon(n.aFaire))
        val r = rangerParRayon(n)
        assertEquals(listOf("Tomates", "Pain", "Lait", "Lessive", "Cadeau"), r.aFaire.map { it.texte })
        assertEquals(listOf("Beurre"), r.faits.map { it.texte })
        val g = groupesRayon(r.aFaire); assertNotNull(g)
        assertEquals(listOf("Fruits et légumes", "Boulangerie", "Crèmerie", "Entretien", "Autres"), g!!.map { RAYONS[it.first] })
        assertEquals(false, rangeable(listOf(Item("x", "Lait"), Item("y", "Cadeau"))))
    }
}
