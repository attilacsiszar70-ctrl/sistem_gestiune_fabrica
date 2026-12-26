import cont.parolaDinPin
import firebase.*
import kotlinx.coroutines.runBlocking
import java.net.URI
import java.net.http.*

/** Testele cu emulatoare rulează doar prin: firebase emulators:exec --only firestore,auth. Nu ating baza reală. */
object EmulatoareLocale {
    val fs = System.getenv("FIRESTORE_EMULATOR_HOST")
    val auth = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")
    val proiect = System.getenv("GCLOUD_PROJECT") ?: "demo-fabrica"

    fun api() = FirestoreRestApi(proiect, "test", "http://$fs",
        ConturiFirebase("test", "http://$auth/identitytoolkit.googleapis.com", "http://$auth/securetoken.googleapis.com"))

    /** Scrie ocolind regulile (jetonul „owner” există doar pe emulator). */
    fun pune(cale: String, json: String) {
        val r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI("http://$fs/v1/projects/$proiect/databases/(default)/documents/$cale"))
            .header("Authorization", "Bearer owner").method("PATCH", HttpRequest.BodyPublishers.ofString("""{"fields":$json}""")).build(),
            HttpResponse.BodyHandlers.ofString())
        check(r.statusCode() == 200) { r.body() }
    }
    fun user(functie: String, nume: String, drepturi: String = "") =
        """{"username":{"stringValue":"$nume"},"functie":{"stringValue":"$functie"},"drepturiFerestre":{"mapValue":{"fields":{$drepturi}}}}"""

    fun cont(nume: String, pin: String) = runBlocking {
        val email = "$nume@conturi.fabrica.invalid"
        val c = api().conturi.creeaza(email, parolaDinPin(pin))
        pune("conturi/${c.uid}", """{"utilizator":{"stringValue":"$nume"}}""")
        pune("autentificare/$nume", """{"email":{"stringValue":"$email"}}""")
    }
    /** Fiecare test pornește de la o bază locală goală. */
    fun goleste() {
        for (url in listOf("http://$fs/emulator/v1/projects/$proiect/databases/(default)/documents", "http://$auth/emulator/v1/projects/$proiect/accounts")) {
            val r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI(url)).header("Authorization", "Bearer owner").DELETE().build(), HttpResponse.BodyHandlers.ofString())
            check(r.statusCode() == 200) { r.body() }
        }
    }

    val pornite get() = fs != null && auth != null
}
