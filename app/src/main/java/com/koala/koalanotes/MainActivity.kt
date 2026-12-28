package com.koala.koalanotes

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Accueil : Screen
    data class Edition(val note: Note, val nouvelle: Boolean, val dictee: Boolean = false) : Screen
    data object Dictee : Screen
    data class Apercu(val cmd: Commande, val brut: String) : Screen
    data class Reflexion(val brut: String, val regles: Commande) : Screen
    data object Reglages : Screen
    data object Corbeille : Screen
    data object Lecture : Screen
    data class Envoi(val p: Partage) : Screen
}

class MainActivity : ComponentActivity() {
    /** Demande venue du widget : (action, id). */
    private var demande by mutableStateOf<Pair<String, String>?>(null)

    /** Texte reçu d'une autre appli. */
    private var partage by mutableStateOf<Partage?>(null)

    /** Image reçue d'une autre appli, à lire. */
    private var image by mutableStateOf<android.net.Uri?>(null)

    private fun lire(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND && i.type?.startsWith("image/") == true) {
            @Suppress("DEPRECATION") val u = i.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
            if (u != null) { image = u; i.action = null; return }
        }
        lirePartage(i)?.let { partage = it; i?.action = null; return }
        val a = i?.getStringExtra("action") ?: return
        demande = a to i.getStringExtra("id").orEmpty()
        i.removeExtra("action")
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); lire(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(TRANSPARENT), SystemBarStyle.dark(TRANSPARENT))
        Theme.charger(this)
        val crash = java.io.File(filesDir, "crash.txt")
        val ancien = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { crash.writeText("Koalanotes ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}\n\n" + e.stackTraceToString()) }
            ancien?.uncaughtException(t, e)
        }
        if (crash.exists()) {
            val texte = runCatching { crash.readText() }.getOrDefault("")
            setContent { KoalanotesTheme { Surface(Modifier.fillMaxSize(), color = Fond) { CrashScreen(texte) { crash.delete(); recreate() } } } }
            return
        }
        if (savedInstanceState == null) lire(intent)
        val repo = Repo.get(this)
        repo.listen()
        setContent {
            KoalanotesTheme {
                val clair = Theme.clair
                LaunchedEffect(clair) {
                    val s = if (clair) SystemBarStyle.light(TRANSPARENT, TRANSPARENT) else SystemBarStyle.dark(TRANSPARENT)
                    this@MainActivity.enableEdgeToEdge(s, s)
                }
                Surface(Modifier.fillMaxSize(), color = Fond) { App(repo, demande, { demande = null }, partage, { partage = null }, image) { image = null } }
            }
        }
    }
}

@Composable
fun App(repo: Repo, demande: Pair<String, String>?, onDemandeFaite: () -> Unit, partage: Partage? = null, onPartageFait: () -> Unit = {}, image: android.net.Uri? = null, onImageFaite: () -> Unit = {}) {
    var signedIn by remember { mutableStateOf(repo.signedIn) }
    var moiEtat by remember { mutableStateOf(repo.moi) }
    if (!signedIn) { Box(Modifier.fondAppli()) { LoginScreen(repo) { signedIn = true } }; return }
    val moi = moiEtat
    if (moi == null) { Box(Modifier.fondAppli()) { WhoScreen { repo.moi = it; moiEtat = it } }; return }

    val state by repo.state.collectAsState()
    var screen by remember { mutableStateOf<Screen>(Screen.Accueil) }
    var filtre by remember { mutableStateOf<Filtre>(Filtre.Toutes) }
    var recherche by remember { mutableStateOf("") }
    var jetee by remember { mutableStateOf<Note?>(null) }
    LaunchedEffect(jetee) { if (jetee != null) { delay(7000); jetee = null } }
    val upd = remember { UpdateState() }
    LaunchedEffect(Unit) { upd.info = runCatching { Updater.check() }.getOrNull() }

    // Colis de Koalacolis : relus à chaque retour dans l'appli et dès qu'ils changent
    val ctx = LocalContext.current
    var colis by remember { mutableStateOf<List<Colis>?>(null) }
    var relire by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { relire++ }
    LaunchedEffect(relire) { colis = withContext(Dispatchers.IO) { Koalacolis.lire(ctx) } }
    DisposableEffect(colis != null) {
        val o = object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(selfChange: Boolean) { relire++ } }
        if (colis != null) runCatching { ctx.contentResolver.registerContentObserver(Koalacolis.URI, true, o) }
        onDispose { runCatching { ctx.contentResolver.unregisterContentObserver(o) } }
    }
    LaunchedEffect(colis, state.notes, state.loaded) {
        val c = colis
        if (state.loaded && !c.isNullOrEmpty()) state.actives.forEach { n -> repo.modifier(n, appliquerColis(n, c)) }
    }

    fun noteDictee(t: String) {
        // Enregistrée tout de suite : rien ne se perd si on quitte l'appli
        val n = Note(nouvelId("n"), repo.uid, moi.id, texte = t, creeLe = System.currentTimeMillis())
        repo.creer(n)
        screen = Screen.Edition(n, false, dictee = true)
    }
    fun executer(cmd: Commande) {
        val maintenant = System.currentTimeMillis()
        val cible = if (cmd.type == Commande.Type.AJOUT) trouverListe(state.actives, cmd.cible) else null
        when {
            cible != null -> {
                var a: Note = cible
                cmd.items.forEach { a = ajouterItem(a, it).first }
                // Seule la personne qui a créé la note peut changer son partage
                a = a.copy(couleur = cmd.couleur ?: a.couleur, epingle = a.epingle || cmd.epingle, partage = if (cible.owner == repo.uid) a.partage || cmd.partage else a.partage)
                repo.modifier(cible, a)
                screen = Screen.Edition(a, false)
            }
            cmd.type == Commande.Type.NOTE -> {
                val n = Note(nouvelId("n"), repo.uid, moi.id, cmd.titre, cmd.texte, couleur = cmd.couleur ?: 0, partage = cmd.partage, epingle = cmd.epingle, creeLe = maintenant)
                repo.creer(n)
                screen = Screen.Edition(n, false, dictee = cmd.texte.isNotBlank())
            }
            else -> {
                val n = Note(
                    nouvelId("n"), repo.uid, moi.id, if (cmd.type == Commande.Type.AJOUT) majuscule(cmd.cible) else cmd.titre, liste = true,
                    items = cmd.items.mapIndexed { i, x -> Item(nouvelId(), x, false, i + 1.0) }.ifEmpty { listOf(Item(nouvelId(), ordre = 1.0)) },
                    couleur = cmd.couleur ?: 0, partage = cmd.partage, epingle = cmd.epingle, creeLe = maintenant,
                )
                repo.creer(n)
                screen = Screen.Edition(n, false)
            }
        }
    }

    fun nouvelle(liste: Boolean) {
        val n = Note(
            nouvelId("n"), repo.uid, moi.id, liste = liste, creeLe = System.currentTimeMillis(),
            items = if (liste) listOf(Item(nouvelId(), ordre = 1.0)) else emptyList(),
            tags = (filtre as? Filtre.Tag)?.let { listOf(it.nom) } ?: emptyList(),
        )
        screen = Screen.Edition(n, true)
    }
    fun jeter(n: Note) { repo.modifier(n.copy(corbeille = 0), n.copy(corbeille = System.currentTimeMillis())); jetee = n; screen = Screen.Accueil }

    val portee = androidx.compose.runtime.rememberCoroutineScope()
    val lireImage: (android.net.Uri) -> Unit = { uri ->
        screen = Screen.Lecture
        portee.launch {
            val t = runCatching { lirePhoto(ctx, uri) }.getOrNull()
            if (screen == Screen.Lecture) {
                if (t.isNullOrBlank()) { toast(ctx, "Je n'ai pas trouvé de texte sur cette image"); screen = Screen.Accueil }
                else screen = Screen.Envoi(Partage("", t, photo = true))
            }
        }
    }
    var photoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        photoUri?.let { if (ok) lireImage(it) }
    }
    val galerie = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { u ->
        u?.let(lireImage)
    }
    LaunchedEffect(image) { image?.let { lireImage(it); onImageFaite() } }
    LaunchedEffect(partage) { if (partage != null) { screen = Screen.Envoi(partage); onPartageFait() } }
    LaunchedEffect(demande, state.loaded) {
        when (demande?.first) {
            "note" -> { nouvelle(false); onDemandeFaite() }
            "liste" -> { nouvelle(true); onDemandeFaite() }
            "vocal" -> { screen = Screen.Dictee; onDemandeFaite() }
            "accueil" -> { if (screen !is Screen.Edition) screen = Screen.Accueil; onDemandeFaite() }
            "ouvrir" -> if (state.loaded) {
                state.actives.firstOrNull { it.id == demande.second }?.let { screen = Screen.Edition(it, false) }
                onDemandeFaite()
            }
        }
    }

    val grille = rememberLazyStaggeredGridState()
    AnimatedContent(
        screen, label = "écran",
        contentKey = { if (it is Screen.Edition) it.note.id else it.toString() },
        transitionSpec = {
            if (targetState == Screen.Accueil) fadeIn(tween(200)) togetherWith (fadeOut(tween(180)) + scaleOut(tween(200), 0.94f))
            else (fadeIn(tween(200)) + scaleIn(tween(220), 0.94f)) togetherWith fadeOut(tween(160))
        },
    ) { s -> when (s) {
        Screen.Accueil -> {
            BackHandler(recherche.isNotEmpty() || filtre != Filtre.Toutes) { recherche = ""; filtre = Filtre.Toutes }
            HomeScreen(
                state, moi, upd, filtre, { filtre = it }, recherche, { recherche = it },
                onOuvrir = { screen = Screen.Edition(it, false) }, onNouvelle = { nouvelle(it) }, onVocal = { screen = Screen.Dictee },
                onPhoto = { cam ->
                    if (cam) {
                        val f = java.io.File(ctx.cacheDir, "photos").apply { mkdirs() }.resolve("papier.jpg")
                        val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                        photoUri = u
                        runCatching { camera.launch(u) }.onFailure { toast(ctx, "Aucune appli photo trouvée") }
                    } else galerie.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onModifier = { a, b -> repo.modifier(a, b) }, onCorbeille = { jeter(it) },
                onReglages = { screen = Screen.Reglages }, onRelancer = { repo.relancer() },
                grille = grille, annuler = jetee?.let { n -> { repo.modifier(n.copy(corbeille = 1), n.copy(corbeille = 0)); jetee = null } },
            )
        }
        is Screen.Edition -> key(s.note.id) {
            EditorScreen(
                s.note, s.nouvelle, state.actives.firstOrNull { it.id == s.note.id }, moi, s.note.owner == repo.uid, state.tags,
                onCreer = { repo.creer(it) }, onModifier = { a, b -> repo.modifier(a, b) }, onSupprimer = { repo.supprimer(it) },
                onCorbeille = { jeter(it) }, onBack = { if (screen == s) screen = Screen.Accueil }, colis = colis,
                corriger = if (s.dictee) ({ t, etape -> Correcteur.corriger(ctx, t, etape) }) else null,
            )
        }
        Screen.Dictee -> DicteeScreen(
            onTerminer = { t ->
                val cmd = comprendre(t)
                when {
                    (if (cmd.instruction) aDetailler(cmd) else ressembleACommande(t)) && t.length < 600 -> screen = Screen.Reflexion(t, cmd)
                    cmd.instruction -> screen = Screen.Apercu(cmd, t)
                    else -> noteDictee(cmd.texte)
                }
            },
            onAnnuler = { screen = Screen.Accueil },
        )
        is Screen.Reflexion -> {
            LaunchedEffect(s) {
                val r = choisir(s.regles, AssistantIA.comprendre(s.brut))
                if (screen == s) { if (r.instruction) screen = Screen.Apercu(r, s.brut) else noteDictee(r.texte) }
            }
            ReflexionVue()
        }
        is Screen.Apercu -> ApercuScreen(
            s.cmd, if (s.cmd.type == Commande.Type.AJOUT) trouverListe(state.actives, s.cmd.cible) else null, moi,
            onCreer = { executer(s.cmd) }, onSimple = { noteDictee(mettreEnForme(s.brut)) }, onAnnuler = { screen = Screen.Accueil },
        )
        Screen.Reglages -> ReglagesScreen(
            moi, upd, state.corbeille.size, repo.widgetPrivees, { repo.widgetPrivees = it },
            onCorbeille = { screen = Screen.Corbeille }, onExporter = { repo.exporter() }, onImporter = { repo.importer(it) },
            onSignOut = { repo.signOut(); moiEtat = null; signedIn = false }, onBack = { screen = Screen.Accueil },
        )
        is Screen.Envoi -> EnvoiScreen(
            s.p, state.actives,
            onNouvelle = {
                val n = Note(nouvelId("n"), repo.uid, moi.id, s.p.titre, s.p.texte, creeLe = System.currentTimeMillis())
                repo.creer(n); screen = Screen.Edition(n, false)
            },
            onAjouter = { n -> val a = ajouterTexte(n, s.p); repo.modifier(n, a); screen = Screen.Edition(a, false) },
            onAnnuler = { screen = Screen.Accueil },
        )
        Screen.Lecture -> { BackHandler { screen = Screen.Accueil }; ReflexionVue("Je lis le papier…") }
        Screen.Corbeille -> CorbeilleScreen(
            state.corbeille, { repo.modifier(it, it.copy(corbeille = 0)) }, { l -> l.forEach { repo.supprimer(it) } }, { screen = Screen.Reglages },
        )
    } }
}
