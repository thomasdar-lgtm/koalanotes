package com.koala.koalanotes

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Faut-il demander à l'IA ? Pour une note sans ordre, ou une liste dont les articles n'ont pas été séparés. */
private val PETITS_MOTS = setOf("de", "des", "du", "la", "le", "les", "un", "une", "d", "l", "au", "aux", "a", "et", "en", "pour")

/** Un article de 3 mots ou plus (sans compter « de », « des »…) cache peut-être plusieurs articles collés. */
fun aDetailler(c: Commande) = c.type != Commande.Type.NOTE &&
    c.items.any { i -> normal(i).split(Regex("[^\\p{L}\\p{N}]+")).count { it.isNotEmpty() && it !in PETITS_MOTS } >= 3 }

private val VERBES = Regex("^(fais|fait|faire|faites|cree|creer|creez|ajoute|ajouter|rajoute|rajouter|mets|met|mettre|ecris|ecrire|note|noter|prends|prendre|enregistre|enregistrer|commence|nouvelle|nouveau|liste|une liste|une note|ouvre|range|epingle|partage)\\b")

/** Vrai si la dictée commence comme une commande : sinon, c'est une simple note et l'IA n'est pas utile. */
fun ressembleACommande(t: String): Boolean {
    val n = normal(t).replace(Regex("[^\\p{L}\\p{N}' ]"), " ").trim()
        .replace(Regex("^(alors|euh|bon|ok|okay|stp|s'il te plait|peux-tu|peux tu|tu peux|je veux|je voudrais|j'aimerais)\\s+"), "")
    return VERBES.containsMatchIn(n)
}

/** Les phrases-clés passent en premier ; l'IA complète quand elles n'ont rien trouvé. */
fun choisir(regles: Commande, ia: Commande?): Commande = when {
    ia == null -> regles
    regles.type != Commande.Type.NOTE ->
        if (ia.type == regles.type && ia.items.size > regles.items.size && aDetailler(regles)) regles.copy(items = ia.items, ia = true) else regles
    regles.instruction -> regles
    ia.instruction -> ia
    else -> regles
}

private fun cles(s: String) = normal(s).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 }.map { it.removeSuffix("s") }

/** Lit la réponse de l'IA et n'en garde que ce qui vient vraiment de la dictée. */
fun interpreterIA(reponse: String, dicte: String): Commande? = runCatching {
    val a = reponse.indexOf('{'); val b = reponse.lastIndexOf('}')
    if (a < 0 || b <= a) return null
    val j = JSONObject(reponse.substring(a, b + 1))
    val src = cles(dicte).toSet(); val n = normal(dicte)
    fun vient(s: String) = cles(s).let { it.isNotEmpty() && it.all { m -> m in src } }
    val nomCouleur = normal(j.optString("couleur")).trim()
    // Une option n'est retenue que si elle a vraiment été dite
    val couleur = COULEURS[nomCouleur]?.takeIf { nomCouleur.removeSuffix("e") in n }
    val partage = j.optBoolean("partage") && "partag" in n
    val epingle = j.optBoolean("epingle") && "epingl" in n
    val elems = j.optJSONArray("elements")?.let { l -> (0 until l.length()).map { l.optString(it) } }.orEmpty()
        .flatMap { elements(it) }.filter(::vient).distinct()
    val c = when (normal(j.optString("type")).trim()) {
        "liste" -> if (elems.isEmpty()) null else Commande(Commande.Type.LISTE, titre = majuscule(j.optString("titre").trim().take(40)), items = elems)
        "ajout" -> j.optString("cible").trim().let { cible -> if (elems.isEmpty() || !vient(cible)) null else Commande(Commande.Type.AJOUT, items = elems, cible = cible) }
        "note" -> {
            val t = j.optString("texte").trim()
            // Le titre n'est gardé que s'il a été demandé ; le texte doit reprendre les mots dits
            val titre = j.optString("titre").trim().takeIf { "titre" in n || "intitul" in n }.orEmpty()
            val ok = t.isNotEmpty() && vient(t) && cles(t).size >= cles(dicte).size * 0.5
            Commande(Commande.Type.NOTE, titre = majuscule(titre), texte = mettreEnForme(if (ok) t else dicte))
        }
        else -> null
    }
    c?.copy(couleur = couleur, partage = partage, epingle = epingle, ia = true)
}.getOrNull()

private fun consigne(dicte: String) = """Tu transformes une phrase dictée en note pour une appli de notes.
Réponds seulement par un objet JSON avec les clés :
type : "liste" pour une liste à cocher, "ajout" pour ajouter des éléments à une liste qui existe déjà, "note" sinon ;
titre : titre court, ou "" ;
elements : les articles de la liste, avec les mots de la phrase ;
cible : pour un ajout, le nom de la liste visée ;
texte : pour une note, le texte avec les mots de la phrase, sans les ordres donnés à l'appli ;
couleur : jaune, orange, rouge, rose, violet, bleu, vert, ou "" ;
partage : true si on demande de partager ;
epingle : true si on demande d'épingler.

Phrase : pense à prendre du pain et des piles en rentrant
JSON : {"type":"liste","titre":"À prendre","elements":["pain","piles"],"cible":"","texte":"","couleur":"","partage":false,"epingle":false}
Phrase : faudra racheter de la lessive pour les courses
JSON : {"type":"ajout","titre":"","elements":["lessive"],"cible":"courses","texte":"","couleur":"","partage":false,"epingle":false}
Phrase : courses tomates oignons poivrons et du fromage râpé
JSON : {"type":"liste","titre":"Courses","elements":["tomates","oignons","poivrons","fromage râpé"],"cible":"","texte":"","couleur":"","partage":false,"epingle":false}
Phrase : rendez-vous chez le dentiste jeudi à 15h mets ça en rouge
JSON : {"type":"note","titre":"","elements":[],"cible":"","texte":"Rendez-vous chez le dentiste jeudi à 15h","couleur":"rouge","partage":false,"epingle":false}
Phrase : ${dicte.replace("\n", " ")}
JSON :"""

/** IA du téléphone (Gemini Nano). Rien n'est envoyé en ligne ; sans elle, l'appli garde les phrases-clés. */
object AssistantIA {
    private val modele by lazy { Generation.getClient() }
    private val fond = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var telechargement = false

    suspend fun comprendre(dicte: String): Commande? = try {
        when (modele.checkStatus()) {
            FeatureStatus.AVAILABLE -> withTimeoutOrNull(8_000) {
                val r = modele.generateContent(generateContentRequest(TextPart(consigne(dicte))) {
                    temperature = 0f
                    topK = 1
                    maxOutputTokens = 300
                })
                r.candidates.firstOrNull()?.text?.let { interpreterIA(it, dicte) }
            }
            // Premier usage : l'IA se télécharge en arrière-plan, les phrases-clés servent en attendant
            FeatureStatus.DOWNLOADABLE -> { telecharger(); null }
            else -> null
        }
    } catch (e: CancellationException) { throw e } catch (e: Throwable) { null }

    private fun telecharger() {
        if (telechargement) return
        telechargement = true
        fond.launch { runCatching { modele.download().collect {} }; telechargement = false }
    }
}
