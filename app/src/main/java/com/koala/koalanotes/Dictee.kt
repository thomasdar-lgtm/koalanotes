package com.koala.koalanotes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** Ajoute un morceau dicté à la suite du texte. */
fun ajouterDicte(texte: String, morceau: String): String {
    val m = morceau.trim()
    if (m.isEmpty()) return texte
    val t = texte.trimEnd()
    val maj = t.isEmpty() || t.last() in ".!?\n"
    val propre = if (maj) m.replaceFirstChar { it.uppercase() } else m
    return if (t.isEmpty()) propre else "$t $propre"
}

/** Reconnaissance vocale du téléphone. */
interface Moteur { fun ecouter(); fun arreter(); fun detruire() }

/**
 * Dictée longue : Android s'arrête à chaque pause, donc on relance l'écoute à la suite.
 * Après deux silences complets de suite, le micro se coupe tout seul.
 */
class Dictee(private val apres: (Long, () -> Unit) -> Unit, creer: (Dictee) -> Moteur) {
    var texte by mutableStateOf("")
    var partiel by mutableStateOf("")
    var ecoute by mutableStateOf(false)
    var erreur by mutableStateOf<String?>(null)
    /** Volume de la voix, de 0 à 1 (animation du micro). */
    var niveau by mutableStateOf(0f)
    private var silences = 0
    private var occupes = 0
    private var fini = false
    private val moteur = creer(this)

    val tout get() = ajouterDicte(texte, partiel)

    fun demarrer() { if (fini) return; erreur = null; silences = 0; occupes = 0; ecoute = true; moteur.ecouter() }
    private fun garder(s: String) { texte = ajouterDicte(texte, s); partiel = "" }
    fun pause() { garder(partiel); ecoute = false; moteur.arreter() }
    fun fermer() { fini = true; ecoute = false; moteur.detruire() }
    private fun relancer(ms: Long) = apres(ms) { if (ecoute && !fini) moteur.ecouter() }

    // Appelés par le moteur
    fun entendu(s: String) { if (!ecoute || fini) return; partiel = s }
    fun phrase(s: String) {
        if (!ecoute || fini) return
        if (s.isBlank() && partiel.isBlank()) { silence(); return }
        garder(s.ifBlank { partiel }); silences = 0; occupes = 0; relancer(50)
    }
    private fun silence() { if (++silences >= 2) pause() else relancer(50) }
    fun echec(code: Int) {
        if (!ecoute || fini) return
        val parle = partiel.isNotBlank()
        garder(partiel)
        when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (parle) { silences = 0; relancer(50) } else silence()
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT ->
                if (++occupes > 5) { pause(); erreur = "Le micro est occupé. Réessaie dans un instant." } else relancer(300)
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> { pause(); erreur = "La dictée a besoin d'Internet." }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { pause(); erreur = "Le micro n'est pas autorisé." }
            else -> { pause(); erreur = "La dictée s'est arrêtée (code $code). Touche le micro pour reprendre." }
        }
    }
}

private class MoteurAndroid(private val ctx: Context, private val d: Dictee) : Moteur, RecognitionListener {
    private val sr: SpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(ctx).also { it.setRecognitionListener(this) }
    private val demande = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        .apply { if (Build.VERSION.SDK_INT >= 33) putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY) }

    override fun ecouter() { runCatching { sr.startListening(demande) }.onFailure { d.echec(SpeechRecognizer.ERROR_CLIENT) } }
    override fun arreter() { runCatching { sr.cancel() } }
    override fun detruire() { runCatching { sr.destroy() } }
    private fun texte(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
    override fun onPartialResults(b: Bundle?) { texte(b).let { if (it.isNotBlank()) d.entendu(it) } }
    override fun onResults(b: Bundle?) = d.phrase(texte(b))
    override fun onError(error: Int) = d.echec(error)
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) { d.niveau = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}

@Composable
fun DicteeScreen(onTerminer: (String) -> Unit, onAnnuler: () -> Unit) {
    val ctx = LocalContext.current
    val dispo = remember { SpeechRecognizer.isRecognitionAvailable(ctx) }
    if (!dispo) {
        DicteeVue("", "", false, "Aucun service de dictée sur ce téléphone. Utilise le micro du clavier dans une note.", null, {}, { onAnnuler() }, onAnnuler)
        return
    }
    val d = remember {
        val h = Handler(Looper.getMainLooper())
        Dictee({ ms, f -> h.postDelayed(f, ms) }) { MoteurAndroid(ctx, it) }
    }
    var refuse by remember { mutableStateOf(false) }
    var sorti by remember { mutableStateOf(false) }
    fun autorise() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> refuse = !ok; if (ok) d.demarrer() }
    fun demarrer() { if (autorise()) { refuse = false; d.demarrer() } else permission.launch(Manifest.permission.RECORD_AUDIO) }
    fun terminer() {
        if (sorti) return
        d.pause(); val t = d.texte
        sorti = true
        if (t.isBlank()) onAnnuler() else onTerminer(t)
    }
    LaunchedEffect(Unit) { demarrer() }
    DisposableEffect(Unit) { onDispose { d.fermer() } }
    // On quitte l'appli en pleine dictée : le texte est gardé et le micro coupé
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (d.tout.isNotBlank()) terminer() else d.pause() }
    BackHandler { terminer() }
    DicteeVue(
        d.texte, d.partiel, d.ecoute, if (refuse) "Autorise le micro pour dicter une note." else d.erreur,
        if (refuse) ({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) else null,
        { if (d.ecoute) d.pause() else demarrer() }, { terminer() }, { sorti = true; onAnnuler() }, d.niveau,
    )
}

@Composable
fun DicteeVue(
    texte: String, partiel: String, ecoute: Boolean, erreur: String?, onReglages: (() -> Unit)?,
    onMicro: () -> Unit, onTerminer: () -> Unit, onAnnuler: () -> Unit, niveau: Float = 0f,
) = Column(Modifier.fillMaxSize().fondAppli().safeDrawingPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("Note vocale", color = Encre, fontFamily = Titres, fontWeight = FontWeight.Black, fontSize = 24.sp, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(16.dp))
    val defile = rememberScrollState()
    LaunchedEffect(defile.maxValue) { defile.animateScrollTo(defile.maxValue) }
    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(defile)) {
        if (texte.isBlank() && partiel.isBlank()) Text(if (ecoute) "Parle, j'écris…" else "Touche le micro pour parler.", color = Doux, fontSize = 22.sp)
        else Text(
            buildAnnotatedString {
                append(texte)
                val suite = ajouterDicte(texte, partiel).removePrefix(texte.trimEnd())
                if (partiel.isNotBlank()) withStyle(SpanStyle(color = Doux)) { append(suite) }
            },
            color = Encre, fontSize = 22.sp, lineHeight = 32.sp,
        )
    }
    if (erreur != null) Text(erreur, color = Rouge, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
    if (onReglages != null) TextButton(onClick = onReglages) { Text("Ouvrir les autorisations", fontWeight = FontWeight.Bold) }
    Spacer(Modifier.height(12.dp))
    // Les anneaux suivent la voix
    val voix by animateFloatAsState(if (ecoute) 0.35f + niveau * 0.65f else 0f, spring(stiffness = 260f), label = "voix")
    Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r0 = 46.dp.toPx(); val r1 = size.minDimension / 2
            drawCircle(Jaune.copy(alpha = 0.14f), r0 + (r1 - r0) * voix)
            drawCircle(Jaune.copy(alpha = 0.26f), r0 + (r1 - r0) * voix * 0.55f)
        }
        Box(
            Modifier.size(92.dp).clip(CircleShape).background(if (ecoute) Brush.verticalGradient(listOf(Color(0xFFFFD84D), Color(0xFFFFBB00))) else SolidColor(Fond3))
                .clickable(onClickLabel = if (ecoute) "Pause" else "Dicter") { onMicro() },
            contentAlignment = Alignment.Center,
        ) { Icone(R.drawable.ic_micro, if (ecoute) "Mettre en pause" else "Dicter", if (ecoute) Sombre else Encre, 54) }
    }
    Text(if (ecoute) "J'écoute" else "En pause", color = if (ecoute) Accent else Doux, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 18.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onAnnuler, modifier = Modifier.weight(1f)) { Text("Annuler", color = Doux, fontSize = 16.sp) }
        Button(onClick = onTerminer, modifier = Modifier.weight(1f).height(52.dp)) { Text("Terminer", fontWeight = FontWeight.Black, fontSize = 16.sp) }
    }
}
