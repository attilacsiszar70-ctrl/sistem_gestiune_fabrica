package android.content

import android.net.Uri
import compat.deschideFisier
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

class ContentResolver {
    fun openInputStream(uri: Uri): InputStream? = uri.continut?.let { ByteArrayInputStream(it) }
}

object Context {
    val cacheDir = File("rapoarte-web")
    val packageName = "web"
    val contentResolver = ContentResolver()

    /** Fișierul se deschide într-o filă nouă (ACTION_VIEW) sau se trimite / descarcă (ACTION_SEND). */
    fun startActivity(intent: Intent) {
        val uri = intent.uri ?: return
        deschideFisier(uri.nume, intent.type ?: "application/pdf", uri.continut ?: return, intent.actiune == Intent.ACTION_SEND)
    }
}

class Intent(internal val actiune: String) {
    internal var uri: Uri? = null
    var type: String? = null

    fun setDataAndType(uri: Uri, tip: String) = apply { this.uri = uri; type = tip }
    fun putExtra(cheie: String, valoare: Any?) = apply { if (cheie == EXTRA_STREAM) uri = valoare as Uri }
    fun addFlags(@Suppress("UNUSED_PARAMETER") f: Int) = this

    companion object {
        const val ACTION_SEND = "send"
        const val ACTION_VIEW = "view"
        const val EXTRA_STREAM = "stream"
        const val EXTRA_SUBJECT = "subject"
        const val EXTRA_TEXT = "text"
        const val FLAG_GRANT_READ_URI_PERMISSION = 1
        const val FLAG_ACTIVITY_NEW_TASK = 2
        fun createChooser(intent: Intent, @Suppress("UNUSED_PARAMETER") titlu: String) = intent
    }
}
