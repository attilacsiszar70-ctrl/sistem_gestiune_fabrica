import cont.*
import productie.*
import screens.textProcentNeconform
import kotlin.test.*

class PanouTest {
    private val comanda = mapOf<String, Any?>("modelId" to "m", "cantitateScaune" to 100L, "timestampLansare" to 1000L, "retetaBOM" to listOf(
        mapOf("reperId" to "a", "atelierAsociat" to "AtelierO", "cantitateNecesara" to 1L),
        mapOf("reperId" to "b", "atelierAsociat" to "Atelier0", "cantitateNecesara" to 2L)))
    private fun raport(id: String, atelier: String, ok: Long, ts: Long = 2000L) =
        mapOf<String, Any?>("articolId" to id, "atelier" to atelier, "cantitateOk" to ok, "timestamp" to ts)

    @Test fun progresulPeAtelier() {
        val istoric = listOf(raport("a", "Atelier0", 150), raport("b", "Atelier0", 50), raport("b", "Atelier0", 99, ts = 1), raport("m", "Atelier4", 25))
        // 150 la „a” se limitează la ținta de 100; raportul dinaintea lansării nu contează
        assertEquals(Progres(0.5f, "150 / 300 buc"), progresAtelier(comanda, istoric, "Atelier0"))
        assertEquals(Progres(0.25f, "25 / 100 buc ambalate"), progresAtelier(comanda, istoric, "Atelier4"))
        assertEquals("Fără piese în rețetă", progresAtelier(comanda, istoric, "Atelier2").text)
        assertEquals("0 / 0 buc", progresAtelier(null, istoric, "Atelier0").text)
    }

    @Test fun stocurilePrimescDenumire() {
        val c = mapOf<String, Any?>("modelId" to "m", "modelNume" to "Scaun M (2026)", "retetaBOM" to listOf(mapOf("reperId" to "sezut", "denumirePiesa" to "Șezut")))
        val s = stocuriCuDenumiri(listOf("sezut_Atelier3", "sezut_m_Atelier1", "vechi_Atelier2", "m_Atelier4", "sezut").map { mapOf("idDoc" to it) }, listOf(c))
            .associate { it["idDoc"] to "${it["eticheta"]} | ${it["detaliu"]}" }
        assertEquals("Șezut | Atelierul 3 • Scaun M • Cod: sezut", s["sezut_Atelier3"])
        assertEquals("Șezut | Atelierul 1 • Scaun M • Cod: sezut_m", s["sezut_m_Atelier1"])
        assertEquals("vechi | Atelierul 2 • Cod: vechi", s["vechi_Atelier2"])
        assertEquals("Scaun Complet Ambalat | Atelierul 4 • Scaun M • Cod: m", s["m_Atelier4"])
        assertEquals("Șezut | Scaun M • Cod: sezut", s["sezut"])
    }

    @Test fun procentulDeNeconforme() {
        assertEquals(listOf("20%", "2,5%", "<0,1%", "", ""), listOf(
            textProcentNeconform(2, 10), textProcentNeconform(1, 40), textProcentNeconform(1, 9999), textProcentNeconform(0, 10), textProcentNeconform(3, 0)))
    }

    @Test fun datelorDeConectare() {
        assertEquals("ion", cheieUtilizator(" ION "))
        assertEquals(listOf("catalina", "catalina", "stefan"), listOf("Cătălina", "catalina", "ȘTEFAN").map(::cheieUtilizator))
        assertEquals("fabrica-1234", parolaDinPin(" 1234 "))
        assertEquals(listOf(true, true, false, false), listOf("1234", "12345678", "123", "12a4").map(::pinValid))
        assertFalse(usernameValid("ion pop")); assertFalse(usernameValid("a/b")); assertTrue(usernameValid("ion.pop"))
    }
}
