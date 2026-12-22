package com.koala.koalanotes

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    state: NotesState, moi: Who, upd: UpdateState,
    filtre: Filtre, onFiltre: (Filtre) -> Unit,
    recherche: String, onRecherche: (String) -> Unit,
    onOuvrir: (Note) -> Unit, onNouvelle: (Boolean) -> Unit, onVocal: () -> Unit,
    onPhoto: (camera: Boolean) -> Unit,
    onModifier: (Note, Note) -> Unit, onCorbeille: (Note) -> Unit,
    onReglages: () -> Unit, onRelancer: () -> Unit,
    annuler: (() -> Unit)? = null, grille: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
) {
    var actions by remember { mutableStateOf<String?>(null) }
    var photo by remember { mutableStateOf(false) }
    val l = remember(state.notes, filtre, recherche) { visibles(state.notes, filtre, recherche) }
    var actif by remember { mutableStateOf(false) }
    // L'accueil ne se cale au-dessus du clavier que pendant une recherche : au retour d'une note,
    // le clavier finit de se fermer par-dessus un écran déjà en place
    val marges = if (actif) WindowInsets.safeDrawing else WindowInsets.systemBars.union(WindowInsets.displayCutout)
    Column(Modifier.fillMaxSize().fondAppli().windowInsetsPadding(marges)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(52.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Marque(24)
                val nb = state.actives.size
                Text(
                    if (state.pending) "Envoi en attente…" else if (nb == 0) "Bonjour ${moi.label}" else "$nb note" + if (nb > 1) "s" else "",
                    color = Doux, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            BoutonRond(onReglages) { Icone(R.drawable.ic_reglages, "Réglages", Encre, 27) }
        }
        UpdateBanner(upd)
        state.error?.let {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(Fond2)
                    .border(1.dp, Rouge.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(it, color = Rouge, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                TextButton(onClick = onRelancer) { Text("Réessayer", fontWeight = FontWeight.Bold) }
            }
        }
        // Recherche
        val contour by animateColorAsState(if (actif) Bleu else Trait, label = "recherche")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(50.dp).clip(CircleShape)
                .background(if (Theme.clair) Fond2 else Voile).border(if (actif) 2.dp else 1.dp, contour, CircleShape).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(R.drawable.ic_chercher, null, if (actif) Bleu else Encre, 24)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                recherche, onRecherche, Modifier.weight(1f).onFocusChanged { actif = it.isFocused }, singleLine = true,
                textStyle = TextStyle(color = Encre, fontSize = 16.sp, fontFamily = Corps, fontWeight = FontWeight.SemiBold), cursorBrush = SolidColor(Accent),
                decorationBox = { champ ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (recherche.isEmpty()) Text("Rechercher dans mes notes", color = Doux, fontSize = 16.sp)
                        champ()
                    }
                },
            )
            if (recherche.isNotEmpty()) IconButton(onClick = { onRecherche("") }) { Icone(R.drawable.ic_retirer, "Effacer la recherche", Encre, 28) }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Choix("Toutes", filtre == Filtre.Toutes) { onFiltre(Filtre.Toutes) } }
            item { Choix("Privées", filtre == Filtre.Privees) { onFiltre(if (filtre == Filtre.Privees) Filtre.Toutes else Filtre.Privees) } }
            item { Choix("Partagées", filtre == Filtre.Partagees, icone = R.drawable.ic_deux) { onFiltre(if (filtre == Filtre.Partagees) Filtre.Toutes else Filtre.Partagees) } }
            items(state.tags) { t ->
                val f = Filtre.Tag(t)
                Choix("#$t", filtre == f) { onFiltre(if (filtre == f) Filtre.Toutes else f) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (l.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(start = 32.dp, end = 32.dp, bottom = 90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (state.loaded) { Image(painterResource(R.drawable.logo), null, Modifier.size(132.dp)); Spacer(Modifier.height(20.dp)) }
                    val (titre, texte) = when {
                        !state.loaded -> "Chargement…" to ""
                        recherche.isNotBlank() -> "Rien trouvé" to "Aucune note ne contient « $recherche »."
                        filtre != Filtre.Toutes -> "Rien ici" to "Aucune note ne correspond à ce filtre."
                        else -> "Ta première note t'attend" to "Écris, dicte ou fais une liste avec les boutons du bas."
                    }
                    Text(titre, color = Encre, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    if (texte.isNotEmpty()) Text(texte, color = Doux, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                }
            } else {
                val epinglees = l.filter { it.epingle }; val autres = l.filter { !it.epingle }
                LazyVerticalStaggeredGrid(
                    StaggeredGridCells.Adaptive(160.dp), Modifier.fillMaxSize(), state = grille,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalItemSpacing = 10.dp,
                ) {
                    val titres = epinglees.isNotEmpty() && autres.isNotEmpty()
                    if (titres) item(key = "t1", span = StaggeredGridItemSpan.FullLine) { TitreRang("Épinglées") }
                    items(epinglees, key = { it.id }, span = { if (epinglees.size == 1) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane }) { n -> CarteNote(n, state.aMoi(n), moi, Modifier.animateItem(), { onOuvrir(n) }, { actions = n.id }) }
                    if (titres) item(key = "t2", span = StaggeredGridItemSpan.FullLine) { TitreRang("Notes") }
                    items(autres, key = { it.id }) { n -> CarteNote(n, state.aMoi(n), moi, Modifier.animateItem(), { onOuvrir(n) }, { actions = n.id }) }
                }
            }
            // Les notes s'effacent doucement sous les boutons
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(Fond.copy(alpha = 0f), Fond))))
            Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 10.dp).testTag("boutons")) {
                if (annuler != null) Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(20.dp)).background(Fond3).padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Note mise à la corbeille", color = Encre, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = annuler) { Text("Annuler", fontWeight = FontWeight.Bold) }
                }
                Row(
                    Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Fond2)
                        .border(1.dp, Trait, RoundedCornerShape(28.dp)).padding(7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    GrosBouton("Liste", R.drawable.ic_coche, false, Modifier.weight(1f)) { onNouvelle(true) }
                    GrosBouton(null, R.drawable.ic_micro, false, Modifier.width(58.dp), "Note vocale") { onVocal() }
                    GrosBouton(null, R.drawable.ic_photo, false, Modifier.width(58.dp), "Lire une photo") { photo = true }
                    GrosBouton("Note", R.drawable.ic_texte, true, Modifier.weight(1f)) { onNouvelle(false) }
                }
            }
        }
    }
    if (photo) Feuille("Lire le texte d'un papier", { photo = false }) { fermer ->
        Text("La lecture se fait sur le téléphone, rien n'est envoyé.", color = Doux, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        LigneAction("Prendre une photo", res = R.drawable.ic_photo) { fermer { photo = false; onPhoto(true) } }
        LigneAction("Choisir une image", res = R.drawable.ic_ajouter) { fermer { photo = false; onPhoto(false) } }
    }
    state.notes.firstOrNull { it.id == actions }?.let { n ->
        ActionsNote(n, state.aMoi(n), moi, { onModifier(n, it) }, { actions = null; onCorbeille(n) }, { actions = null })
    }
}

@Composable
private fun TitreRang(t: String) = Text(t, color = Doux, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 2.dp))

@Composable
private fun GrosBouton(texte: String?, icone: Int, principal: Boolean, modifier: Modifier, description: String? = null, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier.rebond(source).height(52.dp).clip(RoundedCornerShape(21.dp))
            .background(if (principal) Brush.verticalGradient(listOf(Color(0xFFFFD84D), Color(0xFFFFBB00))) else SolidColor(Fond3))
            .clickable(source, LocalIndication.current) { onClick() },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val c = if (principal) Sombre else Encre
        Icone(icone, description, c, 27)
        if (texte != null) { Spacer(Modifier.width(7.dp)); Text(texte, color = c, fontWeight = FontWeight.Black, fontSize = 17.sp) }
    }
}

private val Pli = 22.dp
private val Page = FormePage(20.dp, Pli)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CarteNote(n: Note, aMoi: Boolean, moi: Who, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(
        modifier.fillMaxWidth().rebond(source).clip(Page).background(pinceauNote(n.couleur))
            .coinCorne(teinte(n.couleur).vif, Pli).border(1.dp, Trait, Page)
            .combinedClickable(source, LocalIndication.current, onLongClick = onLong, onLongClickLabel = "Actions", onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (n.titre.isNotBlank() || n.epingle) Row {
            Text(n.titre, color = Encre, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (n.epingle) Icone(R.drawable.ic_epingle, "Épinglée", Accent, 26)
        }
        if (n.liste) {
            n.aFaire.filter { it.texte.isNotBlank() }.take(7).forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (n.suivi) Pastille(it.statut, 28) else Case(false, 16)
                    Spacer(Modifier.width(8.dp))
                    Text(it.texte, color = Encre, fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            val total = n.items.count { it.texte.isNotBlank() }; val reste = n.aFaire.count { it.texte.isNotBlank() } - 7
            if (reste > 0) Text("+ $reste autre" + if (reste > 1) "s" else "", color = Discret, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (total > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Progression(n, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text("${total - n.aFaire.count { it.texte.isNotBlank() }}/$total", color = Discret, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        } else if (n.texte.isNotBlank()) Text(n.texte.trim(), color = Encre, fontSize = 15.sp, lineHeight = 21.sp, maxLines = 9, overflow = TextOverflow.Ellipsis)
        if (n.tags.isNotEmpty()) Text(n.tags.joinToString("  ") { "#$it" }, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
            if (n.partage) Icone(R.drawable.ic_deux, "Partagée", Vert, 23)
            else Icone(R.drawable.ic_cadenas, "Privée", Encre, 21)
            Spacer(Modifier.width(6.dp))
            Text(
                listOfNotNull(if (!aMoi) Who.of(n.auteur)?.label ?: moi.autre.label else null, if (n.majLe > 0) quandCourt(n.majLe) else null).joinToString(" · "),
                color = Discret, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Menu de l'appui long. */
@Composable
private fun ActionsNote(n: Note, aMoi: Boolean, moi: Who, onModifier: (Note) -> Unit, onCorbeille: () -> Unit, onFermer: () -> Unit) {
    var confirmer by remember { mutableStateOf(false) }
    if (confirmer) {
        ConfirmerPartage(moi, { onModifier(n.copy(partage = true)); onFermer() }, { confirmer = false })
        return
    }
    Feuille(n.titre.ifBlank { "Note" }, onFermer) { fermer ->
        Couleurs(n.couleur) { onModifier(n.copy(couleur = it)) }
        Spacer(Modifier.height(12.dp))
        LigneAction(if (n.epingle) "Désépingler" else "Épingler en haut", res = R.drawable.ic_epingle) { onModifier(n.copy(epingle = !n.epingle)); fermer(onFermer) }
        if (aMoi) {
            if (n.partage) LigneAction("Rendre privée", res = R.drawable.ic_cadenas) { onModifier(n.copy(partage = false)); fermer(onFermer) }
            else LigneAction("Partager avec ${moi.autre.label}", res = R.drawable.ic_deux) { fermer { confirmer = true } }
            LigneAction("Mettre à la corbeille", res = R.drawable.ic_corbeille, couleur = Rouge) { fermer(onCorbeille) }
        }
    }
}

@Composable
private fun LigneAction(texte: String, res: Int, couleur: Color = Encre, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onClick() }.padding(vertical = 9.dp, horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(if (couleur == Encre) Fond3 else couleur.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icone(res, null, couleur, 27)
    }
    Spacer(Modifier.width(14.dp))
    Text(texte, color = couleur, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun ConfirmerPartage(moi: Who, onOk: () -> Unit, onNon: () -> Unit) = Confirmer(
    "Partager avec ${moi.autre.label} ?", "${moi.autre.label} pourra lire et modifier cette note. Tu pourras la rendre privée plus tard.",
    "Partager", onOk, onNon,
)

@Composable
fun Couleurs(choisie: Int, onChoix: (Int) -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    TEINTES.forEachIndexed { i, t ->
        Box(
            Modifier.size(37.dp).clip(CircleShape).clickable(onClickLabel = t.nom) { onChoix(i) }
                .border(2.5.dp, if (i == choisie) Encre else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                .padding(5.dp).clip(CircleShape).background(t.vif),
        )
    }
}
