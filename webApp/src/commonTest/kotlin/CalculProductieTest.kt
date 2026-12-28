import productie.*
import kotlin.test.*

class CalculProductieTest {
    private fun comp(id: String, atelier: String, necesar: Long = 1, vararg extra: Pair<String, Any?>) =
        mapOf<String, Any?>("reperId" to id, "denumirePiesa" to id, "atelierAsociat" to atelier, "cantitateNecesara" to necesar) + extra

    private fun comanda(id: String, reteta: List<Map<String, Any?>>, buc: Long = 100) = mapOf<String, Any?>(
        "modelId" to id, "modelNume" to id.uppercase(), "cantitateScaune" to buc, "stare" to "In Lucru",
        "timestampLansare" to 1000L, "retetaBOM" to reteta)

    private val toate = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4")
    private fun piese(vararg c: Map<String, Any?>, istoric: List<Map<String, Any?>> = emptyList()) = pieseDeRaportat(c.toList(), emptyList(), istoric, toate)

    @Test fun timpulRomaniei() {
        assertEquals(DataOra(2026, 12, 25, 18, 47), dataOraRomania(1798217220000L))
        assertEquals("2026-M12", perioadaLuna(1798217220000L))
        assertEquals("2026-S52", perioadaSaptamana(1798217220000L))
        // 29.03.2026: ora se schimbă la 01:00 UTC (03:00 -> 04:00)
        assertEquals(2, dataOraRomania(1774745999000L).ora)
        assertEquals(4, dataOraRomania(1774746000000L).ora)
        // 01.01.2027 este în săptămâna 53 din 2026
        assertEquals("2026-S53", perioadaSaptamana(1798797600000L))
    }

    @Test fun neconformeleConsumaDarNuIntraPeRaft() {
        val p = piese(comanda("m", listOf(comp("brut", "Atelier0", 1, "subansambluDestinatie" to "picior"), comp("picior", "Atelier1"))))
            .first { it.reperId == "picior" }
        val m = modificariStoc(p, 10, 2)
        assertEquals(listOf("picior_Atelier1" to 10L, "brut_Atelier0" to -12L), m.map { it.idPreferat to it.delta })
        assertEquals(listOf("brut_Atelier0" to -2L), modificariStoc(p, 0, 2).map { it.idPreferat to it.delta })
    }

    @Test fun ambalareaConsumaDupaReteta() {
        val p = piese(comanda("m", listOf(comp("agregat", "Atelier2", 2), comp("cutie", "Atelier4"),
            comp("picior", "Atelier1", 4), comp("traversa", "Atelier1", 1, "subansambluDestinatie" to "agregat"))))
            .first { it.reperId == "m" }
        assertEquals(mapOf("m_Atelier4" to 5L, "agregat_Atelier2" to -10L, "cutie_Atelier4" to -5L, "picior_Atelier1" to -20L),
            modificariStoc(p, 5, 0).associate { it.idPreferat to it.delta })
    }

    @Test fun montajulImparteReperulIntreSubansamble() {
        val reteta = listOf(comp("fata", "Atelier2"), comp("spate", "Atelier2"),
            comp("traversa", "Atelier1", 2, "subansambleList" to listOf("fata", "spate")),
            comp("surub", "Atelier1", 6, "subansambleList" to listOf("fata", "spate"), "cantitatiSubansamble" to mapOf("fata" to 4L, "spate" to 2L)))
        val fata = piese(comanda("m", reteta)).first { it.reperId == "fata" }
        assertEquals(mapOf("fata_Atelier2" to 3L, "traversa_Atelier1" to -3L, "surub_Atelier1" to -12L),
            modificariStoc(fata, 3, 0).associate { it.idPreferat to it.delta })
    }

    @Test fun fazaUrmatoareConsumaFazaDinainte() {
        val lista = piese(comanda("m", listOf(comp("brut", "Atelier0", 1, "subansambluDestinatie" to "sezut"),
            comp("sezut", "Atelier3", 1, "fazaPrelucrare" to "Șlefuit, UV"))))
        val (prima, ultima) = lista.filter { it.atelier == "Atelier3" }
        assertEquals("sezut__slefuit", prima.reperId)
        assertEquals(mapOf("sezut__slefuit_Atelier3" to 7L, "brut_Atelier0" to -7L), modificariStoc(prima, 7, 0).associate { it.idPreferat to it.delta })
        assertEquals(mapOf("sezut_Atelier3" to 7L, "sezut__slefuit_Atelier3" to -8L), modificariStoc(ultima, 7, 1).associate { it.idPreferat to it.delta })
        assertEquals("sezut__slefuit_Atelier3", documentRaport(ultima, 7, 1, "", "ion", 1L)["consumaStocFaza"])
    }

    @Test fun reperulComunSeCumuleaza() {
        val r = listOf(comp("sezut", "Atelier0"))
        val istoric = listOf(
            mapOf<String, Any?>("articolId" to "sezut", "atelier" to "Atelier0", "cantitateOk" to 20L, "cantitateRebut" to 3L, "timestamp" to 2000L),
            mapOf<String, Any?>("articolId" to "sezut", "atelier" to "Atelier0", "cantitateOk" to 50L, "timestamp" to 10L)) // înainte de lansare
        val p = piese(comanda("black", r), comanda("white", r, 60), istoric = istoric).single { it.atelier == "Atelier0" }
        assertEquals("COMUN: BLACK, WHITE", p.modelNume)
        assertEquals(listOf(160, 20, 3), listOf(p.tinta, p.realizat, p.neconforme))
        assertEquals("sezut_Atelier0", p.idDocStoc)
    }

    @Test fun raportulVechiFaraModelSeNumaraLaReperulUnic() {
        val vechi = { id: String -> mapOf<String, Any?>("articolId" to id, "atelier" to "Atelier2", "cantitateOk" to 70L, "timestamp" to 2000L) }
        val p = piese(comanda("oak5", listOf(comp("agregat5", "Atelier2"), comp("comun", "Atelier2"))), comanda("oak49", listOf(comp("comun", "Atelier2"))),
            istoric = listOf(vechi("agregat5"), vechi("comun"), vechi("agregat5") + ("modelId" to "oak49")))
        assertEquals(70, p.single { it.reperId == "agregat5" }.realizat)
        assertEquals(listOf(0, 0), p.filter { it.reperId == "comun" }.map { it.realizat })
    }

    @Test fun drepturi() {
        assertEquals(toate, ateliereCuDreptDeRaportare(mapOf("functie" to "Maistru")))
        assertEquals(listOf("Atelier1"), ateliereCuDreptDeRaportare(mapOf("functie" to "Operator", "drepturiAteliere" to mapOf("Atelier1" to true, "Atelier2" to false))))
        assertEquals(emptyList(), ateliereCuDreptDeRaportare(emptyMap()))
    }
}
