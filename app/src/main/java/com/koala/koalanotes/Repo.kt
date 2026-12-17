package com.koala.koalanotes

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}

data class NotesState(
    val loaded: Boolean = false,
    val uid: String = "",
    val notes: List<Note> = emptyList(),
    val pending: Boolean = false,
    val error: String? = null,
) {
    fun aMoi(n: Note) = n.owner == uid
    val actives get() = notes.filter { it.corbeille == 0L }
    val corbeille get() = notes.filter { it.corbeille > 0 && aMoi(it) }.sortedByDescending { it.corbeille }
    val tags get() = actives.flatMap { it.tags }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
}

/**
 * Deux comptes séparés. On écoute « mes notes » et « les notes partagées » ; les règles
 * du serveur interdisent de recevoir les notes privées de l'autre.
 * Le cache local fait marcher l'appli hors ligne.
 */
class Repo private constructor(private val ctx: Context) {
    private val app: FirebaseApp = FirebaseApp.getApps(ctx).firstOrNull() ?: FirebaseApp.initializeApp(
        ctx,
        FirebaseOptions.Builder()
            .setApiKey("AIzaSyCwkiM5F95Rzh4n9zCJg1NybLPOB_jQteo")
            .setApplicationId("1:893510932001:web:d556dd3bff2050be077560")
            .setProjectId("koalanotes-6db76")
            .setStorageBucket("koalanotes-6db76.firebasestorage.app")
            .setGcmSenderId("893510932001")
            .build(),
    )
    private val auth = FirebaseAuth.getInstance(app)
    private val db = FirebaseFirestore.getInstance(app).apply {
        runCatching {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED).build()
                ).build()
        }
    }
    private val col get() = db.collection("notes")
    private val prefs = ctx.getSharedPreferences("koalanotes", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(NotesState())
    val state: StateFlow<NotesState> = _state
    private val regs = mutableListOf<ListenerRegistration>()
    private var miennes: List<Note>? = null
    private var partagees: List<Note>? = null
    private val pend = mutableMapOf<String, Boolean>()

    val uid get() = auth.currentUser?.uid.orEmpty()
    val signedIn get() = auth.currentUser != null

    var moi: Who?
        get() = Who.of(prefs.getString("moi", null))
        set(v) { prefs.edit().putString("moi", v?.id).apply() }

    var widgetPrivees: Boolean
        get() = prefs.getBoolean("widget_privees", false)
        set(v) { prefs.edit().putBoolean("widget_privees", v).apply(); WidgetStore.sauver(ctx, _state.value, v) }

    suspend fun signIn(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email.trim(), pass).awaitTask()
        listen()
    }

    fun signOut() {
        arreter()
        auth.signOut()
        prefs.edit().remove("moi").apply()
        _state.value = NotesState()
        WidgetStore.sauver(ctx, _state.value, false)
    }

    private fun arreter() {
        regs.forEach { it.remove() }; regs.clear(); pend.clear()
        miennes = null; partagees = null
    }

    fun relancer() { arreter(); _state.value = _state.value.copy(error = null); listen() }

    private fun message(e: Exception) =
        if ((e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
            "Accès refusé par Firebase : vérifie que les règles sont publiées avec les bonnes adresses."
        else "Synchro impossible : ${e.message}"

    fun listen() {
        if (regs.isNotEmpty() || !signedIn) return
        val u = uid
        fun suivre(nom: String, q: Query, recu: (List<Note>, Boolean) -> Unit) {
            regs += q.addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) { _state.value = _state.value.copy(error = message(err)); return@addSnapshotListener }
                if (snap == null) return@addSnapshotListener
                pend[nom] = snap.metadata.hasPendingWrites()
                recu(snap.documents.mapNotNull { Note.fromMap(it.id, it.data ?: emptyMap()) }, !snap.metadata.isFromCache)
                val m = miennes; val p = partagees
                _state.value = _state.value.copy(
                    loaded = m != null && p != null, uid = u, pending = pend.values.any { it },
                    notes = m.orEmpty() + p.orEmpty().filter { it.owner != u && it.corbeille == 0L },
                )
                if (_state.value.loaded) WidgetStore.sauver(ctx, _state.value, widgetPrivees)
            }
        }
        suivre("m", col.whereEqualTo("owner", u)) { l, serveur -> miennes = l; if (serveur) purger(l) }
        suivre("p", col.whereEqualTo("partage", true)) { l, _ -> partagees = l }
    }

    private fun purger(l: List<Note>) {
        val limite = System.currentTimeMillis() - GARDE_CORBEILLE
        l.filter { it.corbeille in 1 until limite }.forEach { supprimer(it) }
    }

    private fun suivi(t: Task<Void>) {
        t.addOnFailureListener { _state.value = _state.value.copy(error = message(it)) }
    }

    fun creer(n: Note) {
        suivi(col.document(n.id).set(n.copy(majLe = System.currentTimeMillis()).toMap()))
    }

    /** N'envoie que ce qui a changé. Le rangement (épingle, couleur…) ne change pas la date de la note. */
    fun modifier(avant: Note, apres: Note) {
        val d = differences(avant, apres)
        if (d.isEmpty()) return
        val m = d.mapValues { (_, v) -> if (v === Effacer) FieldValue.delete() else v }.toMutableMap()
        if (d.keys.any { it == "titre" || it == "texte" || it == "liste" || it == "suivi" || it.startsWith("items.") }) m["majLe"] = System.currentTimeMillis()
        suivi(col.document(apres.id).update(m))
    }

    fun supprimer(n: Note) { suivi(col.document(n.id).delete()) }

    /** Sauvegarde : mes notes et celles partagées avec moi. */
    fun exporter(): String = JSONObject()
        .put("appli", "Koalanotes").put("version", 1)
        .put("notes", JSONArray().apply { _state.value.notes.forEach { put(JSONObject(it.toMap()).put("id", it.id)) } })
        .toString(1)

    /** Restaure mes notes absentes ou plus anciennes que celles du fichier. Renvoie le nombre de notes restaurées. */
    fun importer(json: String): Int {
        val a = JSONObject(json).getJSONArray("notes")
        val actuelles = _state.value.notes.associateBy { it.id }
        var nb = 0
        for (i in 0 until a.length()) {
            val m = carte(a.get(i))
            val n = Note.fromMap(m["id"] as? String ?: continue, m) ?: continue
            if (n.owner != uid) continue
            val x = actuelles[n.id]
            if (x != null && x.majLe >= n.majLe && x.corbeille == 0L) continue
            suivi(col.document(n.id).set(n.copy(corbeille = 0).toMap()))
            nb++
        }
        return nb
    }

    private fun versAny(v: Any?): Any? = when (v) {
        is JSONObject -> v.keys().asSequence().associateWith { versAny(v.opt(it)) }
        is JSONArray -> (0 until v.length()).map { versAny(v.opt(it)) }
        JSONObject.NULL -> null
        else -> v
    }

    @Suppress("UNCHECKED_CAST")
    private fun carte(v: Any?) = (versAny(v) as? Map<String, Any?>) ?: emptyMap()

    companion object {
        @Volatile private var inst: Repo? = null
        fun get(ctx: Context) = inst ?: synchronized(this) { inst ?: Repo(ctx.applicationContext).also { inst = it } }
    }
}
