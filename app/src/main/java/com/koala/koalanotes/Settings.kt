package com.koala.koalanotes

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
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
import androidx.compose.material3.Switch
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
private fun Ligne(icone: @Composable () -> Unit, ton: Color, titre: String, detail: String? = null, rouge: Boolean = false, droite: @Composable () -> Unit = {}, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onClick() }.heightIn(min = 50.dp).padding(horizontal = 8.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(ton), contentAlignment = Alignment.Center) { icone() }
    Spacer(Modifier.width(13.dp))
    Column(Modifier.weight(1f)) {
        Text(titre, fontWeight = FontWeight.Bold, color = if (rouge) Rouge else Encre, fontSize = 16.sp)
        if (detail != null) Text(detail, color = Doux, fontSize = 13.sp)
    }
    droite()
}

private val Petit = Modifier.size(21.dp)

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
                    listOf("sombre" to "Sombre", "clair" to "Clair", "auto" to "Auto").forEach { (k, t) ->
                        Choix(t, Theme.mode == k, Modifier.weight(1f)) { Theme.changer(ctx, k) }
                    }
                }
            }
            Bloc("Notes") {
                Ligne({ Icon(Icons.Filled.Delete, null, Petit, tint = Sombre) }, TEINTES[2].vif, "Corbeille", if (nbCorbeille == 0) "Vide" else "$nbCorbeille note(s), gardées 30 jours") { onCorbeille() }
                fun bascule(v: Boolean) { widget = v; onWidgetPrivees(v) }
                Ligne({ Icon(Icons.Filled.Lock, null, Petit, tint = Sombre) }, TEINTES[5].vif, "Privées dans le widget", if (widget) "Visibles sur l'écran d'accueil" else "Masquées", droite = { Switch(widget, { bascule(it) }) }) { bascule(!widget) }
            }
            Bloc("Sauvegarde") {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choix("Enregistrer", false, Modifier.weight(1f)) { export.launch("koalanotes-${java.time.LocalDate.now()}.json") }
                    Choix("Restaurer", false, Modifier.weight(1f)) { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                }
                Text("Le fichier contient aussi tes notes privées.", color = Doux, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp, bottom = 5.dp))
            }
            Bloc("Application") {
                Ligne({ Icon(Icons.Filled.Refresh, null, Petit, tint = Sombre) }, TEINTES[6].vif, "Rechercher une mise à jour", if (cherche) "Recherche…" else "Version ${BuildConfig.VERSION_NAME}") {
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
                Ligne({ Icon(Icons.AutoMirrored.Filled.ExitToApp, null, Petit, tint = Sombre) }, TEINTES[3].vif, "Se déconnecter", "Connecté : ${moi.label}", rouge = true) { quitter = true }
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
