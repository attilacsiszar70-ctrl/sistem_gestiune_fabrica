package com.example.sistem_gestiune_fabrica

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.Normalizer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class EroareAutentificare(mesaj: String, val dateGresite: Boolean = false) : Exception(mesaj)

private const val DATE_GRESITE = "Utilizator sau PIN incorect."
private const val FARA_CONEXIUNE = "Conectarea nu a reușit. Verificați conexiunea la internet."

private suspend fun <T> Task<T>.asteapta(): T = suspendCancellableCoroutine { c ->
    addOnCompleteListener { t ->
        val eroare = t.exception
        if (t.isSuccessful) c.resume(t.result) else c.resumeWithException(eroare ?: IllegalStateException("Operație anulată"))
    }
}

/**
 * Utilizatorii se conectează cu același nume și PIN pe Android și pe web. Regulile sunt comune cu webApp (cont/Autentificare.kt):
 *  - autentificare/{nume cu litere mici, fără diacritice}.email -> contul Firebase al utilizatorului
 *  - conturi/{uid}.utilizator                             -> documentul din utilizatori_sistem
 *  - parola contului este PIN-ul cu un prefix, fiindcă Firebase cere minimum 6 caractere
 */
object Autentificare {
    private val auth get() = FirebaseAuth.getInstance()
    val uid: String? get() = auth.currentUser?.uid

    internal fun cheie(username: String) =
        Normalizer.normalize(username.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    private fun parola(pin: String) = "fabrica-${pin.trim()}"

    suspend fun conecteaza(firestore: FirebaseFirestore, username: String, pin: String): Map<String, Any> = cuMesaj {
        val cheie = cheie(username)
        if (cheie.isEmpty() || cheie.contains('/')) throw EroareAutentificare(DATE_GRESITE, dateGresite = true)
        val email = firestore.collection("autentificare").document(cheie).get().asteapta().getString("email")
            ?: throw EroareAutentificare(DATE_GRESITE, dateGresite = true)
        auth.signInWithEmailAndPassword(email, parola(pin)).asteapta()
        try {
            utilizatorConectat(firestore)
        } catch (e: Exception) {
            auth.signOut()
            throw e
        }
    }

    /** Utilizatorul rămas conectat pe acest telefon, sau null dacă trebuie să se conecteze. */
    suspend fun reiaSesiunea(firestore: FirebaseFirestore): Map<String, Any>? =
        if (auth.currentUser == null) null else cuMesaj { utilizatorConectat(firestore) }

    fun deconecteaza() = auth.signOut()

    private suspend fun utilizatorConectat(firestore: FirebaseFirestore): Map<String, Any> {
        val idCont = auth.currentUser!!.uid
        val id = firestore.collection("conturi").document(idCont).get().asteapta().getString("utilizator")
            ?: throw EroareAutentificare("Contul nu mai este activ.", dateGresite = true)
        val doc = firestore.collection("utilizatori_sistem").document(id).get().asteapta()
        val date = doc.data ?: throw EroareAutentificare("Contul nu mai este activ.", dateGresite = true)
        return date + ("idDoc" to doc.id)
    }

    /** Creează utilizatorul împreună cu contul lui. PIN-ul nu ajunge în baza de date. */
    suspend fun creeazaUtilizator(firestore: FirebaseFirestore, username: String, pin: String, date: Map<String, Any>) {
        val nume = username.trim()
        if (nume.any { it.isWhitespace() || it == '/' }) throw EroareAutentificare("Numele de utilizator nu poate conține spații sau „/”.")
        val cheie = cheie(username)
        val docUser = firestore.collection("utilizatori_sistem").document(cheie)
        val docLogin = firestore.collection("autentificare").document(cheie)
        cuMesaj {
            if (docUser.get().asteapta().exists() || docLogin.get().asteapta().exists()) throw EroareAutentificare("Există deja un utilizator cu acest nume.")
            cuContNou(firestore, pin) { idCont, email, docCont ->
                set(docCont, mapOf("utilizator" to cheie))
                set(docLogin, mapOf("email" to email))
                set(docUser, date + mapOf("username" to nume, "uidCont" to idCont))
            }
        }
    }

    /** PIN nou pentru un utilizator existent: primește un cont nou, iar cel vechi pierde imediat accesul. */
    suspend fun schimbaPin(firestore: FirebaseFirestore, user: Map<String, Any>, pin: String) {
        val id = user["idDoc"].toString()
        val contVechi = user["uidCont"]?.toString()
        cuMesaj {
            cuContNou(firestore, pin) { idCont, email, docCont ->
                set(docCont, mapOf("utilizator" to id))
                set(firestore.collection("autentificare").document(cheie(user["username"]?.toString() ?: id)), mapOf("email" to email))
                update(firestore.collection("utilizatori_sistem").document(id), "uidCont", idCont)
                if (!contVechi.isNullOrEmpty()) delete(firestore.collection("conturi").document(contVechi))
            }
        }
    }

    private suspend fun cuContNou(
        firestore: FirebaseFirestore,
        pin: String,
        scrie: WriteBatch.(idCont: String, email: String, docCont: DocumentReference) -> Unit
    ) {
        if (pin.length !in 4..8 || pin.any { it !in '0'..'9' }) throw EroareAutentificare("PIN-ul trebuie să aibă între 4 și 8 cifre.")
        // Contul nou se creează într-o instanță separată, ca administratorul să rămână conectat
        val app = FirebaseApp.getInstance()
        val authSecundar = FirebaseAuth.getInstance(
            FirebaseApp.getApps(app.applicationContext).find { it.name == "conturi-noi" }
                ?: FirebaseApp.initializeApp(app.applicationContext, app.options, "conturi-noi")
        )
        val email = "u${java.util.UUID.randomUUID().toString().replace("-", "").take(20)}@conturi.fabrica.invalid"
        val cont = authSecundar.createUserWithEmailAndPassword(email, parola(pin)).asteapta().user!!
        try {
            firestore.batch().apply { scrie(cont.uid, email, firestore.collection("conturi").document(cont.uid)) }.commit().asteapta()
        } catch (e: Exception) {
            runCatching { cont.delete().asteapta() }
            throw e
        } finally {
            authSecundar.signOut()
        }
    }

    private suspend fun <T> cuMesaj(actiune: suspend () -> T): T = try {
        actiune()
    } catch (e: EroareAutentificare) {
        throw e
    } catch (e: FirebaseTooManyRequestsException) {
        throw EroareAutentificare("Prea multe încercări. Așteptați câteva minute.")
    } catch (e: FirebaseNetworkException) {
        throw EroareAutentificare(FARA_CONEXIUNE)
    } catch (e: FirebaseAuthException) {
        throw EroareAutentificare(DATE_GRESITE, dateGresite = true)
    } catch (e: FirebaseFirestoreException) {
        throw EroareAutentificare(if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) "Nu aveți acces. Conectați-vă din nou." else FARA_CONEXIUNE)
    }
}
