package com.koala.koalanotes

import java.text.Normalizer

enum class Who(val id: String, val label: String) {
    THOMAS("thomas", "Thomas"), CINDY("cindy", "Cindy");
    val autre get() = if (this == THOMAS) CINDY else THOMAS
    companion object { fun of(s: String?) = entries.firstOrNull { it.id == s } }
}

/** Étapes d'un achat (listes en mode « Suivi d'achats »). Les cases cochées sont à la dernière étape. */
val STATUTS = listOf("À acheter", "Commandé", "Expédié", "Reçu ou acheté")
const val RECU = 3

data class Item(
    val id: String, val texte: String = "", val fait: Boolean = false, val ordre: Double = 0.0,
    val statut: Int = if (fait) RECU else 0,
    /** Identifiant du colis dans Koalacolis (vide : aucun). */
    val colis: String = "",
) {
    fun avecStatut(s: Int) = copy(statut = s, fait = s == RECU)
    fun coche() = avecStatut(if (fait) 0 else RECU)
}

data class Note(
    val id: String,
    val owner: String,
    val auteur: String = "",
    val titre: String = "",
    val texte: String = "",
    val liste: Boolean = false,
    /** Liste d'achats : chaque élément a un statut au lieu d'une case. */
    val suivi: Boolean = false,
    val items: List<Item> = emptyList(),
    val couleur: Int = 0,
    val tags: List<String> = emptyList(),
    val epingle: Boolean = false,
    /** Faux par défaut : une note est privée tant qu'on ne la partage pas. */
    val partage: Boolean = false,
    val corbeille: Long = 0,
    val creeLe: Long = 0,
    val majLe: Long = 0,
) {
    val vide get() = titre.isBlank() && texte.isBlank() && items.all { it.texte.isBlank() }
    val aFaire get() = items.filter { !it.fait }
    val faits get() = items.filter { it.fait }

    /** Les champs de contenu (sans les dates), pour savoir si quelque chose a changé. */
    fun memeContenu(o: Note) = copy(majLe = 0, creeLe = 0) == o.copy(majLe = 0, creeLe = 0)

    fun versTexte(): String = buildString {
        if (titre.isNotBlank()) append(titre.trim())
        if (liste) items.filter { it.texte.isNotBlank() }.forEach {
            if (isNotEmpty()) append('\n')
            if (suivi) append("• ").append(it.texte.trim()).append(" — ").append(STATUTS[it.statut].lowercase())
            else append(if (it.fait) "☑ " else "☐ ").append(it.texte.trim())
        } else if (texte.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            append(texte.trim())
        }
    }

    fun toMap(): Map<String, Any?> = mapOf(
        "owner" to owner, "auteur" to auteur, "titre" to titre, "texte" to texte, "liste" to liste, "suivi" to suivi,
        "items" to items.associate { it.id to itemMap(it) },
        "couleur" to couleur, "tags" to tags, "epingle" to epingle, "partage" to partage,
        "corbeille" to corbeille, "creeLe" to creeLe, "majLe" to majLe,
    )

    companion object {
        fun itemMap(i: Item) = mapOf("t" to i.texte, "f" to i.fait, "o" to i.ordre, "s" to i.statut, "c" to i.colis)

        fun fromMap(id: String, m: Map<String, Any?>): Note? {
            val owner = m["owner"] as? String ?: return null
            val items = (m["items"] as? Map<*, *>).orEmpty().mapNotNull { (k, v) ->
                val x = v as? Map<*, *> ?: return@mapNotNull null
                val fait = x["f"] == true
                val s = ((x["s"] as? Number)?.toInt() ?: 0).coerceIn(0, RECU)
                // Une ancienne version de l'appli ne change que la case : elle fait foi pour « reçu »
                Item(k.toString(), x["t"] as? String ?: "", fait, (x["o"] as? Number)?.toDouble() ?: 0.0, if (fait) RECU else if (s == RECU) 0 else s, x["c"] as? String ?: "")
            }
            return Note(
                id, owner, m["auteur"] as? String ?: "", m["titre"] as? String ?: "", m["texte"] as? String ?: "",
                m["liste"] == true, m["suivi"] == true, trier(items), (m["couleur"] as? Number)?.toInt() ?: 0,
                (m["tags"] as? List<*>).orEmpty().mapNotNull { it as? String },
                m["epingle"] == true, m["partage"] == true, (m["corbeille"] as? Number)?.toLong() ?: 0,
                (m["creeLe"] as? Number)?.toLong() ?: 0, (m["majLe"] as? Number)?.toLong() ?: 0,
            )
        }
    }
}

fun trier(l: List<Item>) = l.sortedWith(compareBy({ it.ordre }, { it.id }))

fun nouvelId(prefixe: String = "i") = prefixe + java.util.UUID.randomUUID().toString().replace("-", "").take(16)

/** Un champ à effacer dans Firestore. */
object Effacer

/**
 * Ce qui a changé entre [avant] et [apres], champ par champ et article par article :
 * si Thomas et Cindy cochent chacun un article en même temps, rien n'est perdu.
 */
fun differences(avant: Note, apres: Note): Map<String, Any?> {
    val d = linkedMapOf<String, Any?>()
    val a = avant.toMap(); val b = apres.toMap()
    for (k in listOf("titre", "texte", "liste", "suivi", "couleur", "tags", "epingle", "partage", "corbeille")) if (a[k] != b[k]) d[k] = b[k]
    val ia = avant.items.associateBy { it.id }; val ib = apres.items.associateBy { it.id }
    (ia.keys - ib.keys).forEach { d["items.$it"] = Effacer }
    ib.values.forEach { n ->
        val o = ia[n.id]
        if (o == null) d["items.${n.id}"] = Note.itemMap(n)
        else {
            if (o.texte != n.texte) d["items.${n.id}.t"] = n.texte
            if (o.fait != n.fait) d["items.${n.id}.f"] = n.fait
            if (o.ordre != n.ordre) d["items.${n.id}.o"] = n.ordre
            if (o.statut != n.statut) d["items.${n.id}.s"] = n.statut
            if (o.colis != n.colis) d["items.${n.id}.c"] = n.colis
        }
    }
    return d
}

/** Fusion à trois : garde ce qui a été modifié ici, prend le reste chez l'autre. */
fun fusion(base: Note, ici: Note, autre: Note): Note {
    fun <T> f(g: (Note) -> T): T = if (g(ici) == g(base)) g(autre) else g(ici)
    val b = base.items.associateBy { it.id }; val i = ici.items.associateBy { it.id }; val a = autre.items.associateBy { it.id }
    val items = (b.keys + i.keys + a.keys).mapNotNull { id ->
        val xb = b[id]; val xi = i[id]; val xa = a[id]
        when {
            xb == null -> xi ?: xa // ajouté d'un côté
            xi == null || xa == null -> null // supprimé d'un côté
            else -> {
                val etat = if (xi.statut == xb.statut && xi.fait == xb.fait) xa else xi
                Item(
                    id,
                    if (xi.texte == xb.texte) xa.texte else xi.texte, etat.fait,
                    if (xi.ordre == xb.ordre) xa.ordre else xi.ordre, etat.statut,
                    if (xi.colis == xb.colis) xa.colis else xi.colis,
                )
            }
        }
    }
    return autre.copy(
        titre = f { it.titre }, texte = f { it.texte }, liste = f { it.liste }, suivi = f { it.suivi }, items = trier(items), couleur = f { it.couleur },
        tags = f { it.tags }, epingle = f { it.epingle }, partage = f { it.partage }, corbeille = f { it.corbeille },
    )
}

/** Saisie dans un article : Entrée (ou un collage de plusieurs lignes) crée les articles suivants. Renvoie la note et l'article à activer. */
fun saisirItem(n: Note, id: String, saisie: String): Pair<Note, String?> {
    val idx = n.items.indexOfFirst { it.id == id }
    if (idx < 0) return n to null
    val morceaux = saisie.replace("\r", "").split("\n")
    val l = n.items.toMutableList()
    l[idx] = l[idx].copy(texte = morceaux[0])
    if (morceaux.size == 1) return n.copy(items = l) to null
    val o = l[idx].ordre
    // Le suivant parmi les articles à faire ; sinon on ajoute à la fin
    val suivant = l.filter { it.ordre > o }.minOfOrNull { it.ordre } ?: (o + morceaux.size)
    val pas = (suivant - o) / morceaux.size
    val neufs = morceaux.drop(1).mapIndexed { k, t -> Item(nouvelId(), t, false, o + pas * (k + 1)) }
    return n.copy(items = trier(l + neufs)) to neufs.last().id
}

fun ajouterItem(n: Note, texte: String = ""): Pair<Note, String> {
    val it = Item(nouvelId(), texte, false, (n.items.maxOfOrNull { x -> x.ordre } ?: 0.0) + 1)
    return n.copy(items = n.items + it) to it.id
}

/** Passe du texte à la liste à cocher, et inversement, sans rien perdre. */
fun basculerListe(n: Note): Note = if (n.liste) {
    val lignes = n.items.filter { it.texte.isNotBlank() }.map { (if (it.fait) "✓ " else "") + it.texte }
    n.copy(liste = false, suivi = false, items = emptyList(), texte = (listOf(n.texte) + lignes).filter { it.isNotBlank() }.joinToString("\n"))
} else {
    val lignes = n.texte.lines().filter { it.isNotBlank() }
    n.copy(
        liste = true, texte = "",
        items = lignes.mapIndexed { i, t ->
            val fait = t.startsWith("✓ ")
            Item(nouvelId(), t.removePrefix("✓ ").trim(), fait, i + 1.0)
        }.ifEmpty { listOf(Item(nouvelId(), ordre = 1.0)) },
    )
}

private val ACCENTS = Regex("\\p{Mn}+")
fun normal(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()
    .replace("œ", "oe").replace("æ", "ae").replace("’", "'")

/** Vrai si tous les mots cherchés sont dans la note, sans tenir compte des accents ni des majuscules. */
fun correspond(n: Note, recherche: String): Boolean {
    val mots = normal(recherche).split(" ").filter { it.isNotBlank() }
    if (mots.isEmpty()) return true
    val foin = normal(n.titre + "\n" + n.texte + "\n" + n.items.joinToString("\n") { it.texte } + "\n" + n.tags.joinToString(" "))
    return mots.all { it in foin }
}

sealed interface Filtre {
    data object Toutes : Filtre
    data object Privees : Filtre
    data object Partagees : Filtre
    data class Tag(val nom: String) : Filtre
}

fun visibles(l: List<Note>, f: Filtre, recherche: String): List<Note> = l.filter {
    it.corbeille == 0L && correspond(it, recherche) && when (f) {
        Filtre.Toutes -> true
        Filtre.Privees -> !it.partage
        Filtre.Partagees -> it.partage
        is Filtre.Tag -> f.nom in it.tags
    }
}.sortedWith(compareByDescending<Note> { it.epingle }.thenByDescending { it.majLe })

fun nettoyerTag(s: String) = s.trim().removePrefix("#").trim().replace(Regex("\\s+"), " ").take(24)

const val GARDE_CORBEILLE = 30L * 24 * 3600 * 1000
fun joursRestants(n: Note, maintenant: Long) = ((n.corbeille + GARDE_CORBEILLE - maintenant) / (24 * 3600 * 1000) + 1).coerceIn(0, 30)

fun quand(ms: Long, maintenant: Long = System.currentTimeMillis()): String {
    val z = java.time.ZoneId.systemDefault()
    val d = java.time.Instant.ofEpochMilli(ms).atZone(z); val a = java.time.Instant.ofEpochMilli(maintenant).atZone(z)
    val h = "%dh%02d".format(d.hour, d.minute)
    return when (java.time.temporal.ChronoUnit.DAYS.between(d.toLocalDate(), a.toLocalDate())) {
        0L -> "aujourd'hui à $h"
        1L -> "hier à $h"
        else -> "le %02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year)
    }
}

private val MOIS_COURTS = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
fun quandCourt(ms: Long, maintenant: Long = System.currentTimeMillis()): String {
    val z = java.time.ZoneId.systemDefault()
    val d = java.time.Instant.ofEpochMilli(ms).atZone(z); val a = java.time.Instant.ofEpochMilli(maintenant).atZone(z)
    return when {
        d.toLocalDate() == a.toLocalDate() -> "%dh%02d".format(d.hour, d.minute)
        d.toLocalDate() == a.toLocalDate().minusDays(1) -> "hier"
        else -> "${d.dayOfMonth} ${MOIS_COURTS[d.monthValue - 1]}" + if (d.year != a.year) " ${d.year}" else ""
    }
}

/** Rang d'un élément déplacé : entre ses nouveaux voisins. */
fun nouvelOrdre(l: List<Item>, i: Int): Double? {
    if (i !in l.indices) return null
    val avant = l.getOrNull(i - 1)?.ordre; val apres = l.getOrNull(i + 1)?.ordre
    return when {
        avant == null && apres == null -> null
        avant == null -> apres!! - 1
        apres == null -> avant + 1
        else -> (avant + apres) / 2
    }
}
