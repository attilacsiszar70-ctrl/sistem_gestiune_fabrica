package compat

import firebase.FirestoreRestApi

/** Ce diferă între browser și Windows. În browser datele vin live; pe Windows se recitesc la intervale. */
expect object BazaLive {
    suspend fun conecteaza(email: String, parola: String, tineMinte: Boolean)
    /** Adevărat dacă sesiunea live păstrată aparține utilizatorului [uid]. */
    suspend fun esteConectat(uid: String): Boolean
    fun deconecteaza()
    /** Trimite schimbările: ID -> date, sau ID -> null pentru documentele șterse. Întoarce funcția de oprire. */
    fun asculta(api: FirestoreRestApi, colectie: String, peSchimbari: (Map<String, Map<String, Any?>?>) -> Unit, peEroare: (String) -> Unit): () -> Unit
    /** Anunță dacă serverul bazei de date răspunde. */
    fun laStare(peStare: (Boolean) -> Unit)
    /** Anunță că aplicația tocmai a scris în [colectii]. */
    fun dupaScriere(colectii: Set<String>)
}

expect fun latimeTextPdf(text: String, marime: Float, bold: Boolean): Float
expect fun creeazaPdf(paginiJson: String): ByteArray
expect fun deschideFisier(nume: String, tip: String, continut: ByteArray, distribuie: Boolean)
expect fun alegeFisier(tipuri: String, peAlegere: (ByteArray) -> Unit)
expect suspend fun fontDeRezerva(nume: String): ByteArray?

/** Legătura cu butonul „înapoi” al browserului: [inchideEcranul] trece prin el și ajunge tot în [peInapoi]. */
expect fun laInapoiInBrowser(peInapoi: () -> Unit)
expect fun ecranDeschis()
expect fun inchideEcranul()
