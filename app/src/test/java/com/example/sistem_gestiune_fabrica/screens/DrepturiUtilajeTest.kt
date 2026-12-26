package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrepturiUtilajeTest {
    private fun user(functie: String, ferestre: Map<String, Any> = emptyMap(), ateliere: Map<String, Any> = emptyMap()) =
        mapOf("functie" to functie, "drepturiFerestre" to ferestre, "drepturiAteliere" to ateliere)

    @Test
    fun mentenantaDoarCuDreptulBifat() {
        assertTrue(poateModificaMentenanta(user("Inginer", mapOf(DREPT_MENTENANTA to true))))
        assertFalse(poateModificaMentenanta(user("ADMIN")))
        assertFalse(poateModificaMentenanta(user("Operator", ateliere = mapOf("Atelier1" to true))))
        assertFalse(poateModificaMentenanta(user("Inginer", mapOf(DREPT_MENTENANTA to true, "doar_citire" to true))))
        assertFalse(poateModificaMentenanta(emptyMap()))
    }

    @Test
    fun sculeleDoarResponsabilulPeSectorulLui() {
        val resp = mapOf(DREPT_SCULE to true)
        val operator = user("Operator", resp, mapOf("Atelier1" to true, "Atelier2" to false))
        // Fără dreptul de responsabil, sectorul bifat nu ajunge
        assertFalse(poateModificaScule(user("Operator", ateliere = mapOf("Atelier1" to true)), setOf("Atelier1")))
        assertTrue(poateModificaScule(operator, setOf("Atelier1")))
        assertFalse(poateModificaScule(operator, setOf("Atelier2")))
        assertFalse(poateModificaScule(operator, emptySet()))
        assertFalse(poateModificaScule(user("Inginer", mapOf(DREPT_MENTENANTA to true)), setOf("Atelier1")))
        assertFalse(poateModificaScule(user("Operator", resp + ("doar_citire" to true), mapOf("Atelier1" to true)), setOf("Atelier1")))
        assertTrue(poateModificaScule(user("Operator", resp, mapOf("AtelierO" to "true")), setOf("Atelier0")))
    }

    @Test
    fun sectorulVineDePeUtilajSauDinPiese() {
        val repere = listOf(
            mapOf("reperId" to "picior", "atelierAsociat" to "Atelier1"),
            mapOf("reperId" to "spatar", "atelierAsociat" to "Atelier3")
        )
        val utilaj = UtilajModel(id = "u", atelier = "", pieseAsociate = listOf("picior"))
        assertEquals(setOf("Atelier1"), sectoareUtilaj(utilaj, repere))
        assertEquals(setOf("Atelier1"), sectoareUtilaj(utilaj.copy(atelier = "Hala nouă"), repere))
        assertEquals(setOf("Atelier3"), sectoareUtilaj(utilaj.copy(atelier = "Atelier3"), repere))
        assertEquals(setOf("Atelier0"), sectoareUtilaj(utilaj.copy(atelier = "AtelierO"), repere))
    }

    @Test
    fun hartaDoarPentruAdmin() {
        assertTrue(poateModificaHarta(user("Admin")))
        assertFalse(poateModificaHarta(user("MAISTRU")))
        assertFalse(poateModificaHarta(user("Inginer", mapOf(DREPT_MENTENANTA to true))))
        assertFalse(poateModificaHarta(user("ADMIN", mapOf("doar_citire" to true))))
        assertFalse(poateModificaHarta(emptyMap()))
    }
}
