package com.koala.koalanotes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ce que l'assistant a compris, à valider avant de créer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApercuScreen(cmd: Commande, cible: Note?, moi: Who, onCreer: () -> Unit, onSimple: () -> Unit, onAnnuler: () -> Unit) {
    BackHandler { onAnnuler() }
    val ajout = cmd.type == Commande.Type.AJOUT && cible != null
    val etiquette = when {
        ajout -> "Ajout à la liste"
        cmd.type == Commande.Type.NOTE -> "Nouvelle note"
        else -> "Nouvelle liste"
    }
    val titre = when {
        cible != null && ajout -> cible.titre
        cmd.type == Commande.Type.AJOUT -> majuscule(cmd.cible)
        else -> cmd.titre
    }
    val couleur = cmd.couleur ?: if (cible != null && ajout) cible.couleur else 0
    Column(Modifier.fillMaxSize().fondAppli().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text("J'ai compris", color = Encre, fontFamily = Titres, fontWeight = FontWeight.Black, fontSize = 26.sp)
        Text(if (cmd.ia) "Compris par l'IA du téléphone : vérifie avant de valider." else "Vérifie avant de valider.", color = Doux, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(pinceauNote(couleur))
                    .border(1.dp, Trait, RoundedCornerShape(24.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(etiquette.uppercase(), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                if (titre.isNotBlank()) Text(titre, color = Encre, fontSize = 24.sp, fontWeight = FontWeight.Black)
                if (cmd.type == Commande.Type.NOTE) {
                    if (cmd.texte.isNotBlank()) Text(cmd.texte, color = Encre, fontSize = 17.sp, lineHeight = 25.sp)
                } else {
                    if (cmd.items.isEmpty()) Text("Aucun élément pour l'instant", color = Discret, fontSize = 15.sp)
                    cmd.items.forEach {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Case(false, 20); Spacer(Modifier.width(12.dp)); Text(it, color = Encre, fontSize = 17.sp)
                        }
                    }
                    if (cible != null && ajout) {
                        val n = cible.aFaire.count { it.texte.isNotBlank() }
                        if (n > 0) Text("+ $n déjà dans la liste", color = Discret, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (cmd.couleur != null || cmd.partage || cmd.epingle) FlowRow(
                    Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (cmd.couleur != null) Marqueur {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(teinte(couleur).vif)); Spacer(Modifier.width(7.dp))
                        Text(teinte(couleur).nom, color = Encre, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    if (cmd.partage) Marqueur {
                        Icone(R.drawable.ic_deux, null, Encre, 20); Spacer(Modifier.width(7.dp))
                        Text("Partagée avec ${moi.autre.label}", color = Encre, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    if (cmd.epingle) Marqueur {
                        Icone(R.drawable.ic_epingle, null, Encre, 20); Spacer(Modifier.width(7.dp))
                        Text("Épinglée", color = Encre, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (cmd.type == Commande.Type.AJOUT && !ajout) Text(
                "Aucune liste « $titre » trouvée : elle sera créée.", color = Doux, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp, start = 4.dp),
            )
        }
        Button(onClick = onCreer, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(54.dp), shape = RoundedCornerShape(20.dp)) {
            Text(if (ajout) "Ajouter" else "Créer", fontWeight = FontWeight.Black, fontSize = 17.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onSimple) { Text("Garder en note simple", fontWeight = FontWeight.Bold) }
            TextButton(onClick = onAnnuler) { Text("Annuler", color = Doux) }
        }
    }
}

@Composable
private fun Marqueur(contenu: @Composable RowScope.() -> Unit) = Row(
    Modifier.clip(CircleShape).background(Voile).border(1.dp, Trait, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically, content = contenu,
)

/** Pendant que l'IA lit la dictée. */
@Composable
fun ReflexionVue(texte: String = "Je réfléchis…") = Column(
    Modifier.fillMaxSize().fondAppli().safeDrawingPadding(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
) {
    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.logo), null, Modifier.size(120.dp))
    Spacer(Modifier.height(20.dp))
    androidx.compose.material3.CircularProgressIndicator(color = Jaune, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
    Text(texte, color = Encre, fontSize = 19.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp))
}
