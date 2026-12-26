package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FluxTehnologicTest {
    private fun p(atelier: String, cod: String, nume: String, dest: String = "") = mapOf(
        "atelierAsociat" to atelier, "reperId" to cod, "denumirePiesa" to nume, "subansambluDestinatie" to dest, "cantitateNecesara" to 1L
    )

    private fun FluxTehnologic.trasee() = legaturi.map { "${noduri[it.deLa].coloana.takeLast(1)}:${noduri[it.deLa].denumire} > ${noduri[it.la].denumire}" }

    @Test
    fun finisajulAjungeInAgregatSauDirectLaProdus() {
        val f = construiesteFlux("ROSENTORP", listOf(
            p("Atelier0", "r_picior", "Picior", "atelier3"),
            p("Atelier0", "r_sezut", "Sezut", "atelier3"),
            p("Atelier3", "r_picior_black", "Picior Black", "agregat_fata"),
            p("Atelier3", "sezut_black", "Sezut Black"),
            p("Atelier2", "Agregat_fata", "Agregat fata")
        ))
        assertEquals(listOf("0:Picior > Picior Black", "0:Sezut > Sezut Black", "3:Picior Black > Agregat fata", "3:Sezut Black > ROSENTORP", "2:Agregat fata > ROSENTORP"), f.trasee())
        assertEquals(listOf("Atelier0", "Atelier3", "Atelier2", COLOANA_PRODUS_FINIT), f.coloane)
        assertTrue(f.avertismente.isEmpty())
    }

    @Test
    fun acelasiCodLeagaAtelierul0DeAtelierul1SiPiesaComunaMergeInDouaAgregate() {
        val f = construiesteFlux("TONSTAD", listOf(
            p("Atelier1", "trav", "Traversa", "ag_spate, ag_fata"),
            p("Atelier2", "ag_fata", "Agregat fata"), p("Atelier2", "ag_spate", "Agregat spate"),
            p("Atelier0", "trav", "Traversa", "digital print")
        ))
        assertEquals(setOf("1:Traversa > Agregat spate", "1:Traversa > Agregat fata", "0:Traversa > Traversa", "2:Agregat fata > TONSTAD", "2:Agregat spate > TONSTAD"), f.trasee().toSet())
        assertEquals(listOf("Atelier0", "Atelier1", "Atelier2", COLOANA_PRODUS_FINIT), f.coloane)
    }

    @Test
    fun semnaleazaGreselileDinNomenclator() {
        val f = construiesteFlux("X", listOf(
            p("Atelier3", "agregat_spate", "Spatar", "agregat_gresit"),
            p("Atelier2", "Agregat_spate", "Agregat spate")
        ))
        assertEquals(3, f.avertismente.size)
    }
}
