import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import compat.configureaza
import compat.jsPregatestePdf
import firebase.ConturiFirebase
import firebase.FirestoreRestApi
import kotlinx.browser.document
import kotlinx.browser.window

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val body = document.body ?: return
    jsPregatestePdf { if (it.isNotEmpty()) println("Fonturile pentru PDF nu s-au încărcat: $it") }
    ComposeViewport(body) {
        AplicatieWeb(remember { creeazaApi() })
    }
}

/** Pentru teste locale, http://localhost/?emulator folosește emulatoarele Firebase în locul bazei reale. */
private fun creeazaApi(): FirestoreRestApi {
    val local = window.location.hostname == "localhost" && window.location.search == "?emulator"
    val real = FirestoreRestApi()
    configureaza(real.projectId, if (local) "test" else real.apiKey, local)
    if (!local) return real
    val conturi = "http://127.0.0.1:9797"
    return FirestoreRestApi(
        apiKey = "test",
        gazda = "http://127.0.0.1:8787",
        conturi = ConturiFirebase("test", "$conturi/identitytoolkit.googleapis.com", "$conturi/securetoken.googleapis.com")
    )
}
