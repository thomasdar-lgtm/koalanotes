package com.koala.koalanotes

import android.content.Context
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.proofreading.Proofreader
import com.google.mlkit.genai.proofreading.ProofreaderOptions
import com.google.mlkit.genai.proofreading.Proofreading
import com.google.mlkit.genai.proofreading.ProofreadingRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed interface Correction {
    data class Faite(val texte: String) : Correction
    data object Indisponible : Correction
    data class Echec(val raison: String) : Correction
}

/** Le correcteur n'accepte que des textes courts : on découpe entre les phrases, sinon entre les mots. */
fun decouper(texte: String, max: Int = 400): List<String> {
    val l = mutableListOf<String>()
    fun ajouter(s: String) {
        if (l.isNotEmpty() && l.last().length + s.length <= max) l[l.lastIndex] = l.last() + s else l += s
    }
    Regex("[^.!?\\n]*[.!?\\n]*\\s*").findAll(texte).map { it.value }.filter { it.isNotEmpty() }.forEach { phrase ->
        if (phrase.length <= max) ajouter(phrase) else Regex("\\S+\\s*|\\s+").findAll(phrase).forEach { ajouter(it.value) }
    }
    return l
}

/** Refuse une « correction » qui réécrit, coupe ou invente : elle doit garder l'essentiel des mots. */
fun correctionPlausible(avant: String, apres: String): Boolean {
    fun mots(s: String) = normal(s).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    val a = mots(avant); val b = mots(apres)
    if (b.isEmpty()) return false
    if (a.size < 4) return b.size <= a.size + 2
    if (b.size < a.size * 0.7 || b.size > a.size * 1.4) return false
    val reste = b.toMutableList()
    return a.count { reste.remove(it) } >= a.size * 0.5
}

/** Correcteur de Google intégré au téléphone (Gemini Nano). Le texte n'est pas envoyé en ligne. */
object Correcteur {
    private var client: Proofreader? = null

    private fun client(ctx: Context) = client ?: Proofreading.getClient(
        ProofreaderOptions.builder(ctx.applicationContext)
            .setInputType(ProofreaderOptions.InputType.VOICE)
            .setLanguage(ProofreaderOptions.Language.FRENCH)
            .build(),
    ).also { client = it }

    private suspend fun telecharger(c: Proofreader): String? = suspendCancellableCoroutine { k ->
        c.downloadFeature(object : DownloadCallback {
            override fun onDownloadStarted(bytesToDownload: Long) {}
            override fun onDownloadProgress(totalBytesDownloaded: Long) {}
            override fun onDownloadCompleted() { if (k.isActive) k.resume(null) }
            override fun onDownloadFailed(e: GenAiException) { if (k.isActive) k.resume(e.message ?: "téléchargement impossible") }
        })
    }

    suspend fun corriger(ctx: Context, texte: String, etape: (String) -> Unit): Correction = try {
        val c = client(ctx)
        val statut = c.checkFeatureStatus().await()
        if (statut == FeatureStatus.UNAVAILABLE) Correction.Indisponible
        else {
            val echec = if (statut == FeatureStatus.AVAILABLE) null else {
                etape("Téléchargement du correcteur (une seule fois)…")
                telecharger(c)
            }
            if (echec != null) Correction.Echec(echec)
            else {
                etape("Correction du texte…")
                var erreur: String? = null
                val morceaux = decouper(texte).map { m ->
                    val utile = m.trim()
                    if (utile.isEmpty()) return@map m
                    val r = try {
                        withTimeoutOrNull(25_000) { c.runInference(ProofreadingRequest.builder(utile).build()).await().results.firstOrNull()?.text }
                    } catch (e: CancellationException) { throw e } catch (e: Exception) { erreur = e.message ?: e.javaClass.simpleName; null }
                    // Un morceau non corrigé garde son texte d'origine ; les espaces autour sont conservés
                    if (r == null || !correctionPlausible(utile, r)) m else m.replace(utile, r.trim())
                }
                val e = erreur
                val t = morceaux.joinToString("")
                if (e != null && t == texte) Correction.Echec(e) else Correction.Faite(t)
            }
        }
    } catch (e: CancellationException) { throw e } catch (e: Throwable) { Correction.Echec(e.message ?: e.javaClass.simpleName) }
}
