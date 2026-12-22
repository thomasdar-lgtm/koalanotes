package com.koala.koalanotes

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Texte ou lien reçu d'une autre appli. */
data class Partage(val titre: String, val texte: String, val photo: Boolean = false)

fun lirePartage(i: Intent?): Partage? {
    if (i?.action != Intent.ACTION_SEND || i.type?.startsWith("text/") != true) return null
    val t = (i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: "").trim()
    val s = (i.getStringExtra(Intent.EXTRA_SUBJECT) ?: "").trim().replace(Regex("\\s+"), " ").take(100)
    if (t.isEmpty() && s.isEmpty()) return null
    // Certaines applis répètent le titre au début du texte
    return Partage(s, if (s.isNotEmpty() && t.startsWith(s)) t.removePrefix(s).trim() else t)
}

/** Ajoute un texte reçu à une note : une ligne = un élément pour une liste, à la suite du texte sinon. */
fun ajouterTexte(n: Note, p: Partage): Note {
    val contenu = listOf(p.titre, p.texte).filter { it.isNotBlank() }
    return if (n.liste) {
        val lignes = (if (p.texte.isBlank()) listOf(p.titre) else p.texte.lines())
            .map { it.trim().removePrefix("- ").removePrefix("• ").removePrefix("* ").trim() }.filter { it.isNotEmpty() }
        lignes.fold(n.copy(items = n.items.filter { it.texte.isNotBlank() })) { a, l -> ajouterItem(a, l).first }
    } else n.copy(texte = (listOf(n.texte.trimEnd()).filter { it.isNotEmpty() } + contenu.joinToString("\n")).joinToString("\n\n"))
}

@Composable
fun EnvoiScreen(p: Partage, notes: List<Note>, onNouvelle: () -> Unit, onAjouter: (Note) -> Unit, onAnnuler: () -> Unit) {
    BackHandler { onAnnuler() }
    var recherche by remember { mutableStateOf("") }
    val l = remember(notes, recherche) { visibles(notes, Filtre.Toutes, recherche).take(40) }
    Column(Modifier.fillMaxSize().fondAppli().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text(if (p.photo) "Texte lu sur la photo" else "Envoyer vers Koalanotes", color = Encre, fontFamily = Titres, fontWeight = FontWeight.Black, fontSize = 24.sp)
        Column(
            Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Fond2).border(1.dp, Trait, RoundedCornerShape(20.dp)).padding(16.dp),
        ) {
            if (p.titre.isNotBlank()) Text(p.titre, color = Encre, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (p.texte.isNotBlank()) Text(p.texte, color = Doux, fontSize = 15.sp, lineHeight = 21.sp, maxLines = if (p.photo) 8 else 4, overflow = TextOverflow.Ellipsis)
        }
        Button(onClick = onNouvelle, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(54.dp), shape = RoundedCornerShape(20.dp)) {
            Icone(R.drawable.ic_texte, null, Sombre, 24); Spacer(Modifier.width(9.dp))
            Text("Nouvelle note", fontWeight = FontWeight.Black, fontSize = 17.sp)
        }
        Text("Ou ajouter à une note :", color = Doux, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp))
        Row(
            Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Voile).border(1.dp, Trait, CircleShape).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(R.drawable.ic_chercher, null, Encre, 21); Spacer(Modifier.width(10.dp))
            BasicTextField(
                recherche, { recherche = it }, Modifier.weight(1f), singleLine = true,
                textStyle = TextStyle(color = Encre, fontSize = 16.sp, fontFamily = Corps), cursorBrush = SolidColor(Accent),
                decorationBox = { c -> Box { if (recherche.isEmpty()) Text("Chercher une note", color = Doux, fontSize = 16.sp); c() } },
            )
        }
        LazyColumn(Modifier.weight(1f).padding(top = 8.dp), contentPadding = PaddingValues(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(l, key = { it.id }) { n ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pinceauNote(n.couleur)).border(1.dp, Trait, RoundedCornerShape(16.dp))
                        .clickable { onAjouter(n) }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icone(if (n.liste) R.drawable.ic_coche else R.drawable.ic_texte, null, Encre, 24); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(n.titre.ifBlank { n.copy(titre = "").versTexte().lineSequence().firstOrNull().orEmpty().ifBlank { "Note" } }, color = Encre, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (n.liste) "Liste · une ligne = un élément" else "À la suite du texte", color = Discret, fontSize = 13.sp)
                    }
                }
            }
        }
        TextButton(onClick = onAnnuler, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Annuler", color = Doux) }
    }
}
