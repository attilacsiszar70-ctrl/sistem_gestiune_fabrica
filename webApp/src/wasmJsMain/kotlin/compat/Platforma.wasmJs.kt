package compat

import firebase.FirestoreRestApi
import kotlinx.serialization.json.*
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

actual object BazaLive {
    actual suspend fun conecteaza(email: String, parola: String, tineMinte: Boolean) {
        val eroare = suspendCoroutine { c -> jsConecteaza(email, parola, tineMinte) { c.resume(it) } }
        check(eroare.isEmpty()) { eroare }
    }

    actual suspend fun esteConectat(uid: String): Boolean = suspendCoroutine { c -> jsUidPastrat { c.resume(it == uid) } }

    actual fun deconecteaza() = jsDeconecteaza()

    actual fun asculta(api: FirestoreRestApi, colectie: String, peSchimbari: (Map<String, Map<String, Any?>?>) -> Unit, peEroare: (String) -> Unit): () -> Unit {
        val ascultare = jsAsculta(colectie, { text ->
            peSchimbari(Json.parseToJsonElement(text).jsonArray.associate {
                val doc = it.jsonObject
                doc["id"]!!.jsonPrimitive.content to doc["fields"]?.jsonObject?.let(api::campuri)
            })
        }, peEroare)
        return { jsOpreste(ascultare) }
    }

    actual fun laStare(peStare: (Boolean) -> Unit) = jsLaStare(peStare)
    actual fun dupaScriere(colectii: Set<String>) {} // modificările vin singure, live
}

actual fun latimeTextPdf(text: String, marime: Float, bold: Boolean): Float = jsLatimeText(text, marime.toDouble(), bold).toFloat()

@OptIn(ExperimentalEncodingApi::class)
actual fun creeazaPdf(paginiJson: String): ByteArray = Base64.decode(jsCreeazaPdf(paginiJson))

@OptIn(ExperimentalEncodingApi::class)
actual fun deschideFisier(nume: String, tip: String, continut: ByteArray, distribuie: Boolean) =
    jsDeschideFisier(nume, tip, Base64.encode(continut), distribuie)

@OptIn(ExperimentalEncodingApi::class)
actual fun alegeFisier(tipuri: String, peAlegere: (ByteArray) -> Unit) = jsAlegeFisier(tipuri) { peAlegere(Base64.decode(it)) }

@OptIn(ExperimentalEncodingApi::class)
actual suspend fun fontDeRezerva(nume: String): ByteArray? =
    suspendCoroutine { c -> jsCitesteFont(nume) { c.resume(if (it.isEmpty()) null else Base64.decode(it)) } }

actual fun laInapoiInBrowser(peInapoi: () -> Unit) = jsLaInapoi(peInapoi)
actual fun ecranDeschis() = jsEcranDeschis()
actual fun inchideEcranul() = jsInchideEcranul()

private fun jsLaInapoi(peInapoi: () -> Unit): Unit = js("{ window.addEventListener('popstate', () => peInapoi()); }")
private fun jsEcranDeschis(): Unit = js("{ if (!(history.state && history.state.ecran)) history.pushState({ ecran: true }, ''); }")
private fun jsInchideEcranul(): Unit = js("{ if (history.state && history.state.ecran) history.back(); else window.dispatchEvent(new PopStateEvent('popstate')); }")
