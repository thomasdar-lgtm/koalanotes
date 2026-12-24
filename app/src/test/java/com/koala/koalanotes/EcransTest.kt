package com.koala.koalanotes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-w360dp-h780dp-xxhdpi")
class EcransTest {
    @get:Rule val r = createComposeRule()
    private val j = System.currentTimeMillis()
    private fun it(t: String, o: Int, f: Boolean = false) = Item("i$o", t, f, o.toDouble())
    private val notes = listOf(
        Note("n1", "T", "thomas", "Idées cadeaux", liste = true, items = listOf(it("Écharpe en laine", 1), it("Coffret de thé", 2), it("Livre de cuisine", 3, true)), couleur = 3, epingle = true, tags = listOf("Noël"), majLe = j),
        Note("n2", "C", "cindy", "Courses", liste = true, items = (1..9).map { k -> it("Article $k", k) }, couleur = 7, partage = true, majLe = j - 1),
        Note("n3", "T", "thomas", "", "Penser à rappeler le garage pour la révision de la voiture avant les vacances.", majLe = j - 2),
        Note("n4", "T", "thomas", "Code du portail", "Demander à Papa", couleur = 1, majLe = j - 3, tags = listOf("maison")),
    )
    private val etat = NotesState(true, "T", notes)

    private fun montrer(c: @Composable () -> Unit) = r.setContent { KoalanotesTheme { Surface(Modifier.fillMaxSize(), color = Fond) { c() } } }
    private fun photo(nom: String) { r.waitForIdle(); r.onAllNodes(isRoot()).onLast().captureRoboImage("build/captures/$nom.png") }

    @Composable private fun accueil(e: NotesState = etat) {
        HomeScreen(e, Who.THOMAS, UpdateState(), Filtre.Toutes, {}, "", {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, {})
    }

    @Test fun accueilSombre() { Theme.mode = "sombre"; montrer { accueil() }; photo("1-accueil-sombre") }
    @Test fun accueilClair() { Theme.mode = "clair"; montrer { accueil() }; photo("2-accueil-clair"); Theme.mode = "sombre" }
    @Test fun accueilVide() { montrer { accueil(NotesState(true, "T")) }; photo("3-vide") }
    @Test fun menuAppuiLong() {
        montrer { accueil() }
        r.onNodeWithText("Idées cadeaux").performTouchInput { longClick() }
        r.onNodeWithText("Partager avec Cindy").assertExists()
        photo("4-menu")
    }
    @Test fun reglages() { montrer { ReglagesScreen(Who.THOMAS, UpdateState(), 2, false, {}, {}, { "" }, { 0 }, {}, {}) }; photo("5-reglages") }
    @Test fun corbeille() { montrer { CorbeilleScreen(notes.map { it.copy(corbeille = j) }, {}, {}, {}) }; photo("6-corbeille") }

    /** Petit serveur simulé, pour vérifier l'enregistrement automatique. */
    private var serveur by mutableStateOf<Note?>(null)
    private var ouvert by mutableStateOf(true)
    private var creations = 0
    private fun editeur(depart: Note, nouvelle: Boolean) {
        if (!nouvelle) serveur = depart
        montrer {
            if (ouvert) EditorScreen(
                depart, nouvelle, serveur, Who.THOMAS, true, listOf("Noël", "maison"),
                { creations++; serveur = it }, { _, b -> serveur = b.copy(majLe = b.majLe + 1) }, { serveur = null }, {}, { ouvert = false },
            )
        }
    }

    @Test fun ecrireUneNote() {
        editeur(Note("x", "T", "thomas"), true)
        r.onNodeWithTag("titre").performTextInput("Essai")
        r.onNodeWithTag("texte").performTextInput("Bonjour")
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("Bonjour", serveur!!.texte); assertEquals("Essai", serveur!!.titre)
        assertFalse(serveur!!.partage)
        r.onNodeWithTag("texte").performTextInput("!")
        r.onNodeWithContentDescription("Retour").performClick(); r.waitForIdle()
        assertTrue("!" in serveur!!.texte); assertEquals(1, creations)
    }

    @Test fun noteVideNonCreee() {
        editeur(Note("x", "T", "thomas"), true)
        r.onNodeWithContentDescription("Retour").performClick(); r.waitForIdle()
        assertEquals(0, creations)
    }

    @Test fun partagerDemandeConfirmation() {
        editeur(notes[0], false)
        r.onNodeWithText("Privée").performClick(); r.waitForIdle()
        assertFalse(serveur!!.partage)
        photo("7-partage")
        r.onNodeWithText("Partager").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertTrue(serveur!!.partage)
        r.onNodeWithText("Partagée").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertFalse(serveur!!.partage)
    }

    @Test fun listeCocherEtEntree() {
        editeur(notes[0], false)
        photo("8-liste")
        r.onNodeWithContentDescription("Cocher Coffret de thé").performClick()
        r.onAllNodesWithTag("item")[0].performTextReplacement("Écharpe en laine\nBonnet")
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals(listOf("Écharpe en laine", "Bonnet", "Coffret de thé", "Livre de cuisine"), serveur!!.items.map { it.texte })
        assertTrue(serveur!!.items[2].fait)
        // Cindy ajoute un article pendant que l'écran est ouvert
        serveur = serveur!!.copy(items = serveur!!.items + it("Bougie", 9)); r.waitForIdle()
        r.onNodeWithText("Bougie").assertExists()
    }

    @Test fun texteEtCouleurs() {
        editeur(notes[3], false)
        r.onNodeWithText("Couleur").performClick(); photo("9-texte")
        r.onNodeWithText("Étiquettes").performClick(); photo("10-etiquettes")
        r.onNodeWithTag("etiquette").performTextInput("noel")
        r.onNodeWithContentDescription("Ajouter l'étiquette").performClick()
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals(listOf("maison", "Noël"), serveur!!.tags)
    }

    /** Le clavier qui s'ouvre réduit l'écran : le titre ne doit pas bouger. */
    @Test fun leTitreResteVisibleAvecLeClavier() {
        var hauteur by mutableStateOf(780)
        montrer {
            androidx.compose.foundation.layout.Box(Modifier.requiredHeight(hauteur.dp)) {
                EditorScreen(Note("x", "T", "thomas"), true, null, Who.THOMAS, true, emptyList(), {}, { _, _ -> }, {}, {}, {})
            }
        }
        val avant = r.onNodeWithTag("titre").getUnclippedBoundsInRoot().top - r.onNodeWithContentDescription("Retour").getUnclippedBoundsInRoot().top
        r.mainClock.advanceTimeBy(500); r.waitForIdle()
        r.onNodeWithTag("texte").assertIsFocused()
        hauteur = 400
        r.mainClock.advanceTimeBy(1500); r.waitForIdle()
        val apres = r.onNodeWithTag("titre").getUnclippedBoundsInRoot().top - r.onNodeWithContentDescription("Retour").getUnclippedBoundsInRoot().top
        photo("11-clavier")
        assertEquals(avant.value, apres.value, 1f)
    }

    @Test fun toucherSousLeTexteEcritALaFin() {
        editeur(notes[3], false)
        r.onNodeWithTag("zone").performTouchInput { click(bottomCenter - androidx.compose.ui.geometry.Offset(0f, 20f)) }
        r.onNodeWithTag("texte").assertIsFocused()
        r.onNodeWithTag("texte").performTextInput(" !")
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("Demander à Papa !", serveur!!.texte)
    }

    /** S25 : 780 dp moins les barres du système ; texte normal puis agrandi. */
    @Test fun reglagesSansDefilement() {
        var echelle by mutableStateOf(1f)
        montrer {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, echelle)) {
                androidx.compose.foundation.layout.Box(Modifier.requiredHeight(660.dp)) { ReglagesScreen(Who.THOMAS, UpdateState(), 2, false, {}, {}, { "" }, { 0 }, {}, {}) }
            }
        }
        for (e in listOf(1f, 1.15f)) {
            echelle = e; r.waitForIdle()
            val max = r.onNode(hasScrollAction()).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].maxValue()
            assertEquals("défilement à l'échelle $e", 0f, max, 0.5f)
        }
        photo("12-reglages-660")
    }

    private val cadeaux = notes[0].copy(suivi = true, items = listOf(
        it("Écharpe en laine", 1), it("Coffret de thé", 2).avecStatut(1), it("Livre de cuisine", 3).avecStatut(2), it("Bougie", 4).avecStatut(RECU)))

    @Test fun suiviDAchats() {
        editeur(cadeaux, false)
        photo("13-suivi")
        r.onNodeWithContentDescription("Statut de Écharpe en laine : À acheter", useUnmergedTree = true).performClick(); photo("14-statut")
        r.onAllNodesWithText("Commandé").onLast().performClick()
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals(listOf(1, 1, 2, RECU), serveur!!.items.map { it.statut })
        r.onNodeWithText("Cases à cocher").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertFalse(serveur!!.suivi); assertEquals(listOf(1, 1, 2, RECU), serveur!!.items.map { it.statut })
    }

    @Test fun accueilAvecSuivi() { montrer { accueil(NotesState(true, "T", listOf(cadeaux) + notes.drop(1))) }; photo("15-accueil-suivi") }

    @Test fun ecranDictee() { montrer { DicteeVue("Penser à réserver le restaurant pour samedi.", "et appeler le", true, null, null, {}, {}, {}) }; photo("16-dictee") }

    @Test fun lienAvecKoalacolis() {
        val colis = listOf(Colis("k1", "", "Commande thé", "Chronopost", "OUT", "En cours de livraison", false), Colis("k2", "i3", "Livre", "Mondial Relay", "PICKUP", "Disponible en point relais", false))
        serveur = cadeaux
        montrer { EditorScreen(cadeaux, false, serveur, Who.THOMAS, true, emptyList(), {}, { _, b -> serveur = b }, {}, {}, {}, colis) }
        r.onNodeWithText("Mondial Relay · Disponible en point relais").assertExists()
        r.onNodeWithContentDescription("Statut de Coffret de thé : Commandé", useUnmergedTree = true).performClick(); photo("17-statut-colis")
        r.onNodeWithText("Suivre un colis").performClick(); photo("18-choix-colis")
        r.onNodeWithText("Commande thé").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("k1", serveur!!.items[1].colis); assertEquals(2, serveur!!.items[1].statut)
        photo("19-note-colis")
        val u = Koalacolis.nouveau(cadeaux.items[1])
        assertEquals("Coffret de thé", u.getQueryParameter("nom")); assertEquals("0", u.getQueryParameter("envoi")); assertEquals("i2", u.getQueryParameter("ref"))
    }

    @Test fun bienvenue() { montrer { androidx.compose.foundation.layout.Box(Modifier.fondAppli()) { WhoScreen {} } }; photo("20-qui") }
    @Test fun suiviClair() { Theme.mode = "clair"; editeur(cadeaux.copy(couleur = 6), false); photo("21-suivi-clair"); Theme.mode = "sombre" }
    @Test fun accueilCouleurs() { montrer { accueil(NotesState(true, "T", (0..7).map { k -> Note("c$k", "T", "thomas", TEINTES[k].nom, "Un texte pour juger du contraste.", couleur = k, majLe = j - k, tags = listOf("test")) })) }; photo("22-couleurs") }

    @Test fun lAccueilNeSuitPasLeClavierQuiSeFerme() {
        lateinit var vue: android.view.View
        montrer { vue = androidx.compose.ui.platform.LocalView.current; accueil() }
        fun clavier(h: Int) {
            r.runOnUiThread {
                val w = androidx.core.view.WindowInsetsCompat.Builder()
                    .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.of(0, 0, 0, h))
                    .setVisible(androidx.core.view.WindowInsetsCompat.Type.ime(), h > 0).build()
                androidx.core.view.ViewCompat.dispatchApplyWindowInsets(vue, w)
            }
            r.waitForIdle()
        }
        fun bas() = r.onNodeWithTag("boutons").getUnclippedBoundsInRoot().bottom.value
        val repos = bas()
        clavier(900)
        assertEquals("au retour d'une note", repos, bas(), 0.5f)
        // Pendant une recherche, les boutons restent au-dessus du clavier
        r.onNode(hasSetTextAction()).performClick(); r.waitForIdle()
        clavier(901)
        assertTrue("pendant une recherche : ${bas()}", bas() < repos - 200)
    }

    @Test fun leClavierSeFermeDesLAppuiSurRetour() {
        val ordre = mutableListOf<String>()
        val faux = object : androidx.compose.ui.platform.SoftwareKeyboardController { override fun show() {}; override fun hide() { ordre += "clavier" } }
        montrer {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalSoftwareKeyboardController provides faux) {
                EditorScreen(Note("x", "T", "thomas"), true, null, Who.THOMAS, true, emptyList(), {}, { _, _ -> }, {}, {}, { ordre += "retour" })
            }
        }
        r.onNodeWithContentDescription("Retour").performClick(); r.waitForIdle()
        assertEquals(listOf("clavier", "retour"), ordre.filterIndexed { i, x -> i == ordre.indexOf(x) })
    }

    @Test fun reglagesClairEtInterrupteur() {
        Theme.mode = "clair"
        var v = false
        montrer { ReglagesScreen(Who.THOMAS, UpdateState(), 0, false, { v = it }, {}, { "" }, { 0 }, {}, {}) }
        r.onNode(isToggleable()).assertIsOff().performClick(); r.waitForIdle()
        assertTrue(v); r.onNode(isToggleable()).assertIsOn()
        photo("23-reglages-clair")
        r.onNodeWithText("Privées dans le widget").performClick(); r.waitForIdle(); assertFalse(v)
        Theme.mode = "sombre"
    }

    private fun editeurDicte(c: suspend (String, (String) -> Unit) -> Correction) {
        val dictee = Note("x", "T", "thomas", texte = "acheter du pin", majLe = j)
        serveur = dictee
        montrer { EditorScreen(dictee, false, serveur, Who.THOMAS, true, emptyList(), {}, { _, b -> serveur = b }, {}, {}, {}, null, c) }
        r.mainClock.advanceTimeBy(1500); r.waitForIdle()
    }

    @Test fun dicteeCorrigeeEtRetourALOriginal() {
        editeurDicte { _, _ -> Correction.Faite("Acheter du pain") }
        assertEquals("Acheter du pain", serveur!!.texte); photo("24-correction")
        r.onNodeWithText("Voir l'original").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("acheter du pin", serveur!!.texte)
        r.onNodeWithText("Remettre la correction").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("Acheter du pain", serveur!!.texte)
        r.onNodeWithTag("texte").performTextReplacement("Autre chose"); r.waitForIdle()
        r.onNodeWithText("Voir l'original").assertDoesNotExist()
    }

    @Test fun laCorrectionNEcrasePasCeQueJEcris() {
        val attente = kotlinx.coroutines.CompletableDeferred<Correction>()
        editeurDicte { _, _ -> attente.await() }
        r.onNodeWithText("Correction du texte…").assertExists()
        r.onNodeWithTag("texte").performTextReplacement("Écrit à la main"); r.waitForIdle()
        attente.complete(Correction.Faite("Acheter du pain")); r.mainClock.advanceTimeBy(1500); r.waitForIdle()
        assertEquals("Écrit à la main", serveur!!.texte)
    }

    @Test fun correctionImpossibleLaisseLeTexte() {
        editeurDicte { _, _ -> Correction.Echec("essai") }
        r.mainClock.advanceTimeBy(15000); r.waitForIdle()
        assertEquals("acheter du pin", serveur!!.texte)
    }

    @Test fun assistantNouvelleListe() {
        montrer { ApercuScreen(comprendre("Fais une liste de courses avec pain, lait et six œufs, mets-la en jaune et partage-la avec Cindy"), null, Who.THOMAS, {}, {}, {}) }
        r.onNodeWithText("Courses").assertExists(); r.onNodeWithText("Partagée avec Cindy").assertExists(); r.onNodeWithText("Créer").assertExists()
        photo("25-assistant-liste")
    }

    @Test fun assistantAjout() {
        val cmd = comprendre("Ajoute du café et des yaourts à la liste de courses")
        montrer { ApercuScreen(cmd, trouverListe(notes, cmd.cible), Who.THOMAS, {}, {}, {}) }
        r.onNodeWithText("Ajouter").assertExists(); r.onNodeWithText("Yaourts").assertExists()
        photo("26-assistant-ajout")
    }

    @Test fun glisserPourReordonner() {
        editeur(notes[1], false)
        r.onAllNodesWithContentDescription("Déplacer")[0].performTouchInput {
            down(center); repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(0f, 40f)) }
        }
        r.waitForIdle(); photo("27-glisser")
        r.onAllNodesWithContentDescription("Déplacer")[0].performTouchInput { up() }
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        val ordre = serveur!!.items.map { it.texte }
        assertTrue(ordre.toString(), ordre.indexOf("Article 1") in 2..5); assertEquals(9, ordre.size)
        assertEquals(1, differences(notes[1], serveur!!).keys.count { it.startsWith("items.") })
    }

    @Test fun annulerUneModification() {
        editeur(notes[1], false)
        r.onNodeWithContentDescription("Annuler la modification").assertDoesNotExist()
        r.onNodeWithContentDescription("Retirer Article 2").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        r.onNodeWithContentDescription("Cocher Article 3").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals(8, serveur!!.items.size); photo("28-annuler")
        r.onNodeWithContentDescription("Annuler la modification").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertFalse(serveur!!.items.first { it.texte == "Article 3" }.fait); assertEquals(8, serveur!!.items.size)
        r.onNodeWithContentDescription("Annuler la modification").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals(9, serveur!!.items.size)
        r.onNodeWithContentDescription("Annuler la modification").assertDoesNotExist()
    }

    @Test fun uneFrappeSAnnuleDUnCoup() {
        editeur(notes[3], false)
        r.onNodeWithTag("zone").performTouchInput { click(bottomCenter - androidx.compose.ui.geometry.Offset(0f, 20f)) }
        r.onNodeWithTag("texte").performTextInput(" et")
        r.onNodeWithTag("texte").performTextInput(" Maman")
        r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("Demander à Papa et Maman", serveur!!.texte)
        r.onNodeWithContentDescription("Annuler la modification").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals("Demander à Papa", serveur!!.texte)
    }

    @Test fun envoyerVersKoalanotes() {
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_SUBJECT, "Recette des crêpes").putExtra(android.content.Intent.EXTRA_TEXT, "Recette des crêpes https://exemple.fr/crepes")
        val p = lirePartage(i)!!
        assertEquals(Partage("Recette des crêpes", "https://exemple.fr/crepes"), p)
        assertNull(lirePartage(android.content.Intent(android.content.Intent.ACTION_VIEW)))
        var choisie: Note? = null
        montrer { EnvoiScreen(p, notes, {}, { choisie = it }, {}) }
        photo("29-envoi")
        r.onNodeWithText("Courses").performClick(); assertEquals("n2", choisie?.id)
        val liste = ajouterTexte(notes[1], Partage("", "- Farine\n- Sucre\n"))
        assertEquals(listOf("Farine", "Sucre"), liste.items.takeLast(2).map { it.texte }); assertEquals(11, liste.items.size)
        assertEquals("Demander à Papa\n\nRecette des crêpes\nhttps://exemple.fr/crepes", ajouterTexte(notes[3], p).texte)
    }

    @Test fun lireUnPapier() {
        assertEquals("Lait\nPain\n\nRappeler Jean", texteDe(listOf(listOf(" Lait", "Pain", ""), listOf(), listOf("Rappeler Jean"))))
        var cam: Boolean? = null
        montrer { HomeScreen(etat, Who.THOMAS, UpdateState(), Filtre.Toutes, {}, "", {}, {}, {}, {}, { cam = it }, { _, _ -> }, {}, {}, {}) }
        r.onNodeWithContentDescription("Lire une photo").performClick(); r.waitForIdle()
        photo("30-photo-choix")
        r.onNodeWithText("Prendre une photo").performClick(); r.waitForIdle(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        assertEquals(true, cam)
    }

    @Test fun texteLuSurLaPhoto() {
        val p = Partage("", "Lait\nPain\nBeurre", photo = true)
        montrer { EnvoiScreen(p, notes, {}, {}, {}) }
        photo("31-photo-lue")
        val l = ajouterTexte(notes[1], p); assertEquals(listOf("Lait", "Pain", "Beurre"), l.items.takeLast(3).map { it.texte })
    }

    @Test fun coursesParRayon() {
        val c = Note("r", "T", "thomas", "Courses", liste = true, majLe = 1, items = listOf("Lessive", "Pain", "Tomates", "Cadeau pour Mamie", "Lait", "Pommes", "Jambon", "Yaourts")
            .mapIndexed { k, t -> Item("i$k", t, ordre = k + 1.0) })
        editeur(c, false)
        photo("32-avant-rayons")
        r.onNodeWithText("Ranger par rayon").performClick(); r.mainClock.advanceTimeBy(1000); r.waitForIdle()
        photo("33-rayons")
        r.onNodeWithText("Fruits et légumes").assertExists(); r.onNodeWithText("Autres").assertExists()
        assertEquals(listOf("Tomates", "Pommes", "Pain", "Jambon", "Lait", "Yaourts", "Lessive", "Cadeau pour Mamie"), serveur!!.aFaire.map { it.texte })
    }
}
