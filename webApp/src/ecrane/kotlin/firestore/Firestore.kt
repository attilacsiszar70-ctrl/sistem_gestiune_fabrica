package com.google.firebase.firestore

import compat.BazaLive
import firebase.FirestoreRestApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import kotlin.random.Random

/*
 * Aceleași clase ca în biblioteca Firebase pentru Android, ca ecranele aplicației să ruleze neschimbate în browser.
 * Citirile live vin prin BazaLive, iar scrierile prin REST, unde tipul numerelor (întreg / zecimal) se păstrează exact.
 */

/** Conexiunea aplicației: o singură ascultare pe colecție, folosită de toate ecranele. */
class Conexiune(val api: FirestoreRestApi, private val scope: CoroutineScope) {
    private class Sursa(val date: MutableMap<String, Map<String, Any?>> = mutableMapOf(), var sosit: Boolean = false, var opreste: () -> Unit = {}) {
        val asteapta = mutableListOf<(Map<String, Map<String, Any?>>?, String?) -> Unit>()
    }
    private val surse = mutableMapOf<String, Sursa>()
    private val rand = Mutex() // operațiile se execută în ordinea în care au fost cerute, ca pe Android

    fun asculta(colectie: String, primeste: (Map<String, Map<String, Any?>>?, String?) -> Unit): () -> Unit {
        val sursa = surse[colectie] ?: Sursa().also { noua ->
            surse[colectie] = noua
            noua.opreste = BazaLive.asculta(api, colectie, { schimbari ->
                schimbari.forEach { (id, d) -> if (d == null) noua.date.remove(id) else noua.date[id] = d }
                noua.sosit = true
                noua.asteapta.toList().forEach { it(noua.date, null) }
            }, { eroare ->
                if (surse[colectie] === noua) surse.remove(colectie)
                noua.asteapta.toList().forEach { it(null, eroare) }
            })
        }
        sursa.asteapta.add(primeste)
        if (sursa.sosit) scope.launch { if (primeste in sursa.asteapta) primeste(sursa.date, null) }
        return { sursa.asteapta.remove(primeste) }
    }

    fun inchide() {
        surse.values.forEach { it.asteapta.clear(); it.opreste() }
        surse.clear()
    }

    internal fun <T> executa(operatie: suspend () -> T): Task<T> {
        val task = Task<T>()
        scope.launch {
            val rezultat = rand.withLock { runCatching { operatie() } }
            task.gata(rezultat)
        }
        return task
    }
    internal fun scrie(scrieri: List<Pair<String, JsonObject>>): Task<Void?> = executa {
        api.comite(scrieri.map { it.second })
        BazaLive.dupaScriere(scrieri.map { it.first }.toSet())
        null
    }
}

/** Accesul unui ecran la baza de date; la [inchide] ecranul nu mai primește actualizări. */
class FirebaseFirestore(internal val conexiune: Conexiune) {
    private val ascultari = mutableListOf<ListenerRegistration>()
    fun collection(nume: String) = CollectionReference(this, nume)
    fun batch() = WriteBatch(this)
    fun inchide() { ascultari.toList().forEach { it.remove() } }

    internal fun inregistreaza(opreste: () -> Unit): ListenerRegistration {
        lateinit var r: ListenerRegistration
        r = ListenerRegistration { opreste(); ascultari.remove(r) }
        ascultari.add(r)
        return r
    }
}

typealias Void = Any

class ListenerRegistration internal constructor(private val laOprire: () -> Unit) {
    fun remove() = laOprire()
}

class FirebaseFirestoreException(mesaj: String) : Exception(mesaj)

class Task<T> {
    private var rezultat: Result<T>? = null
    private val succes = mutableListOf<(T) -> Unit>()
    private val esec = mutableListOf<(Exception) -> Unit>()

    fun addOnSuccessListener(f: (T) -> Unit): Task<T> {
        rezultat?.onSuccess(f) ?: succes.add(f)
        return this
    }
    fun addOnFailureListener(f: (Exception) -> Unit): Task<T> {
        rezultat?.let { r -> r.exceptionOrNull()?.let { f(FirebaseFirestoreException(it.message ?: "eroare")) } } ?: esec.add(f)
        return this
    }
    internal fun gata(r: Result<T>) {
        rezultat = r
        r.onSuccess { v -> succes.toList().forEach { it(v) } }
            .onFailure { e -> esec.toList().forEach { it(FirebaseFirestoreException(e.message ?: "eroare de rețea")) } }
    }
}

open class DocumentSnapshot internal constructor(val reference: DocumentReference, private val campuri: Map<String, Any?>?) {
    val id get() = reference.id
    @Suppress("UNCHECKED_CAST")
    open val data: Map<String, Any>? get() = campuri as Map<String, Any>?
    fun exists() = campuri != null
    fun get(camp: String): Any? = campuri?.get(camp)
    fun getString(camp: String) = get(camp) as? String
    fun getLong(camp: String) = (get(camp) as? Number)?.toLong()
    fun getDouble(camp: String) = (get(camp) as? Number)?.toDouble()
    fun getBoolean(camp: String) = get(camp) as? Boolean
}

class QuerySnapshot internal constructor(val documents: List<DocumentSnapshot>) {
    val isEmpty get() = documents.isEmpty()
    fun size() = documents.size
}

open class Query internal constructor(
    protected val baza: FirebaseFirestore,
    protected val colectie: String,
    private val filtre: List<Pair<String, Any?>> = emptyList(),
    private val ordine: Pair<String, Direction>? = null
) {
    enum class Direction { ASCENDING, DESCENDING }

    fun whereEqualTo(camp: String, valoare: Any?) = Query(baza, colectie, filtre + (camp to valoare), ordine)
    fun orderBy(camp: String, directie: Direction = Direction.ASCENDING) = Query(baza, colectie, filtre, camp to directie)

    fun get(): Task<QuerySnapshot> = baza.conexiune.executa { rezultat(baza.conexiune.api.citesteColectia(colectie)) }

    fun addSnapshotListener(primeste: (QuerySnapshot?, FirebaseFirestoreException?) -> Unit): ListenerRegistration =
        baza.inregistreaza(baza.conexiune.asculta(colectie) { date, eroare ->
            if (date != null) primeste(rezultat(date), null) else primeste(null, FirebaseFirestoreException(eroare ?: "eroare"))
        })

    private fun rezultat(date: Map<String, Map<String, Any?>>): QuerySnapshot {
        val gasite = date.entries.filter { (_, d) -> filtre.all { (camp, valoare) -> egale(d[camp], valoare) } }
            .sortedBy { it.key }
            .map { DocumentSnapshot(DocumentReference(baza, colectie, it.key), it.value) }
        val (camp, directie) = ordine ?: return QuerySnapshot(gasite)
        // Ca în Firestore, documentele fără câmpul de sortare nu apar
        val comparator = Comparator<DocumentSnapshot> { a, b -> compara(a.get(camp), b.get(camp)) }
        return QuerySnapshot(gasite.filter { it.get(camp) != null }.sortedWith(if (directie == Direction.ASCENDING) comparator else comparator.reversed()))
    }
    private fun egale(a: Any?, b: Any?) = if (a is Number && b is Number) a.toDouble() == b.toDouble() else a == b
    private fun compara(a: Any?, b: Any?) =
        if (a is Number && b is Number) a.toDouble().compareTo(b.toDouble()) else a.toString().compareTo(b.toString())
}

class CollectionReference internal constructor(baza: FirebaseFirestore, private val nume: String) : Query(baza, nume) {
    fun document(id: String) = DocumentReference(baza, nume, id)
    fun document() = document(idNou())
    fun add(date: Map<String, Any?>): Task<DocumentReference> {
        val doc = document()
        return baza.conexiune.executa {
            baza.conexiune.api.comite(listOf(scriere(baza, doc, date, null, exista = false)))
            BazaLive.dupaScriere(setOf(nume))
            doc
        }
    }
}

private fun idNou() = (1..20).map { "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"[Random.nextInt(62)] }.joinToString("")

class DocumentReference internal constructor(internal val baza: FirebaseFirestore, internal val colectie: String, val id: String) {
    init { require(id.isNotEmpty() && '/' !in id) { "ID de document nevalid: „$id”" } }

    fun get(): Task<DocumentSnapshot> = baza.conexiune.executa { DocumentSnapshot(this, baza.conexiune.api.citesteDocument(colectie, id)) }
    fun set(date: Map<String, Any?>, optiuni: SetOptions? = null) = baza.batch().set(this, date, optiuni).commit()
    fun update(date: Map<String, Any?>) = baza.batch().update(this, date).commit()
    fun update(camp: String, valoare: Any?) = update(mapOf(camp to valoare))
    fun delete() = baza.batch().delete(this).commit()
}

class WriteBatch internal constructor(private val baza: FirebaseFirestore) {
    private val scrieri = mutableListOf<Pair<String, JsonObject>>()

    fun set(doc: DocumentReference, date: Map<String, Any?>, optiuni: SetOptions? = null) = apply { scrieri += doc.colectie to scriere(baza, doc, date, optiuni) }
    fun update(doc: DocumentReference, date: Map<String, Any?>) = apply { scrieri += doc.colectie to actualizare(baza, doc, date) }
    fun delete(doc: DocumentReference) = apply {
        scrieri += doc.colectie to buildJsonObject { put("delete", baza.conexiune.api.caleDocument(doc.colectie, doc.id)) }
    }
    fun commit() = baza.conexiune.scrie(scrieri)
}

class SetOptions private constructor(internal val campuri: List<String>?) {
    companion object {
        fun merge() = SetOptions(null)
        fun mergeFields(vararg campuri: String) = SetOptions(campuri.toList())
    }
}

/** Valori calculate de server. */
class FieldValue private constructor(internal val fel: String, internal val valori: List<Any?>) {
    companion object {
        fun increment(valoare: Long) = FieldValue("increment", listOf(valoare))
        fun increment(valoare: Double) = FieldValue("increment", listOf(valoare))
        fun arrayUnion(vararg valori: Any?) = FieldValue("appendMissingElements", valori.toList())
        fun arrayRemove(vararg valori: Any?) = FieldValue("removeAllFromArray", valori.toList())
        fun delete() = FieldValue("delete", emptyList())
    }
}

private val NUME_SIMPLU = Regex("[A-Za-z_][A-Za-z_0-9]*")
private fun caleCamp(parti: List<String>) =
    parti.joinToString(".") { if (NUME_SIMPLU.matches(it)) it else "`" + it.replace("\\", "\\\\").replace("`", "\\`") + "`" }

/** Desparte o hartă în valori obișnuite, câmpuri de scris (mască) și transformări făcute de server. */
private class Descompunere(private val api: FirestoreRestApi) {
    val masca = mutableListOf<String>()
    val transformari = mutableListOf<JsonObject>()

    /** Valorile fără FieldValue; [adanc] = masca se face pe câmpurile din interiorul hărților, ca la SetOptions.merge(). */
    fun curata(date: Map<*, *>, cale: List<String>, adanc: Boolean): Map<String, Any?> = buildMap {
        date.forEach { (k, v) ->
            val aici = cale + k.toString()
            when {
                v is FieldValue -> valoareServer(v, aici)
                v is Map<*, *> && v.isNotEmpty() -> {
                    val interior = curata(v, aici, adanc)
                    if (interior.isNotEmpty() || !adanc) put(k.toString(), interior)
                }
                else -> { put(k.toString(), v); if (adanc) masca += caleCamp(aici) }
            }
        }
    }

    fun valoareServer(v: FieldValue, cale: List<String>) {
        if (v.fel == "delete") { masca += caleCamp(cale); return }
        transformari += buildJsonObject {
            put("fieldPath", caleCamp(cale))
            if (v.fel == "increment") put("increment", api.anyToFirestoreValue(v.valori.first()))
            else putJsonObject(v.fel) { putJsonArray("values") { v.valori.forEach { add(api.anyToFirestoreValue(it)) } } }
        }
    }

    fun scriere(doc: DocumentReference, valori: Map<String, Any?>, cuMasca: Boolean, exista: Boolean?) = buildJsonObject {
        putJsonObject("update") {
            put("name", api.caleDocument(doc.colectie, doc.id))
            putJsonObject("fields") { valori.forEach { (k, v) -> put(k, api.anyToFirestoreValue(v)) } }
        }
        if (cuMasca) putJsonObject("updateMask") { putJsonArray("fieldPaths") { masca.forEach { add(it) } } }
        if (transformari.isNotEmpty()) put("updateTransforms", JsonArray(transformari))
        if (exista != null) putJsonObject("currentDocument") { put("exists", exista) }
    }
}

private fun scriere(baza: FirebaseFirestore, doc: DocumentReference, date: Map<String, Any?>, optiuni: SetOptions?, exista: Boolean? = null): JsonObject {
    val d = Descompunere(baza.conexiune.api)
    val campuri = optiuni?.campuri
    if (campuri != null) {
        val valori = d.curata(date.filterKeys { it in campuri }, emptyList(), adanc = false)
        campuri.filter { date[it] !is FieldValue }.forEach { d.masca += caleCamp(listOf(it)) }
        return d.scriere(doc, valori, cuMasca = true, exista)
    }
    return d.scriere(doc, d.curata(date, emptyList(), adanc = optiuni != null), cuMasca = optiuni != null, exista)
}

/** update(): cheile cu punct arată un câmp din interiorul unei hărți, iar documentul trebuie să existe. */
private fun actualizare(baza: FirebaseFirestore, doc: DocumentReference, date: Map<String, Any?>): JsonObject {
    val d = Descompunere(baza.conexiune.api)
    val valori = mutableMapOf<String, Any?>()
    date.forEach { (cheie, v) ->
        val cale = cheie.split('.')
        if (v is FieldValue) { d.valoareServer(v, cale); return@forEach }
        d.masca += caleCamp(cale)
        pune(valori, cale, if (v is Map<*, *>) d.curata(v, cale, adanc = false) else v)
    }
    return d.scriere(doc, valori, cuMasca = true, exista = true)
}

@Suppress("UNCHECKED_CAST")
private fun pune(harta: MutableMap<String, Any?>, cale: List<String>, valoare: Any?) {
    if (cale.size == 1) harta[cale[0]] = valoare
    else pune(harta.getOrPut(cale[0]) { mutableMapOf<String, Any?>() } as MutableMap<String, Any?>, cale.drop(1), valoare)
}
