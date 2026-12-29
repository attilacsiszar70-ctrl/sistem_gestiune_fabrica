package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvertizareMentenantaTest {
    // 36 s / buc: 100 buc = 1 oră
    private fun utilaj(cod: String, interval: Float) = UtilajModel(
        id = cod, cod = cod, nume = "INV", atelier = "Atelier1", pieseAsociate = listOf("spatar"),
        durateOperareSecunde = mapOf("spatar" to 36.0), mentenantaIntervalOre = interval
    )
    private val comenzi = listOf(mapOf("retetaBOM" to listOf(mapOf("reperId" to "spatar", "atelierAsociat" to "Atelier1"))))
    private val raportari = listOf(mapOf("articolId" to "spatar", "cantitateOk" to 800L, "timestamp" to 5L, "atelier" to "Atelier1"))

    @Test
    fun aparDoarUtilajeleAjunseSauApropiate() {
        val lista = mentenanteScadente(listOf(utilaj("DEPARTE", 11f), utilaj("APROAPE", 10f), utilaj("FARA", 0f), utilaj("DEPASIT", 8f)), comenzi, raportari)
        assertEquals(listOf("DEPASIT · INV", "APROAPE · INV"), lista.map { it.nume })
        assertEquals(listOf(true, false), lista.map { it.depasita })
        assertEquals(8f, lista[0].ore, 0.001f)
    }

    @Test
    fun sculeleAparDoarResponsabiluluiDinSector() {
        val cuScule = utilaj("CNC", 0f).copy(scule = listOf(
            SculaModel("a", "Burghiu 8", listOf("spatar"), 8f), SculaModel("b", "Burghiu 10", listOf("spatar"), 9f), SculaModel("c", "Freză", listOf("spatar"), 100f)
        ))
        fun nume(functie: String, ferestre: Map<String, Any>, vararg ateliere: String) = sculeScadente(
            mapOf("functie" to functie, "drepturiFerestre" to ferestre, "drepturiAteliere" to ateliere.associateWith { true }), listOf(cuScule), comenzi, raportari
        ).map { it.nume to it.depasita }
        val asteptate = listOf("Burghiu 8 – CNC · INV" to true, "Burghiu 10 – CNC · INV" to false)
        assertEquals(asteptate, nume("Operator", mapOf(DREPT_SCULE to true), "Atelier1"))
        assertEquals(emptyList<Any>(), nume("Operator", mapOf(DREPT_SCULE to true), "Atelier0"))
        assertEquals(emptyList<Any>(), nume("Operator", emptyMap(), "Atelier1"))
        assertEquals(asteptate, nume("ADMIN", emptyMap()))
    }

    @Test
    fun cineVedeAvertizarea() {
        assertTrue(vedeAvertizareaMentenanta(mapOf("functie" to "ADMIN")))
        assertTrue(vedeAvertizareaMentenanta(mapOf("functie" to "Maistru Atelier 1")))
        assertTrue(vedeAvertizareaMentenanta(mapOf("functie" to "Inginer", "drepturiFerestre" to mapOf(DREPT_MENTENANTA to true))))
        assertFalse(vedeAvertizareaMentenanta(mapOf("functie" to "Operator")))
    }
}
