package com.koala.koalanotes

import org.junit.Assert.*
import org.junit.Test

class ModelTest {
    private fun n(id: String = "n1") = Note(id, "uidT")
    private val liste = n().copy(liste = true, items = listOf(Item("a", "Lait", false, 1.0), Item("b", "Pain", false, 2.0)))

    @Test fun uneNoteEstPriveeParDefaut() = assertFalse(n().partage)

    @Test fun allerRetourFirestore() {
        val x = liste.copy(titre = "Courses", tags = listOf("maison"), couleur = 3, partage = true, epingle = true, majLe = 5)
        assertEquals(x, Note.fromMap("n1", x.toMap()))
    }

    @Test fun partageAbsentOuInvalideResteP() {
        assertFalse(Note.fromMap("x", mapOf("owner" to "u"))!!.partage)
        assertFalse(Note.fromMap("x", mapOf("owner" to "u", "partage" to "oui"))!!.partage)
    }

    @Test fun differencesNEnvoieQueLeNecessaire() {
        val d = differences(liste, liste.copy(items = listOf(Item("a", "Lait", true, 1.0), Item("c", "Œufs", false, 3.0))))
        assertEquals(setOf("items.a.f", "items.a.s", "items.b", "items.c"), d.keys)
        assertSame(Effacer, d["items.b"])
        assertTrue(differences(liste, liste.copy(majLe = 99)).isEmpty())
    }

    @Test fun fusionCochageSimultane() {
        val moi = liste.copy(items = liste.items.map { if (it.id == "a") it.copy(fait = true) else it })
        val elle = liste.copy(items = liste.items.map { if (it.id == "b") it.copy(fait = true) else it } + Item("c", "Œufs", false, 3.0), titre = "Courses")
        val f = fusion(liste, moi, elle)
        assertEquals(listOf(true, true, false), f.items.map { it.fait }); assertEquals("Courses", f.titre)
    }

    @Test fun fusionGardeCeQueJEcris() {
        val f = fusion(n().copy(texte = "a"), n().copy(texte = "ab"), n().copy(texte = "a", titre = "T"))
        assertEquals("ab", f.texte); assertEquals("T", f.titre)
    }

    @Test fun fusionSuppression() {
        val f = fusion(liste, liste.copy(items = liste.items.drop(1)), liste)
        assertEquals(listOf("b"), f.items.map { it.id })
    }

    @Test fun entreeCreeUnArticleAuBonEndroit() {
        val (r, f) = saisirItem(liste, "a", "Lait\nBeurre")
        assertEquals(listOf("Lait", "Beurre", "Pain"), r.items.map { it.texte }); assertEquals(r.items[1].id, f)
        val (c, _) = saisirItem(liste, "b", "Pain\nA\nB\nC")
        assertEquals(listOf("Lait", "Pain", "A", "B", "C"), c.items.map { it.texte })
    }

    @Test fun texteVersListeEtRetour() {
        val x = basculerListe(n().copy(texte = "Lait\n\nPain"))
        assertEquals(listOf("Lait", "Pain"), x.items.map { it.texte }); assertTrue(x.liste)
        val y = basculerListe(x.copy(items = x.items.mapIndexed { i, it -> it.copy(fait = i == 0) }))
        assertEquals("✓ Lait\nPain", y.texte); assertTrue(basculerListe(y).items[0].fait)
    }

    @Test fun rechercheSansAccents() {
        val x = n().copy(titre = "Idées cadeaux Noël", texte = "Écharpe, cœur en chocolat", tags = listOf("Fêtes"))
        listOf("noel", "IDEES", "écharpe noël", "coeur", "fetes").forEach { assertTrue(it, correspond(x, it)) }
        assertFalse(correspond(x, "noel voiture"))
    }

    @Test fun triEtFiltres() {
        val l = listOf(n("1").copy(majLe = 1), n("2").copy(majLe = 2, partage = true), n("3").copy(majLe = 0, epingle = true, tags = listOf("x")), n("4").copy(corbeille = 9))
        assertEquals(listOf("3", "2", "1"), visibles(l, Filtre.Toutes, "").map { it.id })
        assertEquals(listOf("2"), visibles(l, Filtre.Partagees, "").map { it.id })
        assertEquals(listOf("3", "1"), visibles(l, Filtre.Privees, "").map { it.id })
        assertEquals(listOf("3"), visibles(l, Filtre.Tag("x"), "").map { it.id })
    }

    @Test fun leWidgetCacheLesPrivees() {
        val l = listOf(n("1").copy(titre = "Cadeaux Cindy"), n("2").copy(titre = "Courses", partage = true))
        assertEquals(listOf("Courses"), lignesWidget(l, false).map { it.titre })
        assertEquals(2, lignesWidget(l, true).size)
    }

    @Test fun statutsAllerRetourEtDifferences() {
        val x = liste.copy(suivi = true, items = listOf(liste.items[0].avecStatut(2), liste.items[1].avecStatut(RECU)))
        assertEquals(x, Note.fromMap("n1", x.toMap())); assertTrue(x.items[1].fait)
        assertEquals(setOf("suivi", "items.a.s", "items.b.f", "items.b.s"), differences(liste, x).keys)
    }

    @Test fun caseCocheeParUneAncienneVersion() {
        fun lu(f: Boolean, s: Int?) = Note.fromMap("x", mapOf("owner" to "u", "items" to mapOf("a" to mapOf("t" to "A", "f" to f, "s" to s))))!!.items[0].statut
        assertEquals(listOf(RECU, RECU, 0, 1), listOf(lu(true, null), lu(true, 1), lu(false, RECU), lu(false, 1)))
    }

    @Test fun fusionDesStatuts() {
        val moi = liste.copy(items = listOf(liste.items[0].avecStatut(1), liste.items[1]))
        val autre = liste.copy(items = listOf(liste.items[0], liste.items[1].avecStatut(RECU)))
        assertEquals(listOf(1, RECU), fusion(liste, moi, autre).items.map { it.statut })
    }

    @Test fun decocherRemetAAcheter() = assertEquals(0, liste.items[0].avecStatut(RECU).coche().statut)

    private val achats = liste.copy(suivi = true)
    private fun colis(id: String, statut: String, ref: String = "") = Colis(id, ref, "", "Colissimo", statut, statut, false)

    @Test fun unColisCreeDepuisLaNoteSeRelieEtAvance() {
        val r = appliquerColis(achats, listOf(colis("k1", "TRANSIT", "a")))
        assertEquals("k1", r.items[0].colis); assertEquals(2, r.items[0].statut); assertEquals(0, r.items[1].statut)
        assertEquals(r, appliquerColis(r, listOf(colis("k1", "TRANSIT", "a"))))
        val livre = appliquerColis(r, listOf(colis("k1", "DELIVERED", "a")))
        assertEquals(RECU, livre.items[0].statut); assertTrue(livre.items[0].fait)
    }

    @Test fun leStatutNeReculePas() {
        val r = achats.copy(items = listOf(achats.items[0].copy(colis = "k1").avecStatut(RECU)))
        assertEquals(RECU, appliquerColis(r, listOf(colis("k1", "INFO"))).items[0].statut)
    }

    @Test fun colisDelieOuInconnuNeChangeRien() {
        val d = achats.copy(items = listOf(achats.items[0].copy(colis = DELIE), achats.items[1].copy(colis = "chez-cindy")))
        assertEquals(d, appliquerColis(d, listOf(colis("k1", "DELIVERED", "a"))))
        assertEquals(liste, appliquerColis(liste, listOf(colis("k1", "DELIVERED", "a"))))
    }

    @Test fun leColisSurvitALaSynchro() {
        val x = achats.copy(items = listOf(achats.items[0].copy(colis = "k1"), achats.items[1]))
        assertEquals(x, Note.fromMap("n1", x.toMap())); assertEquals(setOf("items.a.c"), differences(achats, x).keys)
        assertEquals("k1", fusion(achats, x, achats).items[0].colis)
    }

    @Test fun rangApresDeplacement() {
        val l = listOf(Item("a", ordre = 1.0), Item("b", ordre = 2.0), Item("c", ordre = 3.0))
        assertEquals(1.5, nouvelOrdre(listOf(l[0], l[2], l[1]), 1)!!, 0.0)
        assertEquals(0.0, nouvelOrdre(listOf(l[2], l[0], l[1]), 0)!!, 0.0)
        assertEquals(4.0, nouvelOrdre(listOf(l[1], l[2], l[0]), 2)!!, 0.0)
        assertNull(nouvelOrdre(listOf(l[0]), 0))
    }
}
