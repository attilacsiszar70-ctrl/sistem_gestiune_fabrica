import firebase.RezultatScriere
import kotlinx.coroutines.runBlocking
import productie.*
import kotlin.test.*

class SalvareRaportEmulatorTest {
    @Test fun salveazaTotSauNimicSiNuDubleaza() {
        if (!EmulatoareLocale.pornite) return println("SARIT: fara emulatoare")
        EmulatoareLocale.goleste()
        runBlocking {
            EmulatoareLocale.pune("utilizatori_sistem/tester", EmulatoareLocale.user("Admin", "tester"))
            EmulatoareLocale.cont("tester", "1234")
            val api = EmulatoareLocale.api()
            api.conturi.conecteaza("tester@conturi.fabrica.invalid", cont.parolaDinPin("1234"))
            assertTrue(api.setDocument("stocuri_faze", "picior_Atelier1", mapOf("stocDisponibil" to 5L, "faza" to "Faza 1")))
            assertTrue(api.setDocument("stocuri_faze", "brut", mapOf("stocDisponibil" to 100L)))
            assertTrue(api.setDocument("stocuri_consumabile", "lac_uv", mapOf("stocDisponibil" to 10.0)))
            val reteta = listOf<Map<String, Any?>>(
                mapOf("reperId" to "brut", "atelierAsociat" to "Atelier0", "subansambluDestinatie" to "picior"),
                mapOf("reperId" to "picior", "denumirePiesa" to "Picior față", "atelierAsociat" to "Atelier1",
                    "consumabileList" to listOf(mapOf("numeConsumabil" to "Lac UV", "normaPerBuc" to 0.5, "unitate" to "l"))))
            val comanda = mapOf<String, Any?>("modelId" to "m", "modelNume" to "Model", "cantitateScaune" to 100L, "retetaBOM" to reteta)
            val piesa = pieseDeRaportat(listOf(comanda), emptyList(), emptyList(), listOf("Atelier1")).single()

            val acum = acumMs()
            suspend fun trimite() = salveazaRaport(api, piesa, 10, 2, "zgârieturi", "ion", "ion_1", acum)
            assertEquals(RezultatScriere.OK, trimite())
            assertEquals(RezultatScriere.EXISTA_DEJA, trimite()) // reîncercare: nu mai modifică nimic

            val stoc = api.citesteDocumente("stocuri_faze", listOf("picior_Atelier1", "brut", "brut_Atelier0"))!!
            assertEquals(15L, stoc["picior_Atelier1"]!!["stocDisponibil"])
            assertEquals("Faza 1", stoc["picior_Atelier1"]!!["faza"])
            assertEquals(88L, stoc["brut"]!!["stocDisponibil"])
            assertNull(stoc["brut_Atelier0"])
            assertEquals(4.0, (api.getDocument("stocuri_consumabile", "lac_uv")!!["stocDisponibil"] as Number).toDouble())
            assertEquals(1, api.getCollection("istoric_consumabile").size)
            val raport = api.getCollection("istoric_productie").single()
            assertEquals(listOf<Any?>(10L, 2L, "zgârieturi", acum), listOf("cantitateOk", "cantitateRebut", "motivNeconform", "timestamp").map { raport[it] })
            println("EMULATOR OK")
        }
    }
}
