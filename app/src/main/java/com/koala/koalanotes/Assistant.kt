package com.koala.koalanotes

/** Ce que l'assistant a compris d'une dictée. */
data class Commande(
    val type: Type, val titre: String = "", val texte: String = "", val items: List<String> = emptyList(),
    /** Pour un ajout : le nom de la liste visée. */
    val cible: String = "", val couleur: Int? = null, val partage: Boolean = false, val epingle: Boolean = false,
    /** Compris par l'IA du téléphone plutôt que par les phrases-clés. */
    val ia: Boolean = false,
) {
    enum class Type { NOTE, LISTE, AJOUT }
    /** Vrai s'il y avait une vraie instruction : on montre alors ce qui a été compris avant de créer. */
    val instruction get() = type != Type.NOTE || titre.isNotBlank() || couleur != null || partage || epingle
}

// ‹ et › : début et fin de mot, accents compris
private const val AV = "(?<![\\p{L}\\p{N}])"
private const val AP = "(?![\\p{L}\\p{N}])"
private fun rx(s: String) = Regex(s.replace("‹", AV).replace("›", AP), setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

fun majuscule(s: String) = s.trim().replaceFirstChar { it.titlecase() }

internal val COULEURS = mapOf("jaune" to 1, "orange" to 2, "rouge" to 3, "rose" to 4, "violet" to 5, "violette" to 5, "mauve" to 5, "bleu" to 6, "bleue" to 6, "vert" to 7, "verte" to 7)
private const val COUL = "jaune|orange|rouge|rose|violette|violet|mauve|bleue|bleu|verte|vert"
private const val LIEN = "[\\s,;.]*(?:‹et›\\s+)?"
private const val QUI = "\\s+avec\\s+[\\p{L}-]+"
private const val QUOI = "(?:\\s+‹(?:la|cette)›)?(?:\\s+‹(?:note|liste)›)?"
private val R_COULEUR = rx("$LIEN(?:‹(?:mets|met|mettre)›[- ]?(?:‹(?:la|le|les)›)?\\s*(?:‹(?:note|liste)›\\s+)?‹en›\\s+‹($COUL)›|‹couleur›\\s*:?\\s*‹($COUL)›|‹en›\\s+‹couleur›\\s+‹($COUL)›)[\\s.]*")
private val R_PARTAGE = rx("$LIEN(?:‹partage[sz]?›[- ]‹la›$QUOI(?:$QUI)?|‹partage[sz]?›$QUOI$QUI|‹(?:à|a)›\\s+‹partager›(?:$QUI)?|‹partagée?›$QUI)[\\s.]*")
private val R_EPINGLE = rx("$LIEN(?:‹épingle[sz]?›[- ]‹la›$QUOI|‹(?:à|a)›\\s+‹épingler›)[\\s.]*")

private const val VERBE = "(?:‹(?:fais|fait|faire|faites|crée|créé|crées|créer|créez|cree|creer|prépare|prepare|démarre|commence|nouvelle)›(?:[\\s-]+‹moi›)?\\s+)"
private val R_LISTE = rx("^$VERBE?(?:‹(?:une|la|ma)›\\s+)?(?:‹nouvelle›\\s+)?‹liste›(.*)$")
private val R_PREP = rx("^\\s*(?:‹(?:de|des|du|pour|à)›\\s+(?:‹(?:les|la|le|mes|nos|mon|ma)›\\s+)?|d'\\s*|:\\s*)")
private val R_MARQUE = rx("(?:^|\\s+)‹(?:avec|contenant)›\\s+|\\s*[:,;]\\s*|\\s+‹il›\\s+‹faut›\\s+")
private const val AJOUTE = "‹(?:ajoute[rsz]?|rajoute[rsz]?|mets|met|mettre)›"
private val R_AJOUT = rx("^$AJOUTE\\s+(.+?)\\s+(?:‹(?:à|a|dans|sur)›\\s+(?:‹(?:la|ma)›\\s+)?‹liste›\\s*(?:‹(?:de|des|du|pour)›\\s+|d'\\s*|‹à›\\s+)?|‹aux›\\s+)(.+)$")
private val R_AJOUT2 = rx("^$AJOUTE\\s+‹(?:à|a|dans|sur)›\\s+(?:‹(?:la|ma)›\\s+)?‹liste›\\s*(?:‹(?:de|des|du|pour)›\\s+|d'\\s*)?([\\p{L}'-]+)\\s*[,:]?\\s+(.+)$")
private val R_NOTE = rx("^(?:$VERBE(?:‹(?:une|la)›\\s+)?(?:‹nouvelle›\\s+)?‹note›|(?:‹(?:une|la)›\\s+)?(?:‹nouvelle›\\s+)?‹note›(?=\\s*[,:.]))[\\s,:.]*(.*)$")
private val R_TITRE = rx("^(?:‹avec›\\s+(?:‹(?:le|comme|pour)›\\s+)?)?(?:‹titre›|‹intitulée?›)\\s*:?\\s*(.+?)(?:\\s*[.;:,\\n]\\s*|\\s+‹(?:texte|contenu)›\\s*:?\\s*|$)(.*)$")
private val R_ARTICLE = rx("^(?:‹du›|‹de›\\s+‹la›|‹de›\\s+l'|‹des›|‹les›|‹le›|‹la›|l'|‹un›|‹une›|d')\\s*")
private val R_SEP = rx("\\s*(?:[,;\\n]|\\.(?!\\d)|‹(?:et|puis|ensuite)›)\\s*")
private val R_FIN = rx("(?:[\\s,;]+‹(?:et|puis)›)?[\\s,;]*$")
private val VIDES = setOf("voila", "c'est tout", "fin", "c'est bon")

/** Mise en forme dictée : guillemets, retours à la ligne, ponctuation dite à voix haute. */
fun mettreEnForme(s: String): String {
    var t = s.replace('’', '\'')
    listOf(
        "[ \\t,]*‹point›\\s+‹(?:à|a)›\\s+‹la›\\s+‹ligne›[\\s,.]*" to ".\n",
        "[\\s,.]*‹nouveau›\\s+‹paragraphe›[\\s,.]*" to "\n\n",
        "[ \\t,.]*(?:‹retour›\\s+‹(?:à|a)›\\s+‹la›\\s+‹ligne›|‹(?:à|a)›\\s+‹la›\\s+‹ligne›|‹nouvelle›\\s+‹ligne›)[ \\t,.]*" to "\n",
        "[ \\t,]*‹(?:ouvre[sz]?|ouvrez|ouvrir)›\\s+(?:‹les›\\s+)?‹guillemets?›[ \\t,.:]*" to " «\u00A0",
        "[ \\t,.]*‹(?:ferme[sz]?|fermez|fermer)›\\s+(?:‹les›\\s+)?‹guillemets?›" to "\u00A0»",
        "[ \\t]*‹point›\\s+d'\\s*‹exclamation›" to "\u00A0!",
        "[ \\t]*‹point›\\s+d'\\s*‹interrogation›" to "\u00A0?",
        "[ \\t]*‹virgule›" to ",",
    ).forEach { (a, b) -> t = rx(a).replace(t, Regex.escapeReplacement(b)) }
    t = t.replace(Regex("[ \\t]+"), " ").replace(Regex(" *\\n *"), "\n").replace(Regex(" +([,.])"), "$1").trim()
    return Regex("(^|\\n)(\\p{Ll})").replace(t) { it.groupValues[1] + it.groupValues[2].uppercase() }
}

/** Éléments d'une liste dictée : « pain, lait et du beurre » → Pain, Lait, Beurre. */
fun elements(s: String): List<String> = R_SEP.split(rx("‹virgule›").replace(s, ","))
    .map { R_ARTICLE.replace(it.trim(), "").trim().trimEnd('.', '!', '?', ' ') }
    .filter { it.isNotBlank() && normal(it) !in VIDES }
    .map(::majuscule)

private fun nettoyer(s: String): String {
    val t = s.replace(Regex("[ \\t]{2,}"), " ").replace(Regex(" +([,.])"), "$1").replace(Regex("^[\\s,;.]+"), "")
    return R_FIN.replace(t, "").trim()
}

fun comprendre(dicte: String): Commande {
    var t = dicte.replace('’', '\'').trim()
    var couleur: Int? = null; var partage = false; var epingle = false
    R_COULEUR.find(t)?.let { m -> couleur = COULEURS[m.groupValues.drop(1).first { it.isNotEmpty() }.lowercase()]; t = t.replaceRange(m.range, " ") }
    R_PARTAGE.find(t)?.let { m -> partage = true; t = t.replaceRange(m.range, " ") }
    R_EPINGLE.find(t)?.let { m -> epingle = true; t = t.replaceRange(m.range, " ") }
    t = nettoyer(t)
    fun opt(c: Commande) = c.copy(couleur = couleur, partage = partage, epingle = epingle)
    val fin = t.trimEnd('.', '!', ' ')

    R_AJOUT.find(fin)?.let { m -> return opt(Commande(Commande.Type.AJOUT, items = elements(m.groupValues[1]), cible = R_PREP.replace(m.groupValues[2], "").trim())) }
    R_AJOUT2.find(fin)?.let { m -> return opt(Commande(Commande.Type.AJOUT, items = elements(m.groupValues[2]), cible = m.groupValues[1].trim())) }
    R_LISTE.find(fin)?.let { m ->
        val r = R_PREP.replace(m.groupValues[1], "").trim()
        val mk = R_MARQUE.find(r)
        val (titre, reste) = when {
            mk != null -> r.substring(0, mk.range.first) to r.substring(mk.range.last + 1)
            r.split(Regex("\\s+")).size <= 3 -> r to ""
            else -> r.substringBefore(' ') to r.substringAfter(' ')
        }
        return opt(Commande(Commande.Type.LISTE, titre = majuscule(titre), items = elements(reste)))
    }
    var corps = t
    R_NOTE.find(t)?.let { corps = it.groupValues[1] }
    var titre = ""
    R_TITRE.find(corps.trim())?.let { titre = majuscule(it.groupValues[1].trim().trimEnd('.')); corps = it.groupValues[2] }
    return opt(Commande(Commande.Type.NOTE, titre = titre, texte = mettreEnForme(corps)))
}

/** La liste visée par « ajoute … à la liste de courses », au singulier comme au pluriel. */
fun trouverListe(notes: List<Note>, cible: String): Note? {
    fun cle(s: String) = normal(s).replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim().split(Regex("\\s+")).joinToString(" ") { it.removeSuffix("s") }
    val c = cle(cible)
    if (c.isBlank()) return null
    val l = notes.filter { it.liste && it.corbeille == 0L && it.titre.isNotBlank() }
    return l.filter { cle(it.titre) == c }.maxByOrNull { it.majLe }
        ?: l.filter { cle(it.titre).contains(c) || c.contains(cle(it.titre)) }.maxByOrNull { it.majLe }
}
