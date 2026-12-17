package com.koala.koalanotes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
private fun Bloc(titre: String, contenu: @Composable () -> Unit) {
    Text(titre, color = Doux, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 5.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Fond2).border(1.dp, Trait, RoundedCornerShape(22.dp)).padding(6.dp)) { contenu() }
}

@Composable
private fun Ligne(dessin: Dessin, titre: String, detail: String? = null, rouge: Boolean = false, droite: @Composable () -> Unit = {}, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onClick() }.heightIn(min = 50.dp).padding(horizontal = 8.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    ImageReglage(dessin, 40)
    Spacer(Modifier.width(13.dp))
    Column(Modifier.weight(1f)) {
        Text(titre, fontWeight = FontWeight.Bold, color = if (rouge) Rouge else Encre, fontSize = 16.sp)
        if (detail != null) Text(detail, color = Doux, fontSize = 13.sp)
    }
    droite()
}

/** Icônes fournies par Thomas : traits blancs en sombre, traits foncés en clair. */
private enum class Dessin(val sombre: Int, val clair: Int) {
    SOMBRE(R.drawable.reg_sombre, R.drawable.reg_sombre_fonce), CLAIR(R.drawable.reg_clair, R.drawable.reg_clair_fonce),
    AUTO(R.drawable.reg_auto, R.drawable.reg_auto_fonce), CORBEILLE(R.drawable.reg_corbeille, R.drawable.reg_corbeille_fonce),
    CADENAS(R.drawable.reg_cadenas, R.drawable.reg_cadenas_fonce), ENREGISTRER(R.drawable.reg_enregistrer, R.drawable.reg_enregistrer_fonce),
    RESTAURER(R.drawable.reg_restaurer, R.drawable.reg_restaurer_fonce), MAJ(R.drawable.reg_maj, R.drawable.reg_maj_fonce),
    QUITTER(R.drawable.reg_quitter, R.drawable.reg_quitter_fonce),
}

@Composable
private fun ImageReglage(d: Dessin, taille: Int) = Image(painterResource(if (Theme.clair) d.clair else d.sombre), null, Modifier.size(taille.dp))

@Composable
private fun Tuile(d: Dessin, texte: String, choisi: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bord by animateColorAsState(if (choisi) Jaune else Trait, label = "bord")
    Column(
        modifier.clip(RoundedCornerShape(17.dp)).background(if (choisi) Jaune.copy(alpha = 0.16f) else Color.Transparent)
            .border(if (choisi) 2.dp else 1.dp, bord, RoundedCornerShape(17.dp)).clickable { onClick() }.padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ImageReglage(d, 42)
        Text(texte, color = Encre, fontSize = 14.sp, fontWeight = if (choisi) FontWeight.Black else FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun BoutonDessin(d: Dessin, texte: String, modifier: Modifier, onClick: () -> Unit) = Row(
    modifier.clip(RoundedCornerShape(17.dp)).border(1.dp, Trait, RoundedCornerShape(17.dp)).clickable { onClick() }.padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
) {
    ImageReglage(d, 36)
    Spacer(Modifier.width(5.dp))
    Text(texte, color = Encre, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
}

/** Interrupteur dans le style des icônes : la bille bleue glisse quand on l'active. */
@Composable
private fun Interrupteur(actif: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (actif) 25.dp else 0.dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "bille")
    Box(
        Modifier.size(width = 56.dp, height = 31.dp).clip(CircleShape)
            .background(if (actif) Brush.verticalGradient(listOf(Bleu.copy(alpha = 0.10f), Bleu.copy(alpha = 0.38f))) else SolidColor(Color.Transparent))
            .border(2.dp, if (actif) Encre else Doux, CircleShape).toggleable(actif, role = Role.Switch, onValueChange = onChange).padding(5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(21.dp).clip(CircleShape).background(
            if (actif) Brush.verticalGradient(listOf(Color(0xFF6CC4FF), Color(0xFF1E8CFF))) else SolidColor(Doux)))
    }
}

@Composable
fun ReglagesScreen(
    moi: Who, upd: UpdateState, nbCorbeille: Int, widgetPrivees: Boolean, onWidgetPrivees: (Boolean) -> Unit,
    onCorbeille: () -> Unit, onExporter: () -> String, onImporter: (String) -> Int, onSignOut: () -> Unit, onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var widget by remember { mutableStateOf(widgetPrivees) }
    var quitter by remember { mutableStateOf(false) }
    var cherche by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { it.write(onExporter().toByteArray()) } }
            .onSuccess { toast(ctx, "Sauvegarde enregistrée") }.onFailure { toast(ctx, "Sauvegarde impossible") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { onImporter(ctx.contentResolver.openInputStream(uri)!!.use { it.bufferedReader().readText() }) }
            .onSuccess { toast(ctx, if (it == 0) "Rien à restaurer : tes notes sont déjà à jour" else "$it note(s) restaurée(s)") }
            .onFailure { toast(ctx, "Ce fichier n'est pas une sauvegarde Koalanotes") }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().fondAppli().safeDrawingPadding()) {
        BarreTitre("Réglages", onBack)
        UpdateBanner(upd)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Bloc("Apparence") {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Triple("sombre", "Sombre", Dessin.SOMBRE), Triple("clair", "Clair", Dessin.CLAIR), Triple("auto", "Auto", Dessin.AUTO)).forEach { (k, t, d) ->
                        Tuile(d, t, Theme.mode == k, Modifier.weight(1f)) { Theme.changer(ctx, k) }
                    }
                }
            }
            Bloc("Notes") {
                Ligne(Dessin.CORBEILLE, "Corbeille", if (nbCorbeille == 0) "Vide" else "$nbCorbeille note(s), gardées 30 jours") { onCorbeille() }
                fun bascule(v: Boolean) { widget = v; onWidgetPrivees(v) }
                Ligne(Dessin.CADENAS, "Privées dans le widget", if (widget) "Visibles sur l'écran d'accueil" else "Masquées", droite = { Interrupteur(widget) { bascule(it) } }) { bascule(!widget) }
            }
            Bloc("Sauvegarde") {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoutonDessin(Dessin.ENREGISTRER, "Enregistrer", Modifier.weight(1f)) { export.launch("koalanotes-${java.time.LocalDate.now()}.json") }
                    BoutonDessin(Dessin.RESTAURER, "Restaurer", Modifier.weight(1f)) { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                }
                Text("Le fichier contient aussi tes notes privées.", color = Doux, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp, bottom = 5.dp))
            }
            Bloc("Application") {
                Ligne(Dessin.MAJ, "Rechercher une mise à jour", if (cherche) "Recherche…" else "Version ${BuildConfig.VERSION_NAME}") {
                    if (!cherche) {
                        cherche = true
                        scope.launch {
                            runCatching { Updater.check() }
                                .onSuccess { upd.info = it; if (it == null) toast(ctx, "Koalanotes est à jour") }
                                .onFailure { toast(ctx, "Vérification impossible, regarde ta connexion") }
                            cherche = false
                        }
                    }
                }
                Ligne(Dessin.QUITTER, "Se déconnecter", "Connecté : ${moi.label}", rouge = true) { quitter = true }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (quitter) Confirmer("Se déconnecter ?", "Tes notes restent en ligne. Il faudra ton e-mail et ton mot de passe pour revenir.", "Se déconnecter", { quitter = false; onSignOut() }, { quitter = false })
}

@Composable
fun CorbeilleScreen(notes: List<Note>, onRestaurer: (Note) -> Unit, onSupprimer: (List<Note>) -> Unit, onBack: () -> Unit) {
    var aSupprimer by remember { mutableStateOf<List<Note>>(emptyList()) }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().fondAppli().safeDrawingPadding()) {
        BarreTitre("Corbeille", onBack)
        if (notes.isEmpty()) Column(Modifier.fillMaxWidth().padding(top = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(120.dp))
            Text("La corbeille est vide", color = Encre, fontSize = 19.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            notes.forEach { n ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(pinceauNote(n.couleur)).border(1.dp, Trait, RoundedCornerShape(20.dp)).padding(start = 16.dp, end = 8.dp, top = 14.dp)) {
                    Text(
                        n.titre.ifBlank { n.copy(titre = "").versTexte().lines().firstOrNull().orEmpty().ifBlank { "Note" } },
                        color = Encre, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Encore ${joursRestants(n, System.currentTimeMillis())} j", color = Discret, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { aSupprimer = listOf(n) }) { Text("Supprimer", color = Encre, fontWeight = FontWeight.SemiBold) }
                        TextButton(onClick = { onRestaurer(n) }) { Text("Restaurer", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        if (notes.size > 1) TextButton(onClick = { aSupprimer = notes }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Vider la corbeille", color = Rouge) }
    }
    if (aSupprimer.isNotEmpty()) Confirmer(
        if (aSupprimer.size == 1) "Supprimer cette note ?" else "Vider la corbeille ?", "C'est définitif.", "Supprimer",
        { onSupprimer(aSupprimer); aSupprimer = emptyList() }, { aSupprimer = emptyList() },
    )
}
