package com.koala.koalanotes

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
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
    onModifier: (Note, Note) -> Unit, onCorbeille: (Note) -> Unit,
    onReglages: () -> Unit, onRelancer: () -> Unit,
    annuler: (() -> Unit)? = null,
) {
    var actions by remember { mutableStateOf<String?>(null) }
    val l = remember(state.notes, filtre, recherche) { visibles(state.notes, filtre, recherche) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(22)
            Spacer(Modifier.weight(1f))
            if (state.pending) Text("À envoyer…", color = Doux, fontSize = 12.sp)
            IconButton(onClick = onReglages) { Icon(Icons.Filled.Settings, "Réglages", tint = Encre) }
        }
        UpdateBanner(upd)
        state.error?.let {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Fond2).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(it, color = Rouge, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                TextButton(onClick = onRelancer) { Text("Réessayer", fontWeight = FontWeight.Bold) }
            }
        }
        // Recherche
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(48.dp).clip(RoundedCornerShape(50))
                .background(Fond2).border(1.dp, Fond3, RoundedCornerShape(50)).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, Modifier.size(20.dp), tint = Doux)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                recherche, onRecherche, Modifier.weight(1f), singleLine = true,
                textStyle = TextStyle(color = Encre, fontSize = 16.sp), cursorBrush = SolidColor(Accent),
                decorationBox = { champ ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (recherche.isEmpty()) Text("Rechercher dans mes notes", color = Doux, fontSize = 16.sp)
                        champ()
                    }
                },
            )
            if (recherche.isNotEmpty()) IconButton(onClick = { onRecherche("") }) { Icon(Icons.Filled.Close, "Effacer la recherche", tint = Doux) }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                Text(
                    when {
                        !state.loaded -> "Chargement…"
                        recherche.isNotBlank() -> "Aucune note ne contient « $recherche »."
                        filtre != Filtre.Toutes -> "Aucune note ici."
                        else -> "Aucune note pour l'instant.\nTouche « Note » ou « Liste » pour commencer."
                    },
                    color = Doux, fontSize = 15.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
            } else LazyVerticalStaggeredGrid(
                StaggeredGridCells.Adaptive(160.dp), Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalItemSpacing = 8.dp,
            ) {
                items(l, key = { it.id }) { n ->
                    CarteNote(n, state.aMoi(n), moi, { onOuvrir(n) }, { actions = n.id })
                }
            }
            if (annuler != null) Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(14.dp))
                    .background(Fond3).padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Note mise à la corbeille", color = Encre, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = annuler) { Text("Annuler", fontWeight = FontWeight.Bold) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GrosBouton("Liste", R.drawable.ic_coche, false, Modifier.weight(1f)) { onNouvelle(true) }
            Box(
                Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Fond3).clickable { onVocal() },
                contentAlignment = Alignment.Center,
            ) { Icone(R.drawable.ic_micro, "Note vocale", Encre, 24) }
            GrosBouton("Note", R.drawable.ic_texte, true, Modifier.weight(1f)) { onNouvelle(false) }
        }
    }
    state.notes.firstOrNull { it.id == actions }?.let { n ->
        ActionsNote(n, state.aMoi(n), moi, { onModifier(n, it) }, { actions = null; onCorbeille(n) }, { actions = null })
    }
}

@Composable
private fun GrosBouton(texte: String, icone: Int, principal: Boolean, modifier: Modifier, onClick: () -> Unit) = Row(
    modifier.height(54.dp).clip(RoundedCornerShape(18.dp)).background(if (principal) Jaune else Fond3).clickable { onClick() },
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
) {
    val c = if (principal) Sombre else Encre
    Icone(icone, null, c, 22)
    Spacer(Modifier.width(10.dp))
    Text(texte, color = c, fontWeight = FontWeight.Black, fontSize = 17.sp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CarteNote(n: Note, aMoi: Boolean, moi: Who, onClick: () -> Unit, onLong: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(fondNote(n.couleur))
        .border(1.dp, if (n.couleur == 0) Fond3 else fondNote(n.couleur), RoundedCornerShape(16.dp))
        .combinedClickable(onLongClick = onLong, onLongClickLabel = "Actions", onClick = onClick).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(5.dp),
) {
    if (n.titre.isNotBlank() || n.epingle) Row {
        Text(n.titre, color = Encre, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (n.epingle) Icone(R.drawable.ic_epingle, "Épinglée", Accent, 18)
    }
    if (n.liste) {
        n.aFaire.filter { it.texte.isNotBlank() }.take(7).forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (n.suivi) Box(Modifier.padding(horizontal = 2.dp).size(11.dp).clip(CircleShape).background(couleurStatut(it.statut)))
                else Icone(R.drawable.ic_case, null, Doux, 15)
                Spacer(Modifier.width(6.dp))
                Text(it.texte, color = Encre, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val reste = (n.aFaire.count { it.texte.isNotBlank() } - 7).coerceAtLeast(0)
        val infos = if (n.suivi) (1..RECU).mapNotNull { s ->
            n.items.count { it.statut == s && it.texte.isNotBlank() }.takeIf { it > 0 }?.let { "$it ${listOf("", "commandé", "expédié", "reçu")[s]}" + if (it > 1) "s" else "" }
        } else listOfNotNull(
            if (reste > 0) "+ $reste à faire" else null,
            n.faits.size.takeIf { it > 0 }?.let { "$it coché" + if (it > 1) "s" else "" },
        )
        if (infos.isNotEmpty()) Text(infos.joinToString(" · "), color = Doux, fontSize = 12.sp, lineHeight = 16.sp)
    } else if (n.texte.isNotBlank()) Text(n.texte.trim(), color = Encre, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 9, overflow = TextOverflow.Ellipsis)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (n.partage) Icone(R.drawable.ic_deux, "Partagée", Vert, 15)
        else Icon(Icons.Filled.Lock, "Privée", Modifier.size(13.dp), tint = Doux)
        Spacer(Modifier.width(6.dp))
        Text(
            listOfNotNull(if (!aMoi) "par ${Who.of(n.auteur)?.label ?: moi.autre.label}" else null, n.tags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" })
                .joinToString(" · "),
            color = Doux, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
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
    AlertDialog(
        onDismissRequest = onFermer, containerColor = Fond2,
        title = { Text(n.titre.ifBlank { "Note" }, color = Encre, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Couleurs(n.couleur) { onModifier(n.copy(couleur = it)) }
                Spacer(Modifier.height(8.dp))
                LigneAction(if (n.epingle) "Désépingler" else "Épingler en haut", res = R.drawable.ic_epingle) { onModifier(n.copy(epingle = !n.epingle)); onFermer() }
                if (aMoi) {
                    if (n.partage) LigneAction("Rendre privée", Icons.Filled.Lock) { onModifier(n.copy(partage = false)); onFermer() }
                    else LigneAction("Partager avec ${moi.autre.label}", res = R.drawable.ic_deux) { confirmer = true }
                    LigneAction("Mettre à la corbeille", Icons.Filled.Delete) { onCorbeille() }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFermer) { Text("Fermer") } },
    )
}

@Composable
private fun LigneAction(texte: String, icone: ImageVector? = null, res: Int? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 13.dp, horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (icone != null) Icon(icone, null, Modifier.size(22.dp), tint = Encre) else if (res != null) Icone(res, null, Encre, 22)
    Spacer(Modifier.width(14.dp))
    Text(texte, color = Encre, fontSize = 16.sp)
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
            Modifier.size(34.dp).clip(CircleShape).clickable(onClickLabel = t.nom) { onChoix(i) }
                .border(2.dp, if (i == choisie) Encre else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                .padding(5.dp).clip(CircleShape).background(t.vif),
        )
    }
}
