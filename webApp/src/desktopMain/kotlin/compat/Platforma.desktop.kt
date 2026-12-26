package compat

import firebase.FirestoreRestApi
import kotlinx.coroutines.*
import java.awt.FileDialog
import java.awt.Font
import java.awt.Frame
import java.awt.font.FontRenderContext
import java.io.File

private const val INTERVAL_RECITIRE_MS = 5 * 60_000L

actual object BazaLive {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var stare: (Boolean) -> Unit = {}
    actual fun laStare(peStare: (Boolean) -> Unit) { stare = peStare }
    private val reciteste = mutableMapOf<String, () -> Unit>()

    actual suspend fun conecteaza(email: String, parola: String, tineMinte: Boolean) {}
    actual suspend fun esteConectat(uid: String) = true
    actual fun deconecteaza() {}

    actual fun asculta(api: FirestoreRestApi, colectie: String, peSchimbari: (Map<String, Map<String, Any?>?>) -> Unit, peEroare: (String) -> Unit): () -> Unit {
        var vechi: Map<String, Map<String, Any?>>? = null
        var job: Job? = null
        fun porneste() {
            job?.cancel()
            job = scope.launch {
                while (true) {
                    runCatching { api.citesteColectia(colectie) }
                        .onSuccess { nou ->
                            stare(true)
                            val anterior = vechi.orEmpty()
                            val schimbari = nou.filter { (id, d) -> anterior[id] != d } + (anterior.keys - nou.keys).associateWith { null }
                            if (vechi == null || schimbari.isNotEmpty()) peSchimbari(schimbari)
                            vechi = nou
                        }
                        .onFailure { if (it is CancellationException) throw it; stare(false); if (vechi == null) peEroare(it.message ?: "eroare") }
                    delay(INTERVAL_RECITIRE_MS)
                }
            }
        }
        porneste()
        reciteste[colectie] = ::porneste
        return { job?.cancel(); reciteste.remove(colectie) }
    }

    actual fun dupaScriere(colectii: Set<String>) = colectii.forEach { reciteste[it]?.invoke() }
}

private val context = FontRenderContext(null, true, true)
actual fun latimeTextPdf(text: String, marime: Float, bold: Boolean): Float =
    Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 1).deriveFont(marime).getStringBounds(text, context).width.toFloat()

actual fun creeazaPdf(paginiJson: String): ByteArray = error("rapoartele PDF se fac din versiunea de browser sau de pe telefon")

actual fun deschideFisier(nume: String, tip: String, continut: ByteArray, distribuie: Boolean) {
    val fisier = File(System.getProperty("java.io.tmpdir"), nume).apply { writeBytes(continut) }
    java.awt.Desktop.getDesktop().open(fisier)
}

actual fun alegeFisier(tipuri: String, peAlegere: (ByteArray) -> Unit) {
    val dialog = FileDialog(null as Frame?, "Alegeți imaginea").apply { isVisible = true }
    dialog.files.firstOrNull()?.let { peAlegere(it.readBytes()) }
}

actual suspend fun fontDeRezerva(nume: String): ByteArray? = null // Windows are deja fonturile necesare

private var laInapoi: () -> Unit = {}
actual fun laInapoiInBrowser(peInapoi: () -> Unit) { laInapoi = peInapoi }
actual fun ecranDeschis() {}
actual fun inchideEcranul() = laInapoi()
