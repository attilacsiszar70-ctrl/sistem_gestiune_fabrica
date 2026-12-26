package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChecklistMentenantaTest {
    @Test
    fun exempluDoarCandUtilajulNuAreLista() {
        assertEquals(CHECKLIST_EXEMPLU, citesteChecklist(null))
        assertEquals(emptyList<String>(), citesteChecklist(emptyList<String>()))
        assertEquals(listOf("Ulei"), citesteChecklist(listOf(" Ulei ", "", "Ulei")))
    }

    @Test
    fun bifeleVerificarilorSterseNuConteaza() {
        assertEquals(listOf("Ulei") to listOf("Curele"), imparteChecklist(listOf("Ulei", "Curele"), listOf("Rulment", "Ulei")))
    }

    @Test
    fun nuAdaugaVerificariGoaleSauDuble() {
        assertEquals(listOf("Ulei", "Filtru"), adaugaVerificare(listOf("Ulei"), " Filtru "))
        assertNull(adaugaVerificare(listOf("Ulei"), "ulei"))
        assertNull(adaugaVerificare(listOf("Ulei"), "  "))
    }
}
