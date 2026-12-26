package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class NumeProdusScurtTest {
    @Test
    fun nuRepetaParteaComuna() {
        assertEquals("COMUN: ROSENTORP BLACK / WHITE", numeProdusScurt("COMUN: ROSENTORP BLACK, ROSENTORP WHITE"))
        assertEquals("COMUN: TONSTAD OAK 49 / 5", numeProdusScurt("COMUN: TONSTAD OAK 49, TONSTAD OAK 5"))
    }

    @Test
    fun produseleDiferiteRamanSeparate() {
        assertEquals("COMUN: ROSENTORP BLACK / WHITE + TONSTAD OAK 5", numeProdusScurt("COMUN: ROSENTORP BLACK, TONSTAD OAK 5, ROSENTORP WHITE"))
        assertEquals("COMUN: TONSTAD / TONSTAD OAK", numeProdusScurt("COMUN: TONSTAD, TONSTAD OAK"))
    }

    @Test
    fun numeleObisnuiteNuSeSchimba() {
        assertEquals("ROSENTORP BLACK", numeProdusScurt("ROSENTORP BLACK"))
        assertEquals("", numeProdusScurt(""))
    }
}
