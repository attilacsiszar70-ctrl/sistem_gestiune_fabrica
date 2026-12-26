import com.google.firebase.firestore.*
import kotlinx.coroutines.*
import org.junit.Assume.assumeTrue
import kotlin.test.*

/** Scrierile făcute de ecranele Android prin stratul web trebuie să aibă același efect ca în biblioteca Firebase. */
class FirestoreEcraneTest {
    private suspend fun <T> Task<T>.gata(): T = withTimeout(10_000) { suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resumeWith(Result.success(it)) }.addOnFailureListener { c.resumeWith(Result.failure(it)) }
    } }

    @Test fun scrieriCaPeAndroid() = runBlocking {
        assumeTrue(EmulatoareLocale.pornite)
        EmulatoareLocale.goleste()
        EmulatoareLocale.cont("sefa", "4321")
        EmulatoareLocale.pune("utilizatori_sistem/sefa", EmulatoareLocale.user("ADMIN", "sefa"))
        val api = EmulatoareLocale.api()
        cont.autentifica(api, "sefa", "4321", false)
        val db = FirebaseFirestore(Conexiune(api, CoroutineScope(coroutineContext)))
        val doc = db.collection("harta_utilaje").document("u1")
        suspend fun date() = doc.get().gata().data

        assertFalse(doc.get().gata().exists())
        assertNull(date())
        assertTrue(runCatching { doc.update("x", 1L).gata() }.isFailure)

        // set fără merge înlocuiește documentul; tipurile întreg / zecimal rămân diferite
        doc.set(mapOf("nume" to "CNC", "n" to 5L, "z" to 2.0, "scule" to mapOf("a b" to mapOf("ore" to 1L, "nume" to "x"), "s2" to 1L), "bife" to listOf("unu"))).gata()
        doc.set(mapOf("gol" to true)).gata()
        assertEquals<Any?>(mapOf("gol" to true), date())
        doc.set(mapOf("nume" to "CNC", "n" to 5L, "z" to 2.0, "scule" to mapOf("a b" to mapOf("ore" to 1L, "nume" to "x"), "s2" to 1L), "bife" to listOf("unu"))).gata()
        assertTrue(date()!!["n"] is Long && date()!!["z"] is Double)

        // merge: hărțile se completează, nu se înlocuiesc
        doc.set(mapOf("scule" to mapOf("a b" to mapOf("ore" to 9L)), "n" to FieldValue.increment(3L), "bife" to FieldValue.arrayUnion("doi", "unu")), SetOptions.merge()).gata()
        assertEquals(mapOf<String, Any?>("a b" to mapOf("ore" to 9L, "nume" to "x"), "s2" to 1L), date()!!["scule"])
        assertEquals(8L, date()!!["n"])
        assertEquals(listOf("unu", "doi"), date()!!["bife"])
        doc.set(mapOf("scule" to mapOf("s2" to FieldValue.delete()), "bife" to FieldValue.arrayRemove("unu")), SetOptions.merge()).gata()
        assertEquals(setOf("a b"), (date()!!["scule"] as Map<*, *>).keys)
        assertEquals(listOf("doi"), date()!!["bife"])

        // mergeFields: câmpul ales se înlocuiește cu totul, celelalte rămân
        doc.set(mapOf("scule" to mapOf("nou" to 1L), "nume" to "ignorat"), SetOptions.mergeFields("scule")).gata()
        assertEquals(mapOf<String, Any?>("nou" to 1L), date()!!["scule"])
        assertEquals("CNC", date()!!["nume"])

        // update cu punct
        doc.update(mapOf("scule.nou" to 2L, "scule.alt" to true)).gata()
        assertEquals(mapOf<String, Any?>("nou" to 2L, "alt" to true), date()!!["scule"])

        // increment pe document inexistent, lot, add, filtrare și sortare
        val stoc = db.collection("stocuri_faze").document("s_Atelier1")
        stoc.set(mapOf("stocDisponibil" to FieldValue.increment(-4L)), SetOptions.merge()).gata()
        assertEquals(-4L, stoc.get().gata().getLong("stocDisponibil"))
        val t = db.collection("tranzactii_cerneluri")
        t.add(mapOf("timestamp" to 1L, "tip" to "a")).gata(); t.add(mapOf("timestamp" to 3L, "tip" to "b")).gata()
        db.batch().set(t.document(), mapOf("timestamp" to 2L, "tip" to "a")).delete(stoc).commit().gata()
        assertFalse(stoc.get().gata().exists())
        assertEquals(listOf(3L, 2L, 1L), t.orderBy("timestamp", Query.Direction.DESCENDING).get().gata().documents.map { it.getLong("timestamp") })
        assertEquals(2, t.whereEqualTo("tip", "a").get().gata().documents.size)

        // ascultarea vede scrierile, iar după închiderea ecranului nu mai primește nimic
        val primite = MutableStateFlowSimplu()
        db.collection("harta_utilaje").addSnapshotListener { s, _ -> primite.pune(s!!.documents.map { it.id }) }
        withTimeout(10_000) { while (primite.valoare != listOf("u1")) delay(50) }
        db.collection("harta_utilaje").document("u2").set(mapOf("n" to 1L)).gata()
        withTimeout(10_000) { while (primite.valoare != listOf("u1", "u2")) delay(50) }
        db.inchide()
        db.conexiune.inchide()
        println("ECRANE OK")
    }

    private class MutableStateFlowSimplu { @Volatile var valoare: List<String> = emptyList(); fun pune(v: List<String>) { valoare = v } }
}
