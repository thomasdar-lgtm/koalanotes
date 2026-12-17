package com.koala.koalanotes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Typography
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Apparence, propre à chaque téléphone. */
object Theme {
    /** "sombre", "clair" ou "auto" */
    var mode by mutableStateOf("sombre")
    var clair by mutableStateOf(false)
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("theme", Context.MODE_PRIVATE)
    fun charger(ctx: Context) { mode = prefs(ctx).getString("mode", "sombre") ?: "sombre" }
    fun changer(ctx: Context, m: String) { mode = m; prefs(ctx).edit().putString("mode", m).apply() }
}

val Fond get() = if (Theme.clair) Color(0xFFF8F2E6) else Color(0xFF030C22)
val Fond2 get() = if (Theme.clair) Color(0xFFFFFDF9) else Color(0xFF0D1C40)
val Fond3 get() = if (Theme.clair) Color(0xFFEBE2D0) else Color(0xFF1C2F5C)
val Encre get() = if (Theme.clair) Color(0xFF14203A) else Color(0xFFF6F8FE)
val Doux get() = if (Theme.clair) Color(0xFF5A6277) else Color(0xFFAFBCDA)
/** Texte secondaire posé sur une note colorée. */
val Discret get() = Encre.copy(alpha = 0.76f)
/** Voile léger : encadrés posés sur une note colorée. */
val Voile get() = if (Theme.clair) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.07f)
val Trait get() = if (Theme.clair) Color(0xFF14203A).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.11f)
val Sombre = Color(0xFF0B1226)
val Jaune = Color(0xFFFFC61A)
val Bleu get() = if (Theme.clair) Color(0xFF1463B8) else Color(0xFF3DB2FF)
/** Le jaune est illisible en texte sur fond clair. */
val Accent get() = if (Theme.clair) Color(0xFF8A5A00) else Jaune
val Vert get() = if (Theme.clair) Color(0xFF12774E) else Color(0xFF45D199)
val Rouge get() = if (Theme.clair) Color(0xFFC02B35) else Color(0xFFFF7F86)

val Corps = FontFamily(
    Font(R.font.nunito_400, FontWeight.Normal), Font(R.font.nunito_600, FontWeight.SemiBold),
    Font(R.font.nunito_800, FontWeight.Bold), Font(R.font.nunito_900, FontWeight.Black),
)
val Titres = FontFamily(Font(R.font.raleway_900, FontWeight.Black))

/** Deux tons par couleur (haut et bas de la note) et le ton vif du coin corné. */
data class Teinte(val nom: String, val sombre: Color, val sombre2: Color, val clair: Color, val clair2: Color, val vif: Color)
val TEINTES = listOf(
    Teinte("Aucune", Color(0xFF13264F), Color(0xFF0C1A3B), Color(0xFFFFFEFB), Color(0xFFFDF8EE), Color(0xFF5F77AD)),
    Teinte("Jaune", Color(0xFF6E5100), Color(0xFF493500), Color(0xFFFFF2B3), Color(0xFFFFE681), Color(0xFFFFC61A)),
    Teinte("Orange", Color(0xFF7D3E0C), Color(0xFF562806), Color(0xFFFFE2C4), Color(0xFFFFCD9B), Color(0xFFFF9838)),
    Teinte("Rouge", Color(0xFF7C202D), Color(0xFF54121D), Color(0xFFFFDCDC), Color(0xFFFFC2C4), Color(0xFFFF646E)),
    Teinte("Rose", Color(0xFF762351), Color(0xFF501436), Color(0xFFFFDDED), Color(0xFFFFC3DF), Color(0xFFFF74B4)),
    Teinte("Violet", Color(0xFF48328E), Color(0xFF302064), Color(0xFFE9DFFF), Color(0xFFD6C5FF), Color(0xFFA97CFF)),
    Teinte("Bleu", Color(0xFF0F4E93), Color(0xFF0A3567), Color(0xFFD8ECFF), Color(0xFFB9DCFF), Color(0xFF3DB2FF)),
    Teinte("Vert", Color(0xFF0E5F47), Color(0xFF083F2F), Color(0xFFD5F5E5), Color(0xFFB3E9CE), Color(0xFF3CCB91)),
)
fun teinte(i: Int) = TEINTES.getOrElse(i) { TEINTES[0] }
fun pinceauNote(i: Int) = teinte(i).let { Brush.verticalGradient(if (Theme.clair) listOf(it.clair, it.clair2) else listOf(it.sombre, it.sombre2)) }
fun couleurStatut(s: Int): Color = when (s) { 1 -> if (Theme.clair) Color(0xFFB0560A) else Color(0xFFFFB765); 2 -> if (Theme.clair) Bleu else Color(0xFF74D8FF); RECU -> if (Theme.clair) Vert else Color(0xFF7BEBA9); else -> if (Theme.clair) Color(0xFF6A43B3) else Color(0xFFCDB0FF) }

/** Fond de l'appli : bleu nuit du logo, avec une lueur en haut. */
fun Modifier.fondAppli(): Modifier = this.background(Fond).drawBehind {
    drawRect(Brush.radialGradient(
        listOf(if (Theme.clair) Color(0xFFFFE9A8).copy(alpha = 0.75f) else Color(0xFF0F4A9E).copy(alpha = 0.60f), Color.Transparent),
        center = Offset(size.width * 0.15f, 0f), radius = size.width * 1.15f,
    ))
}

/** Papier à points, très discret, derrière le texte d'une note. */
fun Modifier.papier(): Modifier = drawWithCache {
    val pas = 22.dp.toPx(); val w = size.width; val h = size.height; val pts = buildList { var y = pas; while (y < h) { var x = pas; while (x < w) { add(Offset(x, y)); x += pas }; y += pas } }
    val c = Encre.copy(alpha = if (Theme.clair) 0.10f else 0.07f)
    onDrawBehind { drawPoints(pts, PointMode.Points, c, 1.6.dp.toPx(), StrokeCap.Round) }
}

/** Feuille arrondie dont le coin bas droit est corné. */
class FormePage(private val rayon: Dp, private val pli: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val r = rayon.toPx().coerceAtMost(size.minDimension / 2); val p = pli.toPx().coerceAtMost(size.minDimension / 2)
        Outline.Generic(Path().apply {
            moveTo(r, 0f); lineTo(size.width - r, 0f); quadraticTo(size.width, 0f, size.width, r)
            lineTo(size.width, size.height - p); lineTo(size.width - p, size.height)
            lineTo(r, size.height); quadraticTo(0f, size.height, 0f, size.height - r)
            lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); close()
        })
    }
}
fun Modifier.coinCorne(couleur: Color, pli: Dp): Modifier = drawBehind {
    val p = pli.toPx(); val w = size.width; val h = size.height; val r = p * 0.28f
    drawPath(Path().apply { moveTo(w, h - p); lineTo(w - p + r, h - p); quadraticTo(w - p, h - p, w - p, h - p + r); lineTo(w - p, h); close() }, couleur)
}

/** Léger enfoncement au toucher. */
@Composable
fun Modifier.rebond(source: InteractionSource): Modifier {
    val appui by source.collectIsPressedAsState()
    val e by animateFloatAsState(if (appui) 0.96f else 1f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "appui")
    return graphicsLayer { scaleX = e; scaleY = e }
}

@Composable
fun KoalanotesTheme(content: @Composable () -> Unit) {
    val systeme = isSystemInDarkTheme()
    val c = when (Theme.mode) { "clair" -> true; "auto" -> !systeme; else -> false }
    if (Theme.clair != c) Theme.clair = c
    MaterialTheme(
        colorScheme = if (c) lightColorScheme(
            primary = Accent, onPrimary = Color.White, secondary = Bleu, background = Fond, onBackground = Encre,
            surface = Fond2, onSurface = Encre, surfaceVariant = Fond3, onSurfaceVariant = Doux,
            surfaceContainer = Fond2, surfaceContainerHigh = Fond2, surfaceContainerHighest = Fond3, outline = Doux, error = Rouge,
        ) else darkColorScheme(
            primary = Jaune, onPrimary = Sombre, secondary = Bleu, background = Fond, onBackground = Encre,
            surface = Fond2, onSurface = Encre, surfaceVariant = Fond3, onSurfaceVariant = Doux,
            surfaceContainer = Fond2, surfaceContainerHigh = Fond2, surfaceContainerHighest = Fond3, outline = Doux, error = Rouge,
        ),
        typography = Typo, content = content,
    )
}

private val Base = Typography()
private fun TextStyle.corps() = copy(fontFamily = Corps, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified)
private val Typo = Typography(
    bodyLarge = Base.bodyLarge.corps(), bodyMedium = Base.bodyMedium.corps(), bodySmall = Base.bodySmall.corps(),
    labelLarge = Base.labelLarge.corps(), labelMedium = Base.labelMedium.corps(), labelSmall = Base.labelSmall.corps(),
    titleLarge = Base.titleLarge.corps(), titleMedium = Base.titleMedium.corps(), headlineSmall = Base.headlineSmall.corps(),
)

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

@Composable
fun Marque(taille: Int) = Text(
    buildAnnotatedString {
        withStyle(SpanStyle(color = if (Theme.clair) Encre else Color.White)) { append("Koala") }
        withStyle(SpanStyle(color = if (Theme.clair) Bleu else Jaune)) { append("notes") }
    },
    fontFamily = Titres, fontWeight = FontWeight.Black, fontSize = taille.sp,
)

@Composable
fun Logo(taille: Int = 22) = Row(verticalAlignment = Alignment.CenterVertically) {
    Image(painterResource(R.drawable.logo), null, Modifier.size((taille * 2f).dp))
    Spacer(Modifier.width((taille * 0.5f).dp))
    Marque(taille)
}

/** Grand logo des écrans d'accueil. */
@Composable
fun GrandLogo(taille: Int = 150) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Image(painterResource(R.drawable.logo), null, Modifier.size(taille.dp))
    Spacer(Modifier.height(16.dp))
    Marque(32)
}

/** Tuile d'étape d'un achat : cadre et dessin de la couleur de l'étape. */
@Composable
fun Pastille(statut: Int, taille: Int, modifier: Modifier = Modifier) {
    val c by animateColorAsState(couleurStatut(statut), label = "statut")
    val forme = RoundedCornerShape((taille * 0.30f).dp)
    Box(
        modifier.size(taille.dp).clip(forme).background(if (Theme.clair) Color.White.copy(alpha = 0.8f) else Color(0xFF050F29).copy(alpha = 0.72f))
            .background(c.copy(alpha = 0.10f)).border((if (taille < 28) 1.4f else 1.8f).dp, c, forme),
        contentAlignment = Alignment.Center,
    ) {
        Icone(listOf(R.drawable.ic_panier_petit, R.drawable.ic_attente_petit, R.drawable.ic_camion_petit, R.drawable.ic_recu_petit)[statut.coerceIn(0, RECU)], null, c, (taille * 0.72f).toInt())
    }
}

/** Case à cocher animée. */
@Composable
fun Case(fait: Boolean, taille: Int, modifier: Modifier = Modifier) {
    val e by animateFloatAsState(if (fait) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "case")
    Box(
        modifier.size(taille.dp).clip(RoundedCornerShape((taille * 0.32f).dp)).background(if (fait) Vert else Color.Transparent)
            .border((taille * 0.09f).dp, if (fait) Vert else Discret, RoundedCornerShape((taille * 0.32f).dp)),
        contentAlignment = Alignment.Center,
    ) { if (fait) Icon(Icons.Filled.Check, null, Modifier.size((taille * 0.78f).dp).graphicsLayer { scaleX = e; scaleY = e }, tint = if (Theme.clair) Color.White else Sombre) }
}

/** Avancement : une seule barre verte, ou un segment par étape pour les achats. */
@Composable
fun Progression(n: Note, modifier: Modifier = Modifier) {
    val l = n.items.filter { it.texte.isNotBlank() }
    if (l.isEmpty()) return
    val parts = if (n.suivi) listOf(RECU, 2, 1).map { s -> couleurStatut(s) to l.count { it.statut == s } } else listOf(Vert to l.count { it.fait })
    Row(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Encre.copy(alpha = 0.14f)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        parts.filter { it.second > 0 }.forEach { (c, k) -> Box(Modifier.weight(k.toFloat()).fillMaxHeight().background(c)) }
        val reste = l.size - parts.sumOf { it.second }
        if (reste > 0) Spacer(Modifier.weight(reste.toFloat()))
    }
}

/** Menu qui glisse depuis le bas. `fermer` joue l'animation puis exécute la suite. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Feuille(titre: String, onFermer: () -> Unit, contenu: @Composable ColumnScope.(fermer: (() -> Unit) -> Unit) -> Unit) {
    val etat = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var enCours by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onFermer, sheetState = etat, containerColor = Fond2, contentColor = Encre,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), dragHandle = { BottomSheetDefaults.DragHandle(color = Doux.copy(alpha = 0.5f)) },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            Text(titre, fontSize = 21.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            contenu { suite -> if (!enCours) { enCours = true; scope.launch { etat.hide() }.invokeOnCompletion { suite() } } }
        }
    }
}

/** Bouton rond discret des barres du haut. */
@Composable
fun BoutonRond(onClick: () -> Unit, contenu: @Composable () -> Unit) = Box(
    Modifier.size(44.dp).clip(CircleShape).background(Voile).border(1.dp, Trait, CircleShape).clickable { onClick() }, contentAlignment = Alignment.Center,
) { contenu() }

@Composable
fun Icone(res: Int, texte: String?, couleur: Color = Encre, taille: Int = 24) =
    Icon(painterResource(res), texte, Modifier.size(taille.dp), tint = couleur)

@Composable
fun BarreTitre(titre: String, onBack: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    BoutonRond(onBack) { Icone(R.drawable.ic_retour, "Retour", Encre, 26) }
    Spacer(Modifier.width(14.dp))
    Text(titre, color = Encre, fontFamily = Titres, fontWeight = FontWeight.Black, fontSize = 23.sp)
}

@Composable
fun Choix(texte: String, choisi: Boolean, modifier: Modifier = Modifier, icone: Int? = null, onClick: () -> Unit) {
    val fond by animateColorAsState(if (choisi) Jaune else Voile, label = "fond")
    Row(
        modifier.clip(CircleShape).background(fond).border(1.dp, if (choisi) Jaune else Trait, CircleShape)
            .clickable { onClick() }.padding(horizontal = 15.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icone != null) { Icone(icone, null, if (choisi) Sombre else Encre, 20); Spacer(Modifier.width(6.dp)) }
        Text(texte, color = if (choisi) Sombre else Encre, fontWeight = if (choisi) FontWeight.Bold else FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun Confirmer(titre: String, texte: String, ok: String, onOk: () -> Unit, onNon: () -> Unit) = AlertDialog(
    onDismissRequest = onNon, containerColor = Fond2, shape = RoundedCornerShape(28.dp),
    title = { Text(titre, color = Encre, fontWeight = FontWeight.Bold) },
    text = { Text(texte, color = Doux, fontSize = 15.sp) },
    confirmButton = { TextButton(onClick = onOk) { Text(ok, fontWeight = FontWeight.Bold) } },
    dismissButton = { TextButton(onClick = onNon) { Text("Annuler", color = Doux) } },
)

@Composable
fun LoginScreen(repo: Repo, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GrandLogo()
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            email, { email = it }, shape = RoundedCornerShape(18.dp), label = { Text("Ton adresse e-mail") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            pass, { pass = it }, shape = RoundedCornerShape(18.dp), label = { Text("Ton mot de passe") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val r = runCatching { repo.signIn(email, pass) }
                    busy = false
                    r.onSuccess { onDone() }.onFailure {
                        val m = (it.message ?: "").lowercase()
                        toast(ctx, when {
                            "network" in m -> "Pas de connexion Internet"
                            "password" in m || "credential" in m || "no user" in m -> "E-mail ou mot de passe incorrect"
                            else -> "Connexion impossible : ${it.message}"
                        })
                    }
                }
            },
            enabled = !busy && email.isNotBlank() && pass.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text("Se connecter", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(Modifier.height(16.dp))
        Text("Chacun son compte : c'est ce qui garde tes notes privées.", color = Doux, fontSize = 13.sp)
    }
}

@Composable
fun WhoScreen(onPick: (Who) -> Unit) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
) {
    GrandLogo()
    Spacer(Modifier.height(36.dp))
    Text("À qui est ce compte ?", color = Encre, fontWeight = FontWeight.Black, fontSize = 22.sp)
    Spacer(Modifier.height(28.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Who.entries.forEach { w ->
            Column(
                Modifier.clip(RoundedCornerShape(26.dp)).background(Fond2).border(1.dp, Trait, RoundedCornerShape(26.dp)).clickable { onPick(w) }.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(Jaune), contentAlignment = Alignment.Center) {
                    Text(w.label.take(1), color = Sombre, fontWeight = FontWeight.Black, fontSize = 28.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(w.label, color = Encre, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
    }
}

@Composable
fun CrashScreen(texte: String, onRetry: () -> Unit) {
    val ctx = LocalContext.current
    val upd = remember { UpdateState() }
    LaunchedEffect(Unit) { upd.info = runCatching { Updater.check() }.getOrNull() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Logo(22)
        Spacer(Modifier.height(10.dp))
        UpdateBanner(upd)
        Text("L'appli a planté", color = Rouge, fontWeight = FontWeight.Black, fontSize = 20.sp)
        Text("Copie le rapport et envoie-le à Claude.", color = Doux, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                ctx.getSystemService(android.content.ClipboardManager::class.java)
                    ?.setPrimaryClip(android.content.ClipData.newPlainText("Koalanotes", texte))
                toast(ctx, "Rapport copié")
            }) { Text("Copier le rapport", fontWeight = FontWeight.Bold) }
            OutlinedButton(onClick = onRetry) { Text("Relancer") }
        }
        Spacer(Modifier.height(12.dp))
        Text(texte, color = Encre, fontSize = 11.sp, modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()))
    }
}
