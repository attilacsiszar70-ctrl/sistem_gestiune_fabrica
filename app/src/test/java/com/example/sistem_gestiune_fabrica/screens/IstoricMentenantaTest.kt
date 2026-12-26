package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class IstoricMentenantaTest {
    private fun eveniment(id: String, ts: Long, nume: String, anterior: Long = 0L) = EvenimentMentenanta(id, id, ts, 5f, nume, resetAnterior = anterior)

    @Test
    fun resetareaFaraNumeRamaneInRaportSiDupaUrmatoarea() {
        val inainte = istoricMentenantaComplet(listOf(UtilajModel(id = "flat", cod = "FLAT", mentenantaResetTimestamp = 100)), emptyList()) { _, _ -> 219f }
        assertEquals(listOf(100L to ""), inainte.map { it.timestamp to it.efectuatDe })
        assertEquals(219f, inainte[0].oreLaResetare, 0f)

        val dupa = istoricMentenantaComplet(
            listOf(UtilajModel(id = "flat", mentenantaResetTimestamp = 200)),
            listOf(eveniment("flat", 200, "Ana", anterior = 100))
        ) { _, _ -> 219f }
        assertEquals(listOf(200L to "Ana", 100L to ""), dupa.map { it.timestamp to it.efectuatDe })
    }

    @Test
    fun utilajulStersRamaneInIstoric() {
        val rez = istoricMentenantaComplet(listOf(UtilajModel(id = "cnc")), listOf(eveniment("vechi", 50, "Ana"), eveniment("vechi", 90, "Dan", 50))) { _, _ -> 0f }
        assertEquals(listOf("Dan", "Ana"), rez.map { it.efectuatDe })
    }
}
