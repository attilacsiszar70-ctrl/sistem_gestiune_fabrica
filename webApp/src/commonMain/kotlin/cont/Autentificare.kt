package cont

import compat.BazaLive
import firebase.EroareBaza
import firebase.EroareCont
import firebase.FirestoreRestApi
import firebase.RezultatScriere
import firebase.Scriere
import productie.faraDiacritice
import kotlin.random.Random

/*
 * Aceleași reguli ca în aplicația Android (Autentificare.kt) și în scripts/migreaza-conturi.mjs:
 *  - autentificare/{nume cu litere mici, fără diacritice}.email  -> contul Firebase al utilizatorului
 *  - conturi/{uid}.utilizator                              -> documentul din utilizatori_sistem
 *  - parola contului este PIN-ul cu un prefix, fiindcă Firebase cere minimum 6 caractere
 */
fun cheieUtilizator(username: String) = faraDiacritice(username.trim().lowercase())
fun parolaDinPin(pin: String) = "fabrica-${pin.trim()}"
fun pinValid(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }
fun usernameValid(username: String) = username.isNotBlank() && username.trim().none { it.isWhitespace() || it == '/' }

private fun emailNou(): String {
    val cod = (1..20).map { "abcdefghijklmnopqrstuvwxyz0123456789"[Random.nextInt(36)] }.joinToString("")
    return "u$cod@conturi.fabrica.invalid"
}

class EroareAutentificare(mesaj: String) : Exception(mesaj)

private fun mesajPentru(e: Exception): String = when {
    e is EroareAutentificare || e is EroareBaza -> e.message!!
    e is EroareCont && e.cod.startsWith("TOO_MANY_ATTEMPTS") -> "Prea multe încercări. Așteptați câteva minute."
    e is EroareCont && (e.cod.startsWith("INVALID_") || e.cod == "EMAIL_NOT_FOUND" || e.cod == "USER_DISABLED") -> "Utilizator sau PIN incorect."
    else -> "Conectarea nu a reușit. Verificați conexiunea la internet."
}

/** Conectează utilizatorul și întoarce documentul lui; aruncă [EroareAutentificare] cu mesajul de afișat. */
suspend fun autentifica(api: FirestoreRestApi, username: String, pin: String, tineMinte: Boolean): Map<String, Any?> {
    try {
        val cheie = cheieUtilizator(username)
        if (!usernameValid(cheie)) throw EroareAutentificare("Utilizator sau PIN incorect.")
        val email = api.citesteDocument("autentificare", cheie)?.get("email")?.toString() ?: throw EroareAutentificare("Utilizator sau PIN incorect.")
        api.conturi.conecteaza(email, parolaDinPin(pin))
        BazaLive.conecteaza(email, parolaDinPin(pin), tineMinte)
        val user = utilizatorConectat(api)
        StocareSesiune.scrie(if (tineMinte) api.conturi.sesiune?.refreshToken else null)
        return user
    } catch (e: Exception) {
        api.conturi.deconecteaza()
        throw EroareAutentificare(mesajPentru(e))
    }
}

/** Utilizatorul din sesiunea păstrată cu „Ține-mă minte”, sau null dacă trebuie să se conecteze din nou. */
suspend fun reiaSesiunea(api: FirestoreRestApi): Map<String, Any?>? {
    val jeton = StocareSesiune.citeste() ?: return null
    return try {
        api.conturi.reia(jeton)
        if (!BazaLive.esteConectat(api.conturi.sesiune!!.uid)) throw EroareAutentificare("Sesiunea a expirat.")
        utilizatorConectat(api)
    } catch (e: Exception) {
        api.conturi.deconecteaza()
        // La o problemă de rețea sesiunea rămâne păstrată pentru data viitoare
        if (e is EroareCont || e is EroareAutentificare) StocareSesiune.scrie(null)
        null
    }
}

fun deconecteaza(api: FirestoreRestApi) {
    api.conturi.deconecteaza()
    BazaLive.deconecteaza()
    StocareSesiune.scrie(null)
}

private suspend fun utilizatorConectat(api: FirestoreRestApi): Map<String, Any?> {
    val uid = api.conturi.sesiune!!.uid
    val id = api.citesteDocument("conturi", uid)?.get("utilizator")?.toString() ?: throw EroareAutentificare("Contul nu mai este activ.")
    return api.citesteDocument("utilizatori_sistem", id)?.plus("idDoc" to id) ?: throw EroareAutentificare("Contul nu mai este activ.")
}

/** Creează utilizatorul împreună cu contul lui. [date] nu trebuie să conțină PIN-ul. Întoarce null la succes sau mesajul erorii. */
suspend fun creeazaUtilizator(api: FirestoreRestApi, username: String, pin: String, date: Map<String, Any?>): String? {
    val cheie = cheieUtilizator(username)
    if (!usernameValid(username)) return "Numele de utilizator nu poate conține spații sau „/”."
    if (!pinValid(pin)) return "PIN-ul trebuie să aibă între 4 și 8 cifre."
    return cuContNou(api, pin) { uid, email ->
        listOf(
            Scriere("autentificare", cheie, mapOf("email" to email), doarDacaNuExista = true),
            Scriere("utilizatori_sistem", cheie, date + mapOf("username" to username.trim(), "uidCont" to uid), doarDacaNuExista = true),
            Scriere("conturi", uid, mapOf("utilizator" to cheie))
        )
    }
}

/** PIN nou pentru un utilizator existent: primește un cont nou, iar cel vechi pierde imediat accesul. */
suspend fun schimbaPin(api: FirestoreRestApi, user: Map<String, Any?>, pin: String): String? {
    if (!pinValid(pin)) return "PIN-ul trebuie să aibă între 4 și 8 cifre."
    val id = user["idDoc"].toString()
    val cheie = cheieUtilizator(user["username"]?.toString() ?: id)
    return cuContNou(api, pin) { uid, email ->
        listOfNotNull(
            Scriere("conturi", uid, mapOf("utilizator" to id)),
            Scriere("autentificare", cheie, mapOf("email" to email)),
            Scriere("utilizatori_sistem", id, mapOf("uidCont" to uid)),
            user["uidCont"]?.let { Scriere("conturi", it.toString(), sterge = true) }
        )
    }
}

suspend fun stergeUtilizator(api: FirestoreRestApi, user: Map<String, Any?>): Boolean {
    val id = user["idDoc"].toString()
    return api.scrieAtomic(listOfNotNull(
        Scriere("utilizatori_sistem", id, sterge = true),
        Scriere("autentificare", cheieUtilizator(user["username"]?.toString() ?: id), sterge = true),
        user["uidCont"]?.let { Scriere("conturi", it.toString(), sterge = true) }
    )) == RezultatScriere.OK
}

private suspend fun cuContNou(api: FirestoreRestApi, pin: String, scrieri: (uid: String, email: String) -> List<Scriere>): String? {
    val email = emailNou()
    return try {
        val cont = api.conturi.creeaza(email, parolaDinPin(pin))
        val rezultat = api.scrieAtomic(scrieri(cont.uid, email))
        if (rezultat != RezultatScriere.OK) api.conturi.sterge(cont)
        when (rezultat) {
            RezultatScriere.OK -> null
            RezultatScriere.EXISTA_DEJA -> "Există deja un utilizator cu acest nume."
            RezultatScriere.EROARE -> "Nu s-a putut salva. Verificați drepturile și conexiunea."
        }
    } catch (e: Exception) {
        "Nu s-a putut salva. Verificați conexiunea."
    }
}
