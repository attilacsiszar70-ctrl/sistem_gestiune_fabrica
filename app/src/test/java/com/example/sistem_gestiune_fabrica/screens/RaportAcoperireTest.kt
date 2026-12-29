package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RaportAcoperireTest {
    private val ora = 3600_000L
    private fun zi(data: String, h: Int = 0) = citesteDataLansare(data)!! + h * ora
    private val cnc = UtilajModel(
        id = "cnc", nume = "CNC", atelier = "Atelier1", pieseAsociate = listOf("picior", "blat"),
        durateOperareSecunde = mapOf("picior" to 3.2), numarSchimburi = 2, orePerSchimb = 8f
    )
    // Piciorul apare în două produse; raportarea lui se numără o singură dată
    private val repere = listOf("picior" to "Picior", "picior" to "Picior", "blat" to "Blat")
        .map { (id, nume) -> mapOf("reperId" to id, "denumirePiesa" to nume, "atelierAsociat" to "Atelier1") }

    private fun raport(moment: Long, bucati: Long, id: String = "picior", atelier: String = "Atelier1") =
        mapOf("articolId" to id, "cantitateOk" to bucati, "timestamp" to moment, "atelier" to atelier)

    private val raportari = listOf(
        raport(zi("14.12.2026"), 4500), // luni la 00:00: 4 ore
        raport(zi("19.12.2026", 10), 9000), // sâmbătă: 8 ore
        raport(zi("21.12.2026"), 4500), // săptămâna următoare
        raport(zi("15.12.2026", 9), 4500, atelier = "Atelier2"),
        raport(zi("15.12.2026", 9), 10, id = "blat")
    )

    private fun acoperire(p: PerioadaFisa, acum: Long) = intervalFisa(p, zi("16.12.2026")).let { it to calculeazaAcoperire(listOf(cnc), repere, raportari, p, it, acum).single() }

    @Test
    fun saptamanaIncheiata() {
        val (_, r) = acoperire(PerioadaFisa.SAPTAMANA, zi("29.12.2026"))
        assertEquals(80f, r.total.disponibile, 0.01f) // 5 zile × 2 schimburi × 8 ore
        assertEquals(12f, r.total.lucrate, 0.01f)
        assertEquals(15f, r.total.procent!!, 0.01f)
        assertEquals(listOf(4f, 0f, 0f, 0f, 0f, 8f, 0f), r.parti.map { it.lucrate })
        assertNull(r.parti[5].procent)
        assertEquals(listOf("Blat"), r.faraTimp)
    }

    @Test
    fun perioadaInCursSeCalculeazaPanaAzi() {
        val (_, r) = acoperire(PerioadaFisa.SAPTAMANA, zi("16.12.2026", 12))
        assertEquals(48f, r.total.disponibile, 0.01f)
    }

    @Test
    fun lunaPeSaptamani() {
        val (interval, r) = acoperire(PerioadaFisa.LUNA, zi("05.01.2027"))
        assertEquals(23, zileLucratoare(interval, zi("05.01.2027")))
        assertEquals(23 * 16f, r.total.disponibile, 0.01f)
        assertEquals(listOf(0f, 0f, 12f, 4f, 0f), r.parti.map { it.lucrate })
        assertEquals(listOf(64f, 80f, 80f, 80f, 64f), r.parti.map { it.disponibile })
        // Schimbarea orei nu pierde și nu dublează zile
        assertEquals(22, zileLucratoare(intervalFisa(PerioadaFisa.LUNA, zi("10.03.2026")), zi("05.01.2027")))
        assertEquals(6, intervaleAcoperire(PerioadaFisa.LUNA, intervalFisa(PerioadaFisa.LUNA, zi("10.03.2026"))).size)
    }

    @Test
    fun tabeleleSuntComplete() {
        listOf(PerioadaFisa.SAPTAMANA, PerioadaFisa.LUNA).forEach { p ->
            val acum = zi("29.12.2026")
            val (interval, r) = acoperire(p, acum)
            val tabele = tabeleAcoperire(listOf(r), p, interval, acum) { 0 }
            assertEquals(3, tabele.size)
            assertEquals("TOTAL", tabele[0].randuri.last()[0].first)
            tabele.forEach { t ->
                assertEquals(547f, t.coloane.map { it.second }.sum(), 0.01f)
                t.randuri.forEach { assertEquals(t.coloane.size, it.size) }
            }
        }
    }

    @Test
    fun raportarileDupaFazaSeNumaraOSinguraData() {
        val freza = UtilajModel(
            id = "f", nume = "Freza", atelier = "Atelier0", fazeAsociate = listOf("Frezare", "Slefuire"), durateOperareSecunde = mapOf("Frezare" to 36.0)
        )
        // Două piese din rețetă cu aceeași fază și una fără fază scrisă
        val reteta = listOf("a" to "Frezare", "b" to "Frezare", "c" to "").map { (id, faza) ->
            mapOf("reperId" to id, "denumirePiesa" to id, "fazaPrelucrare" to faza, "atelierAsociat" to "Atelier0")
        }
        fun r(id: String, faza: String, atelier: String = "Atelier0") = raport(zi("15.12.2026", 9), 100, id, atelier) + mapOf("numeFaza" to faza, "denumirePiesa" to id)
        val interval = intervalFisa(PerioadaFisa.SAPTAMANA, zi("15.12.2026"))
        fun calcul(vararg rap: Map<String, Any>) =
            calculeazaAcoperire(listOf(freza), reteta, rap.toList(), PerioadaFisa.SAPTAMANA, interval, zi("29.12.2026")).single()

        assertEquals(1f, calcul(r("a", "Frezare")).total.lucrate, 0.001f)
        assertEquals(1f, calcul(r("semifabricat_comun", "Frezare / Profilare")).total.lucrate, 0.001f) // nu este în rețetă
        assertEquals(1f, calcul(r("c", "Frezare / Profilare")).total.lucrate, 0.001f)
        assertEquals(0f, calcul(r("x", "Vopsire"), r("x", "Frezare", "Atelier3")).total.lucrate, 0f)
        assertEquals(listOf("y"), calcul(r("y", "Slefuire")).faraTimp)
    }
}
