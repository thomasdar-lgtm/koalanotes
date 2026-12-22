package com.koala.koalanotes

import java.text.Normalizer

/** Rayons dans l'ordre d'un parcours de magasin. */
val RAYONS = listOf(
    "Fruits et légumes", "Boulangerie", "Boucherie et poissonnerie", "Crèmerie", "Épicerie salée", "Épicerie sucrée",
    "Boissons", "Surgelés", "Hygiène et beauté", "Entretien", "Bébé", "Animaux", "Autres",
)
const val AUTRES = 12

private val MOTS: Map<Int, String> = mapOf(
    0 to "pomme banane orange citron clementine mandarine poire raisin fraise framboise myrtille cerise peche abricot prune kiwi ananas mangue melon pasteque avocat tomate salade laitue mache roquette concombre courgette aubergine poivron carotte poireau oignon echalote ail pomme de terre patate navet radis betterave chou brocoli epinard haricot vert champignon celeri fenouil potiron butternut courge persil basilic coriandre ciboulette menthe thym gingembre fruit legume endive asperge artichaut figue grenade pamplemousse",
    1 to "pain baguette croissant brioche pain au chocolat chocolatine viennoiserie galette des rois gateau tarte biscotte pain de mie",
    2 to "viande boeuf steak steak hache poulet dinde porc veau agneau jambon lardon saucisse merguez chipolata roti escalope cote filet bavette bacon chorizo saucisson pate rillettes poisson saumon cabillaud thon crevette moule huitre crabe sardine truite colin lieu dorade bar calamar fruits de mer canard magret foie gras",
    3 to "lait beurre creme creme fraiche fromage emmental comte gruyere mozzarella chevre camembert brie raclette parmesan feta roquefort yaourt yogourt petit suisse fromage blanc skyr oeuf oeufs margarine compote dessert creme dessert",
    4 to "pates spaghetti tagliatelle coquillette riz semoule quinoa lentille pois chiche farine sel poivre huile vinaigre moutarde mayonnaise ketchup sauce epice conserve thon en boite mais olive cornichon chips cacahuete aperitif soupe bouillon cube puree lasagne ravioli couscous tortilla wrap",
    5 to "sucre chocolat nutella pate a tartiner confiture miel cafe the tisane cereale muesli biscuit gateau sec bonbon cookie madeleine compote levure cacao sirop corn flakes barre",
    6 to "eau eau gazeuse jus soda coca limonade biere vin champagne cidre sirop whisky rhum pastis vodka ice tea",
    7 to "surgele glace frites pizza poisson pane nuggets legumes surgeles creme glacee sorbet",
    8 to "dentifrice brosse a dents shampoing gel douche savon deodorant coton coton tige rasoir mousse a raser creme hydratante maquillage serviette hygienique tampon protege slip papier toilette mouchoir",
    9 to "lessive adoucissant liquide vaisselle pastille lave vaisselle eponge javel nettoyant sac poubelle essuie tout sopalin papier alu papier aluminium film alimentaire ampoule pile allumette",
    10 to "couche lingette biberon petit pot lait infantile",
    11 to "croquette patee litiere friandise chat chien",
)

private fun simplifier(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    .replace("œ", "oe").replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

private val EXPRESSIONS: List<Pair<String, Int>> by lazy {
    // Les expressions de plusieurs mots d'abord, les plus longues en premier
    MOTS.flatMap { (r, t) -> EXPR.filter { e -> t.contains(e) }.map { it to r } }.sortedByDescending { it.first.length }
}
private val SIMPLES: Map<String, Int> by lazy {
    MOTS.flatMap { (r, t) ->
        EXPR.sortedByDescending { it.length }.fold(" $t ") { a, e -> a.replace(" $e ", " ") }.trim().split(" ").filter { it.length > 1 }.map { it to r }
    }.reversed().toMap()
}
private val EXPR = listOf(
    "pomme de terre", "pain au chocolat", "galette des rois", "pain de mie", "steak hache", "foie gras", "fruits de mer", "creme fraiche",
    "petit suisse", "fromage blanc", "creme dessert", "pois chiche", "thon en boite", "pate a tartiner", "gateau sec", "corn flakes",
    "eau gazeuse", "ice tea", "poisson pane", "legumes surgeles", "creme glacee", "brosse a dents", "gel douche", "coton tige",
    "mousse a raser", "creme hydratante", "serviette hygienique", "protege slip", "papier toilette", "liquide vaisselle",
    "lave vaisselle", "sac poubelle", "essuie tout", "papier alu", "papier aluminium", "film alimentaire", "petit pot", "lait infantile",
    "haricot vert",
)

/** Rayon d'un article : les expressions d'abord, puis le premier mot reconnu (pluriels compris). */
fun rayon(texte: String): Int {
    val t = " " + simplifier(texte) + " "
    EXPRESSIONS.firstOrNull { (e, _) -> Regex(" ${e.replace(" ", "s? ")}s? ").containsMatchIn(t) }?.let { return it.second }
    for (m in t.trim().split(" ")) {
        SIMPLES[m]?.let { return it }
        val s = m.removeSuffix("s").removeSuffix("x")
        SIMPLES[s]?.let { return it }
    }
    return AUTRES
}

/** Range les articles à faire par rayon (ordre du magasin), sans toucher aux cochés. */
fun rangerParRayon(n: Note): Note {
    val a = n.aFaire.sortedWith(compareBy<Item>({ rayon(it.texte) }, { it.ordre }))
    val o = a.mapIndexed { i, it -> it.id to (i + 1).toDouble() }.toMap()
    return n.copy(items = trier(n.items.map { it.copy(ordre = o[it.id] ?: it.ordre) }))
}

/** Groupes par rayon si la liste est déjà rangée et compte au moins deux rayons connus, sinon null. */
fun groupesRayon(items: List<Item>): List<Pair<Int, List<Item>>>? {
    val g = mutableListOf<Pair<Int, MutableList<Item>>>()
    for (i in items) { val r = rayon(i.texte); if (g.lastOrNull()?.first == r) g.last().second += i else g += r to mutableListOf(i) }
    val connus = g.count { it.first != AUTRES }
    if (connus < 2 || g.map { it.first }.let { it != it.distinct() || it != it.sorted() }) return null
    return g
}

/** Le bouton « Ranger par rayon » vaut la peine s'il y a au moins deux rayons connus. */
fun rangeable(items: List<Item>) = items.map { rayon(it.texte) }.filter { it != AUTRES }.distinct().size >= 2
