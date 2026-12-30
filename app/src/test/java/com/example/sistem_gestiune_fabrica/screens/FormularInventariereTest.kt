package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class FormularInventariereTest {
    private fun stoc(id: String, denumire: String, atelier: String, model: String, stoc: Int) =
        StocInventariere(id, denumire, atelier, model, 0, stoc, 0)

    @Test fun fiecareAtelierAreFormularulLui() {
        val formulare = formulareInventariere(listOf(
            stoc("s", "Spătar", "Atelier2", "Scaun A", 5),
            stoc("p", "Picior", "Atelier1", "Scaun A", 40),
            stoc("l", "Lonjeron", "Atelier1", "Scaun A", -3)
        ))
        assertEquals(listOf("Atelier1", "Atelier2"), formulare.map { it.atelier })
        assertEquals(listOf("Lonjeron" to -3, "Picior" to 40), formulare[0].grupe.single().randuri.map { it.denumire to it.stoc })
    }

    @Test fun reperulComunApareOSinguraData() {
        val grupa = formulareInventariere(listOf(
            stoc("p", "Picior", "Atelier1", "Scaun B", 40),
            stoc("p", "Picior", "Atelier1", "Scaun A", 40)
        )).single().grupe.single()
        assertEquals(true, grupa.comune)
        assertEquals(listOf(RandFormular("Picior", listOf("Scaun A", "Scaun B").joinToString(", ") { numeProdusScurt(it).uppercase() }, 40)), grupa.randuri)
    }

    @Test fun repereleSuntGrupatePeScauneIarCeleComuneSuntUltimele() {
        val grupe = formulareInventariere(listOf(
            stoc("c", "Colțar", "Atelier1", "Viena", 1),
            stoc("c", "Colțar", "Atelier1", "Milano", 1),
            stoc("s", "Spătar", "Atelier1", "Viena", 2),
            stoc("p", "Picior", "Atelier1", "Viena", 3),
            stoc("t", "Traversă", "Atelier1", "Milano", 4)
        )).single().grupe
        assertEquals(listOf(listOf("Traversă"), listOf("Picior", "Spătar"), listOf("Colțar")), grupe.map { g -> g.randuri.map { it.denumire } })
        assertEquals(listOf("MILANO", "VIENA"), grupe.filter { !it.comune }.map { it.titlu })
        assertEquals(listOf(false, false, true), grupe.map { it.comune })
    }

    @Test fun codulApareDoarLaDenumirileIdentice() {
        val randuri = formulareInventariere(listOf(
            stoc("p1", "Picior", "Atelier1", "Scaun A", 1),
            stoc("p2", "Picior", "Atelier1", "Scaun A", 2),
            stoc("p3", "Picior", "Atelier1", "Scaun B", 3)
        )).single().grupe.flatMap { it.randuri }
        assertEquals(listOf("Picior (p1)", "Picior (p2)", "Picior"), randuri.map { it.denumire })
    }
}
