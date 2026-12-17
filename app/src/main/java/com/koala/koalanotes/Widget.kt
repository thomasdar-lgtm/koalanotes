package com.koala.koalanotes

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class LigneWidget(val id: String, val titre: String, val detail: String, val couleur: Int, val partage: Boolean)

/** Les notes à montrer sur l'écran d'accueil : sans les privées, sauf si c'est autorisé dans les réglages. */
fun lignesWidget(notes: List<Note>, privees: Boolean): List<LigneWidget> =
    visibles(notes, if (privees) Filtre.Toutes else Filtre.Partagees, "").take(15).map { n ->
        val corps = if (n.liste) n.aFaire.filter { it.texte.isNotBlank() }.joinToString(", ") { it.texte } else n.texte.trim().replace("\n", " ")
        LigneWidget(n.id, n.titre.ifBlank { corps }.take(80), if (n.titre.isBlank()) "" else corps.take(120), n.couleur, n.partage)
    }

object WidgetStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun sauver(ctx: Context, s: NotesState, privees: Boolean) {
        val a = JSONArray()
        lignesWidget(s.notes, privees).forEach {
            a.put(JSONObject().put("id", it.id).put("t", it.titre).put("d", it.detail).put("c", it.couleur).put("p", it.partage))
        }
        val p = ctx.getSharedPreferences("widget", Context.MODE_PRIVATE)
        if (p.getString("data", null) == a.toString()) return
        p.edit().putString("data", a.toString()).apply()
        job?.cancel()
        job = scope.launch { delay(600); runCatching { NotesWidget().updateAll(ctx) } }
    }

    fun lire(ctx: Context): List<LigneWidget> = runCatching {
        val a = JSONArray(ctx.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", "[]"))
        (0 until a.length()).map { i -> a.getJSONObject(i).let { LigneWidget(it.getString("id"), it.getString("t"), it.optString("d"), it.optInt("c"), it.optBoolean("p")) } }
    }.getOrDefault(emptyList())
}

fun ouvrirDepuisWidget(ctx: Context, action: String, id: String = ""): Intent = Intent(ctx, MainActivity::class.java)
    .setData(Uri.parse("koalanotes://$action/$id")).putExtra("action", action).putExtra("id", id)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

class NotesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val l = WidgetStore.lire(context)
        provideContent { Contenu(context, l) }
    }
}

class NotesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NotesWidget()
}

private fun cp(c: Color) = ColorProvider(c)

@Composable
private fun Contenu(ctx: Context, l: List<LigneWidget>) = Column(
    GlanceModifier.fillMaxSize().background(Color(0xFF04102B)).cornerRadius(24.dp).padding(10.dp),
) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(R.drawable.logo), "Ouvrir Koalanotes", GlanceModifier.size(46.dp).clickable(actionStartActivity(ouvrirDepuisWidget(ctx, "accueil"))))
        Spacer(GlanceModifier.width(8.dp))
        Bouton(ctx, "", "liste", Color(0xFF1C2F5C), Color.White, GlanceModifier.width(54.dp), R.drawable.ic_coche, "Nouvelle liste")
        Spacer(GlanceModifier.width(6.dp))
        Bouton(ctx, "", "vocal", Color(0xFF1C2F5C), Color.White, GlanceModifier.width(54.dp), R.drawable.ic_micro, "Note vocale")
        Spacer(GlanceModifier.width(6.dp))
        Bouton(ctx, "+ Note", "note", Color(0xFFFFC61A), Color(0xFF0B0F1A), GlanceModifier.defaultWeight())
    }
    Spacer(GlanceModifier.height(8.dp))
    if (l.isEmpty()) Text("Aucune note partagée à afficher", style = TextStyle(color = cp(Color(0xFFC3CDE6)), fontSize = 12.sp))
    else LazyColumn(GlanceModifier.fillMaxSize()) {
        items(l) { n ->
            Column(GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Column(
                    GlanceModifier.fillMaxWidth().background(teinte(n.couleur).sombre).cornerRadius(16.dp)
                        .padding(horizontal = 14.dp, vertical = 9.dp).clickable(actionStartActivity(ouvrirDepuisWidget(ctx, "ouvrir", n.id))),
                ) {
                    Text(n.titre, style = TextStyle(color = cp(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    if (n.detail.isNotBlank()) Text(n.detail, style = TextStyle(color = cp(Color(0xFFC3CDE6)), fontSize = 12.sp), maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun Bouton(ctx: Context, texte: String, action: String, fond: Color, encre: Color, modifier: GlanceModifier, icone: Int? = null, description: String? = null) = Box(
    modifier.height(46.dp).background(fond).cornerRadius(17.dp).clickable(actionStartActivity(ouvrirDepuisWidget(ctx, action))),
    contentAlignment = Alignment.Center,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icone != null) Image(ImageProvider(icone), description, GlanceModifier.size(29.dp))
        else Text(texte, style = TextStyle(color = cp(encre), fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}
