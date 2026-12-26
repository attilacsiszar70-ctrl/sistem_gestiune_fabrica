package com.example.sistem_gestiune_fabrica.screens

/** Denumirea comercială a piesei și produsele din care face parte. */
data class InfoReper(val denumire: String, val produse: String)

/**
 * Codul fiecărui reper -> denumirea și produsele lui, din toate rețetele.
 * Codul apare lângă denumire doar când două repere ar arăta la fel.
 */
fun infoRepere(comenzi: List<Map<String, Any>>): Map<String, InfoReper> {
    val denumiri = linkedMapOf<String, String>()
    val produse = mutableMapOf<String, LinkedHashSet<String>>()
    comenzi.forEach { comanda ->
        val produs = numeProdusScurt(comanda["modelNume"]?.toString()?.trim().orEmpty())
        extindeRetetaCuFaze(comanda["retetaBOM"] as? List<*>).forEach { m ->
            val id = m["reperId"]?.toString().orEmpty()
            if (id.isEmpty()) return@forEach
            if (denumiri[id].isNullOrBlank()) denumiri[id] = m["denumirePiesa"]?.toString()?.trim().orEmpty()
            if (produs.isNotEmpty()) produse.getOrPut(id) { linkedSetOf() }.add(produs)
        }
    }
    val info = denumiri.mapValues { (id, denumire) -> InfoReper(denumire.ifEmpty { id }, produse[id].orEmpty().joinToString(", ")) }
    val aparitii = info.values.groupingBy { it }.eachCount()
    return info.mapValues { (id, i) -> if (aparitii.getValue(i) > 1) i.copy(denumire = "${i.denumire} ($id)") else i }
}
