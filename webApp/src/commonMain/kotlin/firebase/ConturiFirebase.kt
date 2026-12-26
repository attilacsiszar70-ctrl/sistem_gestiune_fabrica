package firebase

import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.parameters
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import productie.acumMs

class ContFirebase(val uid: String, val idToken: String, val refreshToken: String, val expiraLa: Long)

class EroareCont(val cod: String) : Exception(cod)

/** Conturile Firebase prin REST, cu sesiunea utilizatorului conectat. */
class ConturiFirebase(
    private val apiKey: String,
    private val gazdaConturi: String = "https://identitytoolkit.googleapis.com",
    private val gazdaJetoane: String = "https://securetoken.googleapis.com"
) {
    private val client = HttpClient()
    private val blocare = Mutex()

    var sesiune: ContFirebase? = null
        private set

    suspend fun conecteaza(email: String, parola: String) {
        sesiune = cere("signInWithPassword", email, parola)
    }

    /** Reia sesiunea păstrată; aruncă [EroareCont] dacă nu mai este valabilă. */
    suspend fun reia(refreshToken: String) {
        sesiune = reinnoieste(refreshToken)
    }

    fun deconecteaza() {
        sesiune = null
    }

    /** Creează un cont nou fără să schimbe utilizatorul conectat. */
    suspend fun creeaza(email: String, parola: String): ContFirebase = cere("signUp", email, parola)

    suspend fun sterge(cont: ContFirebase) {
        client.post("$gazdaConturi/v1/accounts:delete?key=$apiKey") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("idToken", cont.idToken) }.toString())
        }
    }

    /** Jetonul pentru Firestore, reînnoit înainte să expire; null dacă nu e nimeni conectat. */
    suspend fun jeton(): String? = blocare.withLock {
        val curent = sesiune ?: return null
        if (curent.expiraLa - acumMs() > 60_000) return curent.idToken
        val nou = reinnoieste(curent.refreshToken)
        if (sesiune === curent) sesiune = nou
        nou.idToken
    }

    private suspend fun cere(actiune: String, email: String, parola: String): ContFirebase {
        val r = citeste(client.post("$gazdaConturi/v1/accounts:$actiune?key=$apiKey") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("email", email)
                put("password", parola)
                put("returnSecureToken", true)
            }.toString())
        })
        return ContFirebase(r.camp("localId"), r.camp("idToken"), r.camp("refreshToken"), expirare(r.camp("expiresIn")))
    }

    private suspend fun reinnoieste(refreshToken: String): ContFirebase {
        val r = citeste(client.submitForm("$gazdaJetoane/v1/token?key=$apiKey", parameters {
            append("grant_type", "refresh_token")
            append("refresh_token", refreshToken)
        }))
        return ContFirebase(r.camp("user_id"), r.camp("id_token"), r.camp("refresh_token"), expirare(r.camp("expires_in")))
    }

    private fun expirare(secunde: String) = acumMs() + (secunde.toLongOrNull() ?: 0L) * 1000

    private fun JsonObject.camp(nume: String) = getValue(nume).jsonPrimitive.content

    private suspend fun citeste(raspuns: HttpResponse): JsonObject {
        val corp = Json.parseToJsonElement(raspuns.bodyAsText()).jsonObject
        if (raspuns.status.value in 200..299) return corp
        throw EroareCont(corp["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "HTTP_${raspuns.status.value}")
    }
}
