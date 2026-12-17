package com.koala.koalanotes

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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

val Fond get() = if (Theme.clair) Color(0xFFF1F3F8) else Color(0xFF00071A)
val Fond2 get() = if (Theme.clair) Color(0xFFFFFFFF) else Color(0xFF0D1733)
val Fond3 get() = if (Theme.clair) Color(0xFFE3E7F0) else Color(0xFF1B2747)
val Encre get() = if (Theme.clair) Color(0xFF1B2233) else Color(0xFFF4F6FC)
val Doux get() = if (Theme.clair) Color(0xFF5A6377) else Color(0xFFB7C0D8)
val Sombre = Color(0xFF0B0F1A)
val Jaune = Color(0xFFFFCC00)
val Bleu get() = if (Theme.clair) Color(0xFF2268C4) else Color(0xFF5AA9FF)
/** Le jaune est illisible en texte sur fond clair. */
val Accent get() = if (Theme.clair) Color(0xFF8A6400) else Jaune
val Vert get() = if (Theme.clair) Color(0xFF1E7F55) else Color(0xFF4CC38A)
val Rouge get() = if (Theme.clair) Color(0xFFC62F2F) else Color(0xFFFF7B7B)

data class Teinte(val nom: String, val sombre: Color, val clair: Color, val vif: Color)
val TEINTES = listOf(
    Teinte("Aucune", Color(0xFF0D1733), Color(0xFFFFFFFF), Color(0xFF5B6B90)),
    Teinte("Jaune", Color(0xFF3D3208), Color(0xFFFFF1B8), Color(0xFFFFCC00)),
    Teinte("Orange", Color(0xFF45260E), Color(0xFFFFDFC2), Color(0xFFFF9F43)),
    Teinte("Rouge", Color(0xFF45181D), Color(0xFFFFD6D6), Color(0xFFFF6B6B)),
    Teinte("Rose", Color(0xFF431A33), Color(0xFFFFD9EA), Color(0xFFFF7EB6)),
    Teinte("Violet", Color(0xFF2E1F4F), Color(0xFFE9DCFF), Color(0xFFB57BFF)),
    Teinte("Bleu", Color(0xFF12325A), Color(0xFFD5E8FF), Color(0xFF5AA9FF)),
    Teinte("Vert", Color(0xFF123B2A), Color(0xFFD3F2E1), Color(0xFF4CC38A)),
)
fun teinte(i: Int) = TEINTES.getOrElse(i) { TEINTES[0] }
fun couleurStatut(s: Int): Color = when (s) { 1 -> if (Theme.clair) Color(0xFFB35C00) else Color(0xFFFFB454); 2 -> Bleu; RECU -> Vert; else -> Doux }
fun fondNote(i: Int) = teinte(i).let { if (Theme.clair) it.clair else it.sombre }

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
        content = content,
    )
}

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

@Composable
fun Logo(taille: Int = 22) = Row(verticalAlignment = Alignment.CenterVertically) {
    Image(
        painterResource(R.drawable.logo), null,
        Modifier.size((taille * 1.7f).dp).clip(RoundedCornerShape((taille * 0.4f).dp)).background(Color(0xFF0B2048)),
    )
    Spacer(Modifier.width((taille * 0.4f).dp))
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Bleu)) { append("Koala") }
            withStyle(SpanStyle(color = Accent)) { append("notes") }
        },
        fontWeight = FontWeight.Black, fontSize = taille.sp,
    )
}

@Composable
fun Icone(res: Int, texte: String?, couleur: Color = Encre, taille: Int = 24) =
    Icon(painterResource(res), texte, Modifier.size(taille.dp), tint = couleur)

@Composable
fun BarreTitre(titre: String, onBack: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = Encre) }
    Text(titre, color = Encre, fontWeight = FontWeight.Black, fontSize = 20.sp)
}

@Composable
fun Choix(texte: String, choisi: Boolean, modifier: Modifier = Modifier, icone: Int? = null, onClick: () -> Unit) = Row(
    modifier.clip(RoundedCornerShape(50)).background(if (choisi) Jaune else Fond2)
        .border(1.dp, if (choisi) Jaune else Fond3, RoundedCornerShape(50))
        .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
) {
    if (icone != null) { Icone(icone, null, if (choisi) Sombre else Doux, 16); Spacer(Modifier.width(6.dp)) }
    Text(texte, color = if (choisi) Sombre else Encre, fontWeight = if (choisi) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, maxLines = 1)
}

@Composable
fun Confirmer(titre: String, texte: String, ok: String, onOk: () -> Unit, onNon: () -> Unit) = AlertDialog(
    onDismissRequest = onNon, containerColor = Fond2,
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
        Logo(34)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            email, { email = it }, label = { Text("Ton adresse e-mail") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            pass, { pass = it }, label = { Text("Ton mot de passe") }, singleLine = true,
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
    Logo(30)
    Spacer(Modifier.height(36.dp))
    Text("À qui est ce compte ?", color = Encre, fontWeight = FontWeight.Black, fontSize = 22.sp)
    Spacer(Modifier.height(28.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Who.entries.forEach { w ->
            Column(
                Modifier.clip(RoundedCornerShape(20.dp)).background(Fond2).clickable { onPick(w) }.padding(24.dp),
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
