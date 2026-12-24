package com.koala.koalanotes

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

private val Phrases = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/**
 * Écran d'une note. Tout s'enregistre tout seul (une demi-seconde après la frappe, et en quittant).
 * [distante] est la note telle que connue par la synchro : ses changements sont fusionnés pendant l'écriture.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    depart: Note, nouvelle: Boolean, distante: Note?, moi: Who, aMoi: Boolean, tagsConnus: List<String>,
    onCreer: (Note) -> Unit, onModifier: (Note, Note) -> Unit, onSupprimer: (Note) -> Unit,
    onCorbeille: (Note) -> Unit, onBack: () -> Unit, colis: List<Colis>? = null,
    /** Pour une note dictée : corrige le texte selon le sens des phrases. */
    corriger: (suspend (String, (String) -> Unit) -> Correction)? = null,
) {
    val ctx = LocalContext.current
    val clavier = LocalSoftwareKeyboardController.current
    var n by remember { mutableStateOf(depart) }
    var base by remember { mutableStateOf(depart) }
    var existe by remember { mutableStateOf(!nouvelle) }
    var vue by remember { mutableStateOf(distante != null) }
    var jetee by remember { mutableStateOf(false) }
    var focusId by remember { mutableStateOf(if (nouvelle) depart.items.firstOrNull()?.id ?: "texte" else null) }
    var couleurs by remember { mutableStateOf(false) }
    var etiquettes by remember { mutableStateOf(false) }
    var partager by remember { mutableStateOf(false) }

    fun enregistrer() {
        if (jetee) return
        if (!existe) {
            if (n.vide) return
            onCreer(n); existe = true; base = n
        } else if (!n.memeContenu(base)) onModifier(base, n)
        // base n'avance qu'au retour de la synchro : une réponse en retard n'efface donc rien
    }

    // Annuler : états précédents ; une frappe continue compte pour une seule modification
    val historique = remember { mutableStateListOf<Note>() }
    var dernier by remember { mutableStateOf(depart) }
    var ignorer by remember { mutableStateOf(false) }
    var derniereSaisie by remember { mutableLongStateOf(0L) }
    LaunchedEffect(n) {
        if (ignorer) { ignorer = false; dernier = n; return@LaunchedEffect }
        if (n == dernier) return@LaunchedEffect
        val maintenant = System.currentTimeMillis()
        val frappe = differences(dernier, n).keys.all { it == "titre" || it == "texte" || it.endsWith(".t") }
        if (!(frappe && maintenant - derniereSaisie < 1500 && historique.isNotEmpty())) {
            historique.add(dernier); if (historique.size > 60) historique.removeAt(0)
        }
        derniereSaisie = if (frappe) maintenant else 0L
        dernier = n
    }
    fun annuler() {
        val p = historique.removeLastOrNull() ?: return
        ignorer = true; derniereSaisie = 0L
        n = p
    }

    LaunchedEffect(distante) {
        val d = distante
        if (d != null) {
            vue = true
            val f = fusion(base, n, d)
            base = d
            // Changement venu de l'autre téléphone : l'historique ne permettrait plus d'annuler proprement
            // (le simple retour de notre propre enregistrement, qui ne change que la date, ne compte pas)
            if (f != n) { if (f.copy(majLe = n.majLe) != n) historique.clear(); ignorer = true; n = f }
        } else if (vue && !jetee) {
            jetee = true
            toast(ctx, "Cette note n'est plus disponible")
            onBack()
        }
    }
    LaunchedEffect(n) { delay(500); enregistrer() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { enregistrer() }
    DisposableEffect(Unit) {
        onDispose {
            if (n.vide) { if (existe && nouvelle && !jetee) onSupprimer(n) }
            else {
                if (n.liste) n = n.copy(items = n.items.filter { it.texte.isNotBlank() })
                enregistrer()
            }
        }
    }
    // Le clavier se ferme dès l'appui, pas une fois l'écran parti
    val focusManager = LocalFocusManager.current
    fun ranger() { clavier?.hide(); focusManager.clearFocus() }
    BackHandler { ranger(); onBack() }

    // Correction d'une note dictée
    val original = remember { depart.texte }
    var corrige by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (corriger == null || original.isBlank()) return@LaunchedEffect
        info = "Correction du texte…"
        when (val c = corriger(original) { info = it }) {
            is Correction.Faite -> when {
                // Tu as déjà repris le texte à la main : on n'y touche pas
                n.texte != original || n.liste -> info = null
                c.texte == original -> { info = "Rien à corriger"; delay(2500); info = null }
                else -> { info = null; corrige = c.texte; n = n.copy(texte = c.texte) }
            }
            Correction.Indisponible -> {
                val p = ctx.getSharedPreferences("correcteur", android.content.Context.MODE_PRIVATE)
                if (p.getBoolean("prevenu", false)) info = null
                else { p.edit().putBoolean("prevenu", true).apply(); info = "Correction non disponible sur ce téléphone"; delay(6000); info = null }
            }
            is Correction.Echec -> { info = "Correction impossible : ${c.raison}"; delay(12000); info = null }
        }
    }

    Column((if (n.couleur == 0) Modifier.fillMaxSize().fondAppli() else Modifier.fillMaxSize().background(pinceauNote(n.couleur))).papier().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoutonRond({ ranger(); onBack() }) { Icone(R.drawable.ic_retour, "Retour", Encre, 26) }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.height(44.dp).clip(CircleShape).background(if (n.partage) Vert else Voile).border(1.dp, Trait, CircleShape)
                    .then(if (aMoi) Modifier.clickable { if (n.partage) n = n.copy(partage = false) else partager = true } else Modifier)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val c = if (n.partage) (if (Theme.clair) androidx.compose.ui.graphics.Color.White else Sombre) else Encre
                if (n.partage) Icone(R.drawable.ic_deux, null, c, 25) else Icone(R.drawable.ic_cadenas, null, c, 24)
                Spacer(Modifier.width(7.dp))
                Text(
                    if (!n.partage) "Privée" else if (aMoi) "Partagée" else "Partagée par ${Who.of(n.auteur)?.label ?: moi.autre.label}",
                    color = c, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                )
            }
            if (historique.isNotEmpty()) BoutonRond({ annuler() }) { Icone(R.drawable.ic_annuler, "Annuler la modification", Encre, 24) }
            BoutonRond({ n = n.copy(epingle = !n.epingle) }) {
                Icone(R.drawable.ic_epingle, if (n.epingle) "Désépingler" else "Épingler", if (n.epingle) Accent else Encre, 26)
            }
        }

        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(6.dp))
            Champ(n.titre, { n = n.copy(titre = it.replace("\n", " ")) }, "Titre", 27.sp, gras = true, modifier = Modifier.testTag("titre"))
            Spacer(Modifier.height(10.dp))
            if (n.liste) {
                // Deux façons d'utiliser la liste
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(Voile).border(1.dp, Trait, CircleShape).padding(4.dp)) {
                    listOf(false to "Cases à cocher", true to "Suivi d'achats").forEach { (v, t) ->
                        val fond by animateColorAsState(if (n.suivi == v) Jaune else Color.Transparent, label = "mode")
                        Box(Modifier.weight(1f).clip(CircleShape).background(fond).clickable { n = n.copy(suivi = v) }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text(t, color = if (n.suivi == v) Sombre else Encre, fontSize = 14.sp, fontWeight = if (n.suivi == v) FontWeight.Black else FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                val total = n.items.count { it.texte.isNotBlank() }; val faits = n.faits.count { it.texte.isNotBlank() }
                if (total > 0) Row(Modifier.padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Progression(n, Modifier.weight(1f))
                    Text("$faits/$total", color = Discret, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
                }
            }
            if (n.liste) ListeEditable(n, { n = it }, focusId, colis, { enregistrer() }) { focusId = it }
            else {
                val fr = remember { FocusRequester() }
                LaunchedEffect(focusId) { if (focusId == "texte") { delay(80); runCatching { fr.requestFocus() }; focusId = null } }
                var tv by remember { mutableStateOf(TextFieldValue(n.texte)) }
                // Texte changé ailleurs (synchro) : on garde le curseur à sa place
                val affiche = if (tv.text == n.texte) tv else TextFieldValue(n.texte, TextRange(tv.selection.end.coerceAtMost(n.texte.length)))
                // Le champ garde la hauteur de son texte : plus haut que l'écran, il ferait défiler le titre
                // à l'ouverture du clavier. C'est la zone autour qui est grande et réagit au toucher.
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 320.dp).testTag("zone")
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            tv = TextFieldValue(n.texte, TextRange(n.texte.length))
                            fr.requestFocus(); clavier?.show()
                        },
                ) {
                    BasicTextField(
                        affiche, { tv = it; if (it.text != n.texte) n = n.copy(texte = it.text) },
                        Modifier.fillMaxWidth().focusRequester(fr).testTag("texte"), keyboardOptions = Phrases, cursorBrush = SolidColor(Accent),
                        textStyle = TextStyle(color = Encre, fontSize = 18.sp, lineHeight = 27.sp, fontFamily = Corps),
                        decorationBox = { champ ->
                            Box {
                                if (affiche.text.isEmpty()) Text("Écris ici…", color = Encre.copy(alpha = 0.55f), fontSize = 18.sp, lineHeight = 27.sp)
                                champ()
                            }
                        },
                    )
                }
            }
            if (n.tags.isNotEmpty()) FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                n.tags.forEach { t ->
                    Text("#$t", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(Voile).clickable { etiquettes = true; couleurs = false }.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            if (base.majLe > 0) Text("Modifiée ${quand(base.majLe)}", color = Discret, fontSize = 13.sp, modifier = Modifier.padding(vertical = 16.dp))
        }

        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().shadow(12.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))
                .background(Fond2).border(1.dp, Trait, RoundedCornerShape(26.dp)),
        ) {
        val corr = corrige
        val surOriginal = n.texte == original
        if (info != null || (corr != null && !n.liste && (surOriginal || n.texte == corr))) Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                info ?: if (surOriginal) "Texte d'origine" else "Texte corrigé", color = if (info == null && !surOriginal) Vert else Doux,
                fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
            )
            if (info == null && corr != null) TextButton(onClick = { n = n.copy(texte = if (surOriginal) corr else original) }) {
                Text(if (surOriginal) "Remettre la correction" else "Voir l'original", fontWeight = FontWeight.Bold)
            }
        }
        AnimatedVisibility(couleurs) { Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) { Couleurs(n.couleur) { n = n.copy(couleur = it) } } }
        AnimatedVisibility(etiquettes) { PanneauTags(n.tags, tagsConnus) { n = n.copy(tags = it) } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceAround) {
            // En texte simple, les statuts seraient perdus
            if (!n.suivi) Outil(if (n.liste) "Texte" else "Liste", { Icone(if (n.liste) R.drawable.ic_texte else R.drawable.ic_coche, null, Encre, 26) }) {
                n = basculerListe(n)
            }
            Outil("Couleur", { Box(Modifier.padding(2.dp).size(22.dp).clip(CircleShape).background(teinte(n.couleur).vif).border(2.dp, Encre.copy(alpha = 0.35f), CircleShape)) }) { couleurs = !couleurs; etiquettes = false }
            Outil("Étiquettes", { Icone(R.drawable.ic_etiquette, null, if (etiquettes) Accent else Encre, 26) }) { etiquettes = !etiquettes; couleurs = false }
            Outil("Envoyer", { Icone(R.drawable.ic_envoyer, null, Encre, 26) }) {
                val t = n.versTexte()
                if (t.isBlank()) toast(ctx, "La note est vide")
                else ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Envoyer la note"))
            }
            if (aMoi) Outil("Supprimer", { Icone(R.drawable.ic_corbeille, null, Encre, 26) }) {
                ranger()
                enregistrer()
                val existait = existe
                jetee = true
                if (existait && !n.vide) onCorbeille(n) else { if (existait) onSupprimer(n); onBack() }
            }
        }
        }
    }

    if (partager) ConfirmerPartage(moi, { partager = false; n = n.copy(partage = true); enregistrer() }, { partager = false })
}

@Composable
private fun Outil(texte: String, icone: @Composable () -> Unit, onClick: () -> Unit) = Column(
    Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(horizontal = 9.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    icone()
    Text(texte, color = Doux, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun Champ(
    valeur: String, onChange: (String) -> Unit, indice: String, taille: TextUnit, modifier: Modifier = Modifier,
    gras: Boolean = false, barre: Boolean = false,
) = BasicTextField(
    valeur, onChange, modifier.fillMaxWidth(), keyboardOptions = Phrases, cursorBrush = SolidColor(Accent),
    textStyle = TextStyle(
        color = if (barre) Discret else Encre, fontSize = taille, lineHeight = taille * 1.35f, fontFamily = Corps,
        fontWeight = if (gras) FontWeight.Black else FontWeight.Normal,
        textDecoration = if (barre) TextDecoration.LineThrough else null,
    ),
    decorationBox = { champ ->
        Box {
            if (valeur.isEmpty() && indice.isNotEmpty()) Text(indice, color = Encre.copy(alpha = 0.55f), fontSize = taille, lineHeight = taille * 1.35f, fontWeight = if (gras) FontWeight.Black else FontWeight.Normal)
            champ()
        }
    },
)

@Composable
private fun ListeEditable(n: Note, onNote: (Note) -> Unit, focusId: String?, colis: List<Colis>?, onEnregistrer: () -> Unit, onFocus: (String?) -> Unit) {
    val focus = remember { mutableMapOf<String, FocusRequester>() }
    LaunchedEffect(focusId) {
        if (focusId != null) { delay(80); runCatching { focus[focusId]?.requestFocus() }; onFocus(null) }
    }
    val ctx = LocalContext.current
    var choixColis by remember { mutableStateOf<String?>(null) }
    var choixStatut by remember { mutableStateOf<String?>(null) }
    @Composable
    fun ligne(it: Item, poignee: @Composable () -> Unit = {}) = key(it.id) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            poignee()
            if (n.suivi) IconButton(onClick = { choixStatut = it.id }, modifier = Modifier.size(44.dp)) {
                Pastille(it.statut, 36, Modifier.semantics { contentDescription = "Statut de ${it.texte} : ${STATUTS[it.statut]}" })
            } else IconButton(
                onClick = { onNote(n.copy(items = n.items.map { x -> if (x.id == it.id) x.coche() else x })) },
                modifier = Modifier.size(44.dp),
            ) { Case(it.fait, 25, Modifier.semantics { contentDescription = (if (it.fait) "Décocher " else "Cocher ") + it.texte }) }
            Champ(
                it.texte,
                { s -> val (a, f) = saisirItem(n, it.id, s); onNote(a); if (f != null) onFocus(f) },
                "", 17.sp, Modifier.weight(1f).padding(start = if (n.suivi) 6.dp else 0.dp).focusRequester(focus.getOrPut(it.id) { FocusRequester() }).testTag("item"), barre = it.fait && !n.suivi,
            )
            IconButton(onClick = { onNote(n.copy(items = n.items.filter { x -> x.id != it.id })) }, modifier = Modifier.size(40.dp)) {
                Icone(R.drawable.ic_retirer, "Retirer ${it.texte}", Encre.copy(alpha = 0.6f), 23)
            }
        }
        if (n.suivi) colisDe(it, colis.orEmpty())?.let { c ->
            Row(
                Modifier.padding(start = 44.dp, bottom = 8.dp).clip(CircleShape).background(Voile).border(1.dp, Trait, CircleShape)
                    .clickable { Koalacolis.voir(ctx, c.id) }.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icone(R.drawable.ic_colis, null, Encre, 23)
                Spacer(Modifier.width(7.dp))
                Text("${c.transporteur} · ${c.libelle}", color = Encre, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val deplacer: (String, Double) -> Unit = { id, o -> onNote(n.copy(items = trier(n.items.map { x -> if (x.id == id) x.copy(ordre = o) else x }))) }
    @Composable
    fun ajouter() = Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { val (a, id) = ajouterItem(n); onNote(a); onFocus(id) }.padding(vertical = 11.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icone(R.drawable.ic_ajouter, null, Accent, 28)
        Spacer(Modifier.width(10.dp))
        Text("Ajouter un élément", color = Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
    if (n.suivi) (0..RECU).forEach { s ->
        val l = n.items.filter { it.statut == s }
        if (l.isNotEmpty() || s == 0) Column(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(20.dp)).background(Voile).border(1.dp, Trait, RoundedCornerShape(20.dp)).padding(horizontal = 6.dp, vertical = 8.dp),
        ) {
            TitreStatut(s, l.size)
            Reordonnable(l, deplacer) { it, p -> ligne(it, p) }
            if (s == 0) ajouter()
        }
    } else {
        val groupes = remember(n.aFaire) { groupesRayon(n.aFaire) }
        if (groupes != null) groupes.forEach { (r, l) ->
            Text(RAYONS[r], color = Doux, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp, top = 12.dp, bottom = 2.dp))
            Reordonnable(l, deplacer) { it, p -> ligne(it, p) }
        } else {
            if (rangeable(n.aFaire)) Row(
                Modifier.padding(start = 4.dp, bottom = 6.dp).clip(CircleShape).background(Voile).border(1.dp, Trait, CircleShape)
                    .clickable { onNote(rangerParRayon(n)) }.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text("Ranger par rayon", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            Reordonnable(n.aFaire, deplacer) { it, p -> ligne(it, p) }
        }
        ajouter()
    }
    if (!n.suivi && n.faits.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Cochés (${n.faits.size})", color = Discret, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { onNote(n.copy(items = n.items.map { if (it.fait) it.avecStatut(0) else it })) }) { Text("Tout décocher", fontSize = 13.sp) }
            TextButton(onClick = { onNote(n.copy(items = n.aFaire)) }) { Text("Retirer", fontSize = 13.sp) }
        }
        Reordonnable(n.faits, deplacer) { it, p -> ligne(it, p) }
    }
    n.items.firstOrNull { it.id == choixStatut }?.let { i ->
        DialogueStatut(i, { s -> onNote(n.copy(items = n.items.map { if (it.id == i.id) it.avecStatut(s) else it })) }, { choixStatut = null },
            lie = colisDe(i, colis.orEmpty()),
            onColis = {
                choixStatut = null
                if (colis == null) toast(ctx, "Installe ou mets à jour Koalacolis (1.22.0 minimum)") else choixColis = i.id
            },
            onDelier = { onNote(n.copy(items = n.items.map { if (it.id == i.id) it.copy(colis = DELIE) else it })) },
        )
    }
    n.items.firstOrNull { it.id == choixColis }?.let { i ->
        DialogueColis(
            colis.orEmpty().filter { !it.archive },
            onChoix = { c -> onNote(appliquerColis(n.copy(items = n.items.map { if (it.id == i.id) it.copy(colis = c.id) else it }), colis.orEmpty())) },
            onNouveau = {
                // Le colis créé dans Koalacolis se reliera tout seul à cet élément
                onNote(n.copy(items = n.items.map { if (it.id == i.id) it.copy(colis = "") else it }))
                onEnregistrer(); Koalacolis.ajouter(ctx, i)
            },
            onFermer = { choixColis = null },
        )
    }
}

/** Éléments que l'on réordonne en tirant leur poignée. Seul l'élément déplacé change (son rang), pour la synchro. */
@Composable
private fun Reordonnable(items: List<Item>, onOrdre: (String, Double) -> Unit, ligne: @Composable (Item, @Composable () -> Unit) -> Unit) {
    val actuel by rememberUpdatedState(items)
    val surOrdre by rememberUpdatedState(onOrdre)
    val ordre = remember { mutableStateListOf<String>() }
    var tire by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val hauteurs = remember { mutableStateMapOf<String, Int>() }
    val haptique = LocalHapticFeedback.current
    fun finir() {
        val id = tire ?: return
        val l = ordre.mapNotNull { x -> actuel.firstOrNull { it.id == x } }
        val change = ordre.toList() != actuel.map { it.id }
        tire = null; dy = 0f
        if (change) nouvelOrdre(l, l.indexOfFirst { it.id == id })?.let { surOrdre(id, it) }
    }
    val affiche = if (tire == null) items.map { it.id } else ordre.toList()
    affiche.forEach { id ->
        val item = items.firstOrNull { it.id == id } ?: return@forEach
        key(id) {
            val actif = tire == id
            Box(
                Modifier.zIndex(if (actif) 1f else 0f).onSizeChanged { hauteurs[id] = it.height }
                    .graphicsLayer { translationY = if (actif) dy else 0f; if (actif) { scaleX = 1.02f; scaleY = 1.02f } }
                    .then(if (actif) Modifier.shadow(10.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Fond3) else Modifier),
            ) {
                ligne(item) {
                    Poignee(Modifier.pointerInput(id) {
                        detectDragGestures(
                            onDragStart = {
                                ordre.clear(); ordre.addAll(actuel.map { it.id }); tire = id; dy = 0f
                                haptique.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { finir() }, onDragCancel = { finir() },
                        ) { change, d ->
                            change.consume()
                            dy += d.y
                            var i = ordre.indexOf(id)
                            while (i in 0 until ordre.lastIndex && dy > (hauteurs[ordre[i + 1]] ?: 1) / 2f) {
                                dy -= hauteurs[ordre[i + 1]] ?: 0; ordre.add(i + 1, ordre.removeAt(i)); i++
                            }
                            while (i > 0 && dy < -(hauteurs[ordre[i - 1]] ?: 1) / 2f) {
                                dy += hauteurs[ordre[i - 1]] ?: 0; ordre.add(i - 1, ordre.removeAt(i)); i--
                            }
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun Poignee(modifier: Modifier) = Box(
    modifier.size(width = 24.dp, height = 44.dp).semantics { contentDescription = "Déplacer" }, contentAlignment = Alignment.Center,
) {
    val c = Encre.copy(alpha = 0.42f)
    Canvas(Modifier.size(width = 9.dp, height = 15.dp)) {
        val r = 1.7.dp.toPx()
        for (x in 0..1) for (y in 0..2) drawCircle(c, r, Offset(r + (size.width - 2 * r) * x, r + (size.height - 2 * r) * y / 2f))
    }
}

@Composable
private fun TitreStatut(s: Int, nb: Int) = Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(STATUTS[s], color = couleurStatut(s), fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f))
    Text("$nb", color = Discret, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

@Composable
private fun DialogueStatut(i: Item, onChoix: (Int) -> Unit, onFermer: () -> Unit, lie: Colis?, onColis: () -> Unit, onDelier: () -> Unit) = Feuille(i.texte.ifBlank { "Statut" }, onFermer) { fermer ->
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        STATUTS.forEachIndexed { s, t ->
            val choisi = s == i.statut
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (choisi) couleurStatut(s).copy(alpha = 0.18f) else Color.Transparent)
                    .border(1.5.dp, if (choisi) couleurStatut(s) else Trait, RoundedCornerShape(18.dp))
                    .clickable { onChoix(s); fermer(onFermer) }.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pastille(s, 44)
                Spacer(Modifier.width(14.dp))
                Text(t, color = Encre, fontSize = 17.sp, fontWeight = if (choisi) FontWeight.Black else FontWeight.SemiBold)
            }
        }
        LigneColis(if (lie == null) "Suivre un colis" else "Retirer le lien avec le colis", lie?.titre) { if (lie == null) fermer(onColis) else { onDelier(); fermer(onFermer) } }
    }
}

@Composable
private fun PanneauTags(tags: List<String>, connus: List<String>, onTags: (List<String>) -> Unit) {
    var saisie by remember { mutableStateOf("") }
    fun ajouter() {
        val t = nettoyerTag(saisie)
        // Réutilise l'étiquette existante, même écrite avec d'autres majuscules ou accents
        val choisi = (tags + connus).firstOrNull { normal(it) == normal(t) } ?: t
        if (t.isNotEmpty() && choisi !in tags) onTags(tags + choisi)
        saisie = ""
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val toutes = (tags + connus).distinct()
        if (toutes.isNotEmpty()) LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            items(toutes) { t -> Choix("#$t", t in tags) { onTags(if (t in tags) tags - t else tags + t) } }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(CircleShape).background(Fond3).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                saisie, { saisie = it }, Modifier.weight(1f).testTag("etiquette"), singleLine = true,
                textStyle = TextStyle(color = Encre, fontSize = 16.sp, fontFamily = Corps), cursorBrush = SolidColor(Accent),
                keyboardActions = KeyboardActions(onDone = { ajouter() }), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                decorationBox = { champ -> Box { if (saisie.isEmpty()) Text("Nouvelle étiquette", color = Doux, fontSize = 16.sp); champ() } },
            )
            IconButton(onClick = { ajouter() }) { Icone(R.drawable.ic_ajouter, "Ajouter l'étiquette", Accent, 28) }
        }
    }
}

@Composable
private fun LigneColis(texte: String, detail: String?, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icone(R.drawable.ic_colis, null, Accent, 30)
    Spacer(Modifier.width(14.dp))
    Column {
        Text(texte, color = Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (detail != null) Text(detail, color = Doux, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DialogueColis(colis: List<Colis>, onChoix: (Colis) -> Unit, onNouveau: () -> Unit, onFermer: () -> Unit) = Feuille("Quel colis ?", onFermer) { fermer ->
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LigneColis("Nouveau colis", "Saisir le numéro dans Koalacolis") { onNouveau(); fermer(onFermer) }
        colis.forEach { c ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.5.dp, Trait, RoundedCornerShape(18.dp)).clickable { onChoix(c); fermer(onFermer) }.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pastille(c.etape, 44)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(c.titre, color = Encre, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${c.transporteur} · ${c.libelle}", color = Doux, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
