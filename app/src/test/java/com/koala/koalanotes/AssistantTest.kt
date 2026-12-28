package com.koala.koalanotes

import org.junit.Assert.*
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssistantTest {
    private fun c(s: String) = comprendre(s)

    @Test fun listeDeCourses() {
        val a = c("Fais une liste de courses : pain, lait, six œufs et du beurre.")
        assertEquals(Commande.Type.LISTE, a.type); assertEquals("Courses", a.titre); assertEquals(listOf("Pain", "Lait", "Six œufs", "Beurre"), a.items)
        assertEquals(listOf("Pain", "Piles"), c("Fais-moi une liste de courses avec du pain et des piles").items)
        val b = c("Nouvelle liste cadeaux de Noël.")
        assertEquals("Cadeaux de Noël", b.titre); assertTrue(b.items.isEmpty())
        assertEquals(listOf("Eau", "Huile"), c("Liste de courses avec de l'eau virgule de l’huile").items)
    }

    @Test fun ajoutAUneListe() {
        val a = c("Ajoute du café à la liste de courses.")
        assertEquals(Commande.Type.AJOUT, a.type); assertEquals(listOf("Café"), a.items); assertEquals("courses", a.cible)
        val b = c("Ajoute du sucre et de la farine aux courses")
        assertEquals(listOf("Sucre", "Farine"), b.items); assertEquals("courses", b.cible)
        val d = c("Ajoute à la liste de courses des yaourts")
        assertEquals("courses", d.cible); assertEquals(listOf("Yaourts"), d.items)
    }

    @Test fun noteAvecTitre() {
        val a = c("Nouvelle note, titre : garage. Appeler pour la révision avant les vacances")
        assertEquals(Commande.Type.NOTE, a.type); assertEquals("Garage", a.titre); assertEquals("Appeler pour la révision avant les vacances", a.texte); assertTrue(a.instruction)
        val b = c("Titre courses de Noël, acheter les chocolats")
        assertEquals("Courses de Noël", b.titre); assertEquals("Acheter les chocolats", b.texte)
    }

    @Test fun miseEnForme() {
        val a = c("il a dit ouvre les guillemets on verra demain ferme les guillemets à la ligne merci")
        assertFalse(a.instruction); assertEquals("Il a dit «\u00A0on verra demain\u00A0»\nMerci", a.texte)
        assertEquals("Penser à rappeler le garage", c("Penser à rappeler le garage").texte)
        assertFalse(c("Note que le rendez-vous est à 15h").instruction)
    }

    @Test fun options() {
        val a = c("Fais une liste de courses avec pain, lait, mets-la en jaune et partage-la avec Cindy")
        assertEquals(1, a.couleur); assertTrue(a.partage); assertEquals(listOf("Pain", "Lait"), a.items)
        val b = c("Rendez-vous chez le dentiste jeudi, partage avec Cindy")
        assertTrue(b.partage); assertEquals("Rendez-vous chez le dentiste jeudi", b.texte)
        val d = c("Nouvelle note, titre wifi, mot de passe sur la box, épingle-la")
        assertTrue(d.epingle); assertEquals("Wifi", d.titre); assertEquals("Mot de passe sur la box", d.texte)
        assertFalse(c("Faire le partage des tâches").partage)
    }

    @Test fun retrouverLaListe() {
        val l = listOf(Note("1", "u", titre = "Cadeaux", liste = true), Note("2", "u", titre = "Courses", liste = true), Note("3", "u", titre = "Courses", texte = "x"))
        assertEquals("2", trouverListe(l, "course")?.id); assertEquals("1", trouverListe(l, "cadeaux de Noël")?.id); assertNull(trouverListe(l, "bricolage"))
    }

    private val J = """{"type":"%s","titre":"%s","elements":[%s],"cible":"%s","texte":"%s","couleur":"%s","partage":%s,"epingle":false}"""
    private fun j(type: String, titre: String = "", el: String = "", cible: String = "", texte: String = "", couleur: String = "", partage: Boolean = false) =
        J.format(type, titre, el, cible, texte, couleur, partage)

    @Test fun iaListeLibre() {
        val d = "pense à prendre du pain et des piles en rentrant"
        val a = interpreterIA("```json\n" + j("liste", "À prendre", "\"pain\",\"piles\",\"chocolat\"") + "\n```", d)!!
        assertEquals(Commande.Type.LISTE, a.type); assertEquals(listOf("Pain", "Piles"), a.items); assertTrue(a.ia)
        assertNull(interpreterIA(j("liste", "X", "\"chocolat\""), d))
        assertNull(interpreterIA("je ne sais pas", d))
    }

    @Test fun iaAjoutEtOptionsInventees() {
        val d = "faudra racheter de la lessive pour les courses"
        val a = interpreterIA(j("ajout", el = "\"lessive\"", cible = "courses", partage = true), d)!!
        assertEquals("courses", a.cible); assertFalse(a.partage)
        assertNull(interpreterIA(j("ajout", el = "\"lessive\"", cible = "bricolage"), d))
    }

    @Test fun iaNote() {
        val d = "rendez-vous chez le dentiste jeudi à 15h mets ça en rouge"
        val a = interpreterIA(j("note", "Dentiste", texte = "Rendez-vous chez le dentiste jeudi à 15h", couleur = "rouge"), d)!!
        assertEquals(3, a.couleur); assertEquals("", a.titre); assertEquals("Rendez-vous chez le dentiste jeudi à 15h", a.texte)
        val b = interpreterIA(j("note", texte = "Une phrase inventée de toutes pièces"), d)!!
        assertEquals(mettreEnForme(d), b.texte)
    }

    @Test fun choixEntreReglesEtIA() {
        val regle = comprendre("Liste de courses avec tomates oignons poivrons")
        assertTrue(aDetailler(regle))
        val ia = Commande(Commande.Type.LISTE, "Courses", items = listOf("Tomates", "Oignons", "Poivrons"), ia = true)
        assertEquals(listOf("Tomates", "Oignons", "Poivrons"), choisir(regle, ia).items)
        val simple = comprendre("Penser à rappeler le garage")
        assertSame(simple, choisir(simple, null)); assertSame(simple, choisir(simple, Commande(Commande.Type.NOTE, texte = "x", ia = true)))
        val claire = comprendre("Fais une liste de courses avec pain et lait")
        assertSame(claire, choisir(claire, ia))
    }

    @Test fun lIANeSertQueSiCaRessembleAUneCommande() {
        listOf("Penser à rappeler le garage demain matin", "Le code du portail c'est 1234", "Acheter du pain en rentrant", "Liquide de frein à vérifier")
            .forEach { assertFalse(it, ressembleACommande(it)) }
        listOf("Fais-moi une liste pour le bricolage", "Euh crée une note rouge", "Rajoute du lait aux courses", "Je voudrais une liste de choses à faire", "Mets ça dans une note épinglée")
            .forEach { assertTrue(it, ressembleACommande(it)) }
        val c = comprendre("Fais une liste de courses avec des pommes de terre, du lait")
        assertFalse(c.items.toString(), aDetailler(c))
        assertTrue(aDetailler(comprendre("Fais une liste de courses lait pain beurre")))
    }
}
