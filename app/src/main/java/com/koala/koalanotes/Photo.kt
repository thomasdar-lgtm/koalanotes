package com.koala.koalanotes

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Blocs de lignes lus sur la photo → texte : une ligne du papier = une ligne, un blanc entre les blocs. */
fun texteDe(blocs: List<List<String>>): String =
    blocs.map { b -> b.map { it.trim() }.filter { it.isNotEmpty() } }.filter { it.isNotEmpty() }
        .joinToString("\n\n") { it.joinToString("\n") }

/** Lecture du texte d'une photo, entièrement sur le téléphone (rien n'est envoyé). */
suspend fun lirePhoto(ctx: Context, uri: Uri): String {
    val image = InputImage.fromFilePath(ctx, uri)
    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        val r = suspendCancellableCoroutine { c ->
            client.process(image).addOnSuccessListener { c.resume(it) }.addOnFailureListener { c.resumeWithException(it) }
        }
        return texteDe(r.textBlocks.map { b -> b.lines.map { it.text } })
    } finally { client.close() }
}
