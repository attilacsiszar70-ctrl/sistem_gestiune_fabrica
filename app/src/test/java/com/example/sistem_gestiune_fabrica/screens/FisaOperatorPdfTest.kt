package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FisaOperatorPdfTest {
    private val luni = citesteDataLansare("28.12.2026")!!
    private val ora = 3600_000L

    private fun raport(operator: String, moment: Long, bucati: Long, extra: Map<String, Any> = emptyMap()) = mapOf<String, Any>(
        "operator" to operator, "timestamp" to moment, "cantitateOk" to bucati, "articolId" to "ag5", "denumirePiesa" to "Agregat fata", "atelier" to "Atelier2"
    ) + extra

    @Test
    fun intervaleleSuntCalendaristice() {
        fun text(p: PerioadaFisa, zi: String) = textIntervalFisa(intervalFisa(p, citesteDataLansare(zi)!! + 15 * ora))
        assertEquals("28.12.2026", text(PerioadaFisa.ZI, "28.12.2026"))
        assertEquals("28.12.2026 – 03.01.2027", text(PerioadaFisa.SAPTAMANA, "28.12.2026"))
        assertEquals("21.12.2026 – 27.12.2026", text(PerioadaFisa.SAPTAMANA, "27.12.2026")) // duminica
        assertEquals("01.12.2026 – 31.12.2026", text(PerioadaFisa.LUNA, "31.12.2026"))
        assertEquals("01.02.2026 – 28.02.2026", text(PerioadaFisa.LUNA, "10.02.2026"))
        assertEquals("01.03.2026 – 31.03.2026", text(PerioadaFisa.LUNA, "30.03.2026")) // se schimbă ora
    }

    @Test
    fun operatorulVedeDoarRaportarileLui() {
        val istoric = listOf(raport("Rodica", luni + 9 * ora, 50), raport("rodica ", luni + 8 * ora, 30), raport("Anca", luni + 8 * ora, 99), raport("Rodica", luni - ora, 7))
        assertEquals(listOf(30L, 50L), raportariFisa(istoric, "rodica", intervalFisa(PerioadaFisa.ZI, luni)).map { it["cantitateOk"] })
        assertEquals(3, raportariFisa(istoric, "RODICA", intervalFisa(PerioadaFisa.LUNA, luni)).size)
        assertTrue(raportariFisa(istoric + raport("", luni, 1), "", intervalFisa(PerioadaFisa.LUNA, luni)).isEmpty())
    }

    @Test
    fun fisaTotalizeazaPeReperSiPeZi() {
        val r = listOf(
            raport("rodica", luni - 20 * ora, 40, mapOf("modelNumeScaun" to "Oak 5")),
            raport("rodica", luni + 8 * ora, 30, mapOf("cantitateRebut" to 2L)), // fără model, ca în versiunile vechi
            raport("rodica", luni + 9 * ora, 5, mapOf("articolId" to "ag49", "modelNumeScaun" to "Oak 49"))
        )
        val (total, repere, zile) = tabeleFisaOperator(r, PerioadaFisa.LUNA, "Decembrie", mapOf("ag5" to "Oak 5"))
        assertEquals("Decembrie: 75 BUC CONFORME, 2 NECONFORME", total.titlu)
        assertEquals(listOf("OAK 49", "OAK 5"), repere.randuri.map { it[0].first })
        assertEquals(listOf("2", "70", "2"), repere.randuri[1].takeLast(3).map { it.first })
        assertEquals(listOf("40", "35"), zile.randuri.map { it[2].first })
        assertEquals(3, tabeleFisaOperator(r, PerioadaFisa.ZI, "", emptyMap())[2].randuri.size)
        listOf(PerioadaFisa.ZI, PerioadaFisa.LUNA).flatMap { tabeleFisaOperator(r, it, "", emptyMap()) }
            .forEach { t -> assertEquals(547f, t.coloane.map { it.second }.sum(), 0.01f); assertTrue(t.randuri.all { it.size == t.coloane.size }) }
        assertEquals(1, tabeleFisaOperator(emptyList(), PerioadaFisa.LUNA, "", emptyMap()).size)
    }
}
