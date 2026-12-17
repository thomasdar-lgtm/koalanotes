package com.koala.koalanotes

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Un colis à recevoir, lu dans Koalacolis sur ce téléphone. */
data class Colis(val id: String, val ref: String, val nom: String, val transporteur: String, val statut: String, val libelle: String, val archive: Boolean) {
    val titre get() = nom.ifBlank { transporteur }
    /** Étape de la liste d'achats qui correspond à l'avancement du colis. */
    val etape get() = when (statut) { "DELIVERED" -> RECU; "UNKNOWN", "INFO" -> 1; else -> 2 }
}

/** Marque un élément dont on a retiré le colis à la main, pour ne pas le relier de nouveau. */
const val DELIE = "-"

fun colisDe(i: Item, colis: List<Colis>): Colis? = when (i.colis) {
    DELIE -> null
    "" -> colis.firstOrNull { it.ref == i.id }
    else -> colis.firstOrNull { it.id == i.colis }
}

/** Relie les colis créés depuis la note et fait avancer les statuts. Un statut ne recule jamais tout seul. */
fun appliquerColis(n: Note, colis: List<Colis>): Note {
    if (!n.liste || !n.suivi || n.corbeille > 0) return n
    return n.copy(items = n.items.map { i ->
        val c = colisDe(i, colis) ?: return@map i
        i.copy(colis = c.id).let { if (c.etape > it.statut) it.avecStatut(c.etape) else it }
    })
}

object Koalacolis {
    const val PAQUET = "com.koala.colis"
    val URI: Uri = Uri.parse("content://com.koala.colis.suivi/colis")

    /** Null si Koalacolis est absente ou trop ancienne (avant la 1.22.0). */
    fun lire(ctx: Context): List<Colis>? = runCatching {
        ctx.contentResolver.query(URI, null, null, null, null)?.use { c ->
            fun t(nom: String) = c.getString(c.getColumnIndexOrThrow(nom)).orEmpty()
            buildList { while (c.moveToNext()) add(Colis(t("id"), t("ref"), t("nom"), t("transporteur"), t("statut"), t("libelle"), t("archive") == "1")) }
        }
    }.getOrNull()

    private fun ouvrir(ctx: Context, u: Uri) =
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, u).setPackage(PAQUET)) }.onFailure { toast(ctx, "Koalacolis n'est pas installée") }

    fun nouveau(i: Item): Uri = Uri.Builder().scheme("koalacolis").authority("ajout")
        .appendQueryParameter("nom", i.texte.trim()).appendQueryParameter("envoi", "0").appendQueryParameter("ref", i.id).build()
    fun ajouter(ctx: Context, i: Item) = ouvrir(ctx, nouveau(i))
    fun voir(ctx: Context, id: String) = ouvrir(ctx, Uri.Builder().scheme("koalacolis").authority("ajout").appendQueryParameter("id", id).build())
}
