package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class FisaInventarTest {
    private fun inregistrare(
        moment: Long, vechi: Long, cantitate: Long, nou: Long, tip: String = "ADAUGA",
        operator: String = "ion", reper: String = "r1", model: String = "Scaun A", stare: String = "confirmat"
    ): Map<String, Any> = mapOf(
        "reperId" to reper, "denumirePiesa" to "Piesa $reper", "atelier" to "Atelier1", "modelNume" to model,
        "tipActiune" to tip, "cantitateGasitaInZona" to cantitate, "stocVechi" to vechi, "stocNou" to nou,
        "stocFinalAplicat" to nou, "propusDe" to operator, "timestamp" to moment, "status" to stare
    )

    @Test fun zonelePieseiSuntAdunateIntrUnSingurRand() {
        // Lista vine din aplicație cu cele mai noi înregistrări primele
        val piesa = totalizeazaPiese(listOf(
            inregistrare(2, vechi = 110, cantitate = 20, nou = 130, operator = "maria", model = "Scaun B"),
            inregistrare(1, vechi = 100, cantitate = 10, nou = 110)
        )).single()
        assertEquals(PiesaInventariata("Piesa r1", "Scaun A, Scaun B", 100, 30, 130, listOf("ion", "maria")), piesa)
        assertEquals(30, piesa.diferenta)
    }

    @Test fun stoculAbsolutInlocuiesteZoneleDinainte() {
        val piesa = totalizeazaPiese(listOf(
            inregistrare(1, vechi = 100, cantitate = 10, nou = 110),
            inregistrare(2, vechi = 110, cantitate = 60, nou = 60, tip = "SETEAZA_TOTAL"),
            inregistrare(3, vechi = 60, cantitate = 5, nou = 65)
        )).single()
        assertEquals(65, piesa.totalZone)
        assertEquals(65, piesa.stocFinal)
        assertEquals(-35, piesa.diferenta)
    }

    @Test fun inregistrarileRespinseNuIntraInCalcul() {
        val piese = totalizeazaPiese(listOf(
            inregistrare(1, 100, 10, 110),
            inregistrare(2, 110, 50, 160, stare = "respins"),
            inregistrare(3, 7, 1, 8, reper = "r2", stare = "in_asteptare")
        ))
        assertEquals(listOf(110), piese.map { it.stocFinal })
    }
}
