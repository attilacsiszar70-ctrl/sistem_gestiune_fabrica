package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class NecesarPerAgregatTest {
    private fun piesa(total: Long, destinatii: List<String>, cantitati: Map<String, Long> = emptyMap()) = mapOf(
        "cantitateNecesara" to total,
        "subansambleList" to destinatii,
        "subansambluDestinatie" to destinatii.joinToString(", "),
        "cantitatiSubansamble" to cantitati
    )

    @Test
    fun piesaComunaFolosesteCantitateaDinNomenclator() {
        val traversa = piesa(3, listOf("agregat_spate", "agregat_fata"), mapOf("agregat_spate" to 2, "agregat_fata" to 1))
        assertEquals(2, necesarPerAgregat(traversa, "Agregat_spate"))
        assertEquals(1, necesarPerAgregat(traversa, "agregat_fata"))
    }

    @Test
    fun piesaComunaFaraCantitatiSeImparteEgal() {
        assertEquals(1, necesarPerAgregat(piesa(2, listOf("agregat_spate", "agregat_fata")), "agregat_fata"))
    }

    @Test
    fun piesaDedicataMergeToataInAgregatulEi() {
        assertEquals(3, necesarPerAgregat(piesa(3, listOf("agregat_spate"), mapOf("agregat_spate" to 1)), "agregat_spate"))
    }
}
