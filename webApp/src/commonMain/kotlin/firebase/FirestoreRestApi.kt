package firebase

import io.ktor.client.*
import io.ktor.client.plugins.api.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.*

/** O scriere dintr-o tranzacție: [campuri] se suprascriu, [incrementuri] se adună pe server; restul documentului rămâne neatins. */
data class Scriere(
    val colectie: String,
    val id: String,
    val campuri: Map<String, Any?> = emptyMap(),
    val incrementuri: Map<String, Long> = emptyMap(),
    val doarDacaNuExista: Boolean = false,
    val sterge: Boolean = false
)

enum class RezultatScriere { OK, EXISTA_DEJA, EROARE }

class FirestoreRestApi(
    val projectId: String = "sistemgestiunefabrica",
    val apiKey: String = "AIzaSyBPE1wPuHAY44L411Wben_0bRkYUipRLoM",
    private val gazda: String = "https://firestore.googleapis.com",
    val conturi: ConturiFirebase = ConturiFirebase(apiKey)
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(json)
        }
        // Fiecare cerere poartă identitatea utilizatorului conectat, verificată de firestore.rules
        install(createClientPlugin("IdentitateUtilizator") {
            onRequest { cerere, _ -> conturi.jeton()?.let { cerere.bearerAuth(it) } }
        })
    }

    private val radacina = "projects/$projectId/databases/(default)/documents"
    private val baseUrl = "$gazda/v1/$radacina"

    // Transformă valoare din format Firestore REST în valoare simplă Kotlin Any?
    fun firestoreValueToAny(element: JsonElement): Any? {
        if (element !is JsonObject) return null
        return when {
            element.containsKey("stringValue") -> element["stringValue"]?.jsonPrimitive?.contentOrNull
            element.containsKey("booleanValue") -> element["booleanValue"]?.jsonPrimitive?.booleanOrNull
            element.containsKey("integerValue") -> element["integerValue"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
            element.containsKey("doubleValue") -> element["doubleValue"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            element.containsKey("timestampValue") -> element["timestampValue"]?.jsonPrimitive?.contentOrNull
            element.containsKey("arrayValue") -> {
                val arrayValues = element["arrayValue"]?.jsonObject?.get("values")?.jsonArray
                arrayValues?.mapNotNull { firestoreValueToAny(it) } ?: emptyList<Any>()
            }
            element.containsKey("mapValue") -> {
                val fields = element["mapValue"]?.jsonObject?.get("fields")?.jsonObject
                fields?.mapValues { firestoreValueToAny(it.value) } ?: emptyMap<String, Any?>()
            }
            element.containsKey("nullValue") -> null
            else -> null
        }
    }

    // Transformă Kotlin Any? în formatul cu tipuri din Firestore REST
    fun anyToFirestoreValue(value: Any?): JsonObject {
        return when (value) {
            null -> buildJsonObject { put("nullValue", JsonNull) }
            is String -> buildJsonObject { put("stringValue", value) }
            is Boolean -> buildJsonObject { put("booleanValue", value) }
            is Byte, is Short, is Int, is Long -> buildJsonObject { put("integerValue", value.toString()) }
            is Float, is Double -> buildJsonObject { put("doubleValue", value.toString()) }
            is List<*> -> buildJsonObject {
                putJsonObject("arrayValue") {
                    putJsonArray("values") {
                        value.forEach { add(anyToFirestoreValue(it)) }
                    }
                }
            }
            is Map<*, *> -> buildJsonObject {
                putJsonObject("mapValue") {
                    putJsonObject("fields") {
                        value.forEach { (k, v) ->
                            put(k.toString(), anyToFirestoreValue(v))
                        }
                    }
                }
            }
            else -> buildJsonObject { put("stringValue", value.toString()) }
        }
    }

    // Obține toate documentele dintr-o colecție parcurgând paginarea completă
    suspend fun getCollection(collectionName: String): List<Map<String, Any?>> {
        val allDocs = mutableListOf<Map<String, Any?>>()
        var pageToken: String? = null

        try {
            do {
                val url = buildString {
                    append("$baseUrl/$collectionName?key=$apiKey&pageSize=300")
                    if (pageToken != null) {
                        append("&pageToken=$pageToken")
                    }
                }
                val response: HttpResponse = client.get(url) {
                    // Evităm memoria cache a browserului
                    header("Cache-Control", "no-cache, no-store, must-revalidate")
                    header("Pragma", "no-cache")
                }
                if (response.status != HttpStatusCode.OK) {
                    break
                }
                val responseBody: String = response.bodyAsText()
                val rootObj = json.parseToJsonElement(responseBody).jsonObject
                val documents = rootObj["documents"]?.jsonArray

                if (documents != null) {
                    for (docElement in documents) {
                        val docObj = docElement.jsonObject
                        val fullPath = docObj["name"]?.jsonPrimitive?.content ?: ""
                        val id = fullPath.substringAfterLast("/")
                        val fields = docObj["fields"]?.jsonObject ?: continue
                        val dataMap = fields.mapValues { firestoreValueToAny(it.value) }.toMutableMap()
                        dataMap["idDoc"] = id
                        allDocs.add(dataMap)
                    }
                }

                pageToken = rootObj["nextPageToken"]?.jsonPrimitive?.contentOrNull
            } while (pageToken != null && pageToken.isNotEmpty())
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return allDocs
    }

    // Obține un singur document după ID
    suspend fun getDocument(collectionName: String, documentId: String): Map<String, Any?>? {
        return try {
            val response: HttpResponse = client.get("$baseUrl/$collectionName/$documentId?key=$apiKey") {
                header("Cache-Control", "no-cache, no-store, must-revalidate")
                header("Pragma", "no-cache")
            }
            if (response.status != HttpStatusCode.OK) return null
            val rootObj = json.parseToJsonElement(response.bodyAsText()).jsonObject
            val fields = rootObj["fields"]?.jsonObject ?: return null
            val dataMap = fields.mapValues { firestoreValueToAny(it.value) }.toMutableMap()
            dataMap["idDoc"] = documentId
            dataMap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Adaugă sau suprascrie un document (PATCH)
    suspend fun setDocument(collectionName: String, documentId: String, data: Map<String, Any?>): Boolean {
        return try {
            val fieldsObject = buildJsonObject {
                data.filterKeys { it != "idDoc" }.forEach { (key, value) ->
                    put(key, anyToFirestoreValue(value))
                }
            }
            val bodyPayload = buildJsonObject {
                put("fields", fieldsObject)
            }
            val response: HttpResponse = client.patch("$baseUrl/$collectionName/$documentId?key=$apiKey") {
                contentType(ContentType.Application.Json)
                setBody(bodyPayload)
            }
            response.status.value in 200..299
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Adaugă document nou cu ID generat automat (POST)
    suspend fun addDocument(collectionName: String, data: Map<String, Any?>): String? {
        return try {
            val fieldsObject = buildJsonObject {
                data.filterKeys { it != "idDoc" }.forEach { (key, value) ->
                    put(key, anyToFirestoreValue(value))
                }
            }
            val bodyPayload = buildJsonObject {
                put("fields", fieldsObject)
            }
            val response: HttpResponse = client.post("$baseUrl/$collectionName?key=$apiKey") {
                contentType(ContentType.Application.Json)
                setBody(bodyPayload)
            }
            if (response.status.value in 200..299) {
                val rootObj = json.parseToJsonElement(response.bodyAsText()).jsonObject
                val fullPath = rootObj["name"]?.jsonPrimitive?.content ?: ""
                fullPath.substringAfterLast("/")
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Șterge un document
    suspend fun deleteDocument(collectionName: String, documentId: String): Boolean {
        return try {
            val response: HttpResponse = client.delete("$baseUrl/$collectionName/$documentId?key=$apiKey")
            response.status.value in 200..299
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** Documentele existente dintre [iduri], după ID, sau null dacă citirea a eșuat. */
    suspend fun citesteDocumente(colectie: String, iduri: List<String>): Map<String, Map<String, Any?>>? {
        if (iduri.isEmpty()) return emptyMap()
        return try {
            val response: HttpResponse = client.post("$baseUrl:batchGet?key=$apiKey") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    putJsonArray("documents") { iduri.forEach { add("$radacina/$colectie/$it") } }
                })
            }
            if (response.status != HttpStatusCode.OK) return null
            json.parseToJsonElement(response.bodyAsText()).jsonArray.mapNotNull { it.jsonObject["found"]?.jsonObject }.associate { doc ->
                val id = doc["name"]!!.jsonPrimitive.content.substringAfterLast("/")
                id to doc["fields"]?.jsonObject.orEmpty().mapValues { firestoreValueToAny(it.value) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /** Execută toate scrierile într-o singură tranzacție. */
    suspend fun scrieAtomic(scrieri: List<Scriere>): RezultatScriere {
        return try {
            val response: HttpResponse = client.post("$baseUrl:commit?key=$apiKey") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    putJsonArray("writes") {
                        scrieri.forEach { s ->
                            if (s.sterge) addJsonObject { put("delete", "$radacina/${s.colectie}/${s.id}") }
                            else addJsonObject {
                                putJsonObject("update") {
                                    put("name", "$radacina/${s.colectie}/${s.id}")
                                    putJsonObject("fields") { s.campuri.forEach { (k, v) -> put(k, anyToFirestoreValue(v)) } }
                                }
                                putJsonObject("updateMask") {
                                    putJsonArray("fieldPaths") { s.campuri.keys.forEach { add(it) } }
                                }
                                if (s.incrementuri.isNotEmpty()) putJsonArray("updateTransforms") {
                                    s.incrementuri.forEach { (camp, delta) ->
                                        addJsonObject {
                                            put("fieldPath", camp)
                                            put("increment", anyToFirestoreValue(delta))
                                        }
                                    }
                                }
                                if (s.doarDacaNuExista) putJsonObject("currentDocument") { put("exists", false) }
                            }
                        }
                    }
                })
            }
            when (response.status.value) {
                in 200..299 -> RezultatScriere.OK
                409 -> RezultatScriere.EXISTA_DEJA
                else -> RezultatScriere.EROARE
            }
        } catch (e: Exception) {
            e.printStackTrace()
            RezultatScriere.EROARE
        }
    }

    /** Toate documentele colecției, după ID; aruncă excepție dacă citirea nu a reușit. */
    suspend fun citesteColectia(colectie: String): Map<String, Map<String, Any?>> {
        val rezultat = mutableMapOf<String, Map<String, Any?>>()
        var pagina = ""
        do {
            val raspuns: HttpResponse = client.get("$baseUrl/$colectie?key=$apiKey&pageSize=300$pagina")
            verifica(raspuns)
            val corp = json.parseToJsonElement(raspuns.bodyAsText()).jsonObject
            corp["documents"]?.jsonArray?.forEach { rezultat += document(it.jsonObject) }
            val urmatoarea = corp["nextPageToken"]?.jsonPrimitive?.contentOrNull
            pagina = "&pageToken=$urmatoarea"
        } while (!urmatoarea.isNullOrEmpty())
        return rezultat
    }

    /** Toate documentele, cu „idDoc”; aruncă excepție dacă citirea nu a reușit, ca lista să nu pară goală. */
    suspend fun citesteLista(colectie: String): List<Map<String, Any?>> = citesteColectia(colectie).map { (id, d) -> d + ("idDoc" to id) }

    /** Documentul cerut sau null dacă nu există; aruncă excepție dacă citirea nu a reușit. */
    suspend fun citesteDocument(colectie: String, id: String): Map<String, Any?>? {
        val raspuns: HttpResponse = client.post("$baseUrl:batchGet?key=$apiKey") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { putJsonArray("documents") { add("$radacina/$colectie/$id") } })
        }
        verifica(raspuns)
        return json.parseToJsonElement(raspuns.bodyAsText()).jsonArray
            .firstNotNullOfOrNull { it.jsonObject["found"]?.jsonObject }?.let { document(it).second }
    }

    /** Trimite scrierile într-o singură tranzacție; aruncă excepție dacă nu au fost salvate. */
    suspend fun comite(scrieri: List<JsonObject>) {
        verifica(client.post("$baseUrl:commit?key=$apiKey") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("writes", JsonArray(scrieri)) })
        })
    }

    fun caleDocument(colectie: String, id: String) = "$radacina/$colectie/$id"

    fun campuri(fields: JsonObject): Map<String, Any?> = fields.mapValues { firestoreValueToAny(it.value) }

    private fun document(doc: JsonObject) =
        doc["name"]!!.jsonPrimitive.content.substringAfterLast("/") to campuri(doc["fields"]?.jsonObject ?: JsonObject(emptyMap()))

    private fun verifica(raspuns: HttpResponse) {
        if (raspuns.status.value in 200..299) return
        throw EroareBaza(when (raspuns.status.value) {
            401, 403 -> "Nu aveți dreptul la această operație."
            404 -> "Documentul nu mai există."
            429 -> "Limita zilnică a bazei de date a fost atinsă. Se reia dimineața, în jurul orei 10."
            else -> "Serverul a răspuns cu eroarea ${raspuns.status.value}."
        })
    }
}

/** Serverul a refuzat operația; mesajul se poate afișa. */
class EroareBaza(mesaj: String) : IllegalStateException(mesaj)
