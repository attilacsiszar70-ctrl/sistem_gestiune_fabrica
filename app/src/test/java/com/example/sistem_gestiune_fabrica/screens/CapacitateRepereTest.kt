package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CapacitateRepereTest {
    private fun comp(atelier: String, id: String, nume: String, dest: String = "", faze: String = "", buc: Long = 1) = mapOf(
        "atelierAsociat" to atelier, "reperId" to id, "denumirePiesa" to nume, "subansambluDestinatie" to dest, "fazaPrelucrare" to faze, "cantitateNecesara" to buc
    )
    private fun stoc(id: String, buc: Long) = mapOf<String, Any>("idDoc" to id, "stocDisponibil" to buc)
    private fun raport(id: String, atelier: String, buc: Long, ts: Long = 20, model: String = "m") =
        mapOf("articolId" to id, "atelier" to atelier, "cantitateOk" to buc, "timestamp" to ts, "modelId" to model)

    private val lot = mapOf(
        "modelId" to "m", "cantitateScaune" to 100L, "timestampLansare" to 10L,
        "retetaBOM" to listOf(
            comp("Atelier0", "picior", "Picior", "digital print"),
            comp("Atelier0", "sezut", "Sezut", "atelier3"),
            comp("Atelier0", "traversa", "Traversa", "atelier3", buc = 2),
            comp("Atelier1", "picior", "Picior", "agregat"),
            comp("Atelier1", "spatar", "Spatar", "agregat", buc = 3),
            comp("Atelier3", "sezut_white", "Sezut White", faze = "Pulverizat, UV"),
            comp("Atelier3", "traversa_white", "Traversa White", buc = 2)
        )
    )
    private val stocuri = listOf(stoc("picior_Atelier0", 40), stoc("sezut_Atelier0", 25), stoc("traversa_Atelier0", -5), stoc("sezut_white__pulverizat_Atelier3", 7))

    @Test
    fun digitalPrintEsteLimitatDePieseleDinAtelier0() {
        val rap = listOf(raport("picior", "Atelier1", 30), raport("picior", "Atelier1", 99, ts = 5), raport("picior", "Atelier0", 80), raport("picior", "Atelier1", 9, model = "alt"))
        val (spatar, picior) = repereDeLucrat(lot, "Atelier1", stocuri, rap)
        assertEquals(40, picior.dinStoc)
        assertEquals(70, picior.ramas)
        // Fără piesă brută în rețetă rămâne doar planul
        assertNull(spatar.dinStoc)
        assertEquals(300, spatar.ramas)
    }

    @Test
    fun vopsitoriaTineContDeFazeSiDeStoculNegativ() {
        val repere = repereDeLucrat(lot, "Atelier3", stocuri, emptyList())
        assertEquals(listOf("Traversa White", "Sezut White – Pulverizat", "Sezut White – UV"), repere.map { it.denumire })
        // Pulverizat ia șezutul brut, UV ia ce a ieșit de la pulverizat, iar stocul negativ înseamnă zero
        assertEquals(listOf<Int?>(0, 25, 7), repere.map { it.dinStoc })
        assertEquals(listOf(listOf("Traversa"), listOf("Sezut"), listOf("Sezut White – Pulverizat")), repere.map { r -> r.surse.map { it.denumire } })
    }

    @Test
    fun prelucrareaArataCatMaiEDinPlan() {
        // Raportările din Atelier0 sunt comune mai multor produse și nu au model
        val repere = repereDeLucrat(lot, "Atelier0", stocuri, listOf(raport("traversa", "Atelier0", 150, model = "")))
        assertEquals(listOf(100, 100, 50), repere.map { it.ramas })
        assertEquals(listOf<Int?>(null, null, null), repere.map { it.dinStoc })
    }

    @Test
    fun ordineaDupaCantitateaRamasa() {
        val rap = listOf(raport("picior", "Atelier0", 100, model = ""), raport("sezut", "Atelier0", 10, model = ""), raport("traversa", "Atelier0", 180, model = ""))
        assertEquals(listOf("Sezut" to 90, "Traversa" to 20, "Picior" to 0), repereDeLucrat(lot, "Atelier0", stocuri, rap).map { it.denumire to it.ramas })
    }

    @Test
    fun repereleComuneDinAtelier0AparOSinguraData() {
        fun rosentorp(culoare: String, scaune: Long, lansare: Long?) = mapOf(
            "modelId" to "rosentorp_$culoare", "modelNume" to "ROSENTORP ${culoare.uppercase()}", "cantitateScaune" to scaune, "timestampLansare" to lansare,
            "retetaBOM" to listOf(comp("Atelier0", "picior", "Picior"), comp("Atelier0", "traversa", "Traversa", buc = 2), comp("Atelier0", "doar_$culoare", "Doar $culoare"))
        )
        val loturi = listOf(rosentorp("white", 5000, 10), rosentorp("black", 100, null))
        val rap = listOf(raport("picior", "Atelier0", 40, model = ""), raport("picior", "Atelier0", 7, ts = 5, model = ""))
        val grup = repereComuneAtelier0(loturi, emptyList(), rap).single()
        assertEquals("COMUN: ROSENTORP BLACK / WHITE", grup.titlu)
        assertEquals(listOf("Traversa" to 10200, "Picior" to 5060), grup.repere.map { it.denumire to it.ramas })
        assertEquals(listOf("Doar white"), faraComune("rosentorp_white", repereDeLucrat(loturi[0], "Atelier0", emptyList(), rap), listOf(grup)).map { it.denumire })
        assertEquals(emptyList<GrupComun>(), repereComuneAtelier0(loturi.take(1), emptyList(), rap))
    }

    @Test
    fun produseleDupaSector() {
        val burfjord = mapOf("retetaBOM" to listOf(comp("Atelier1", "picior_12", "Picior 12.5")))
        assertEquals(listOf("Atelier1", "Atelier4"), SECTOARE_FABRICA.map { it.first }.filter { produsInSector(burfjord, it) })
        assertEquals(listOf("Atelier0", "Atelier1", "Atelier3", "Atelier4"), SECTOARE_FABRICA.map { it.first }.filter { produsInSector(lot, it) })
        assertEquals(emptyList<String>(), SECTOARE_FABRICA.map { it.first }.filter { produsInSector(mapOf("retetaBOM" to emptyList<Any>()), it) })
    }

    @Test
    fun sectoareleDupaDrepturi() {
        val toate = SECTOARE_FABRICA.map { it.first }
        assertEquals(toate, sectoareVizibile(mapOf("functie" to "ADMIN")))
        assertEquals(toate, sectoareVizibile(mapOf("functie" to "Operator", "drepturiFerestre" to mapOf("doar_citire" to true))))
        assertEquals(listOf("Atelier0", "Atelier3"), sectoareVizibile(mapOf("functie" to "Operator", "drepturiAteliere" to mapOf("AtelierO" to true, "Atelier1" to false, "Atelier3" to "true"))))
        assertEquals(emptyList<String>(), sectoareVizibile(mapOf("functie" to "Operator")))
    }
}
