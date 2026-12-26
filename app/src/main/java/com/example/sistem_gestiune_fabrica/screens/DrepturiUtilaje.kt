package com.example.sistem_gestiune_fabrica.screens

/** Dreptul bifat în „Reglare Drepturi” pentru inginerul de mentenanță. */
const val DREPT_MENTENANTA = "mentenanta_utilaje"

/** Dreptul bifat pentru responsabilul de scule; se aplică doar pe sectoarele bifate la el. */
const val DREPT_SCULE = "responsabil_scule"

private val SECTOARE = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4")

private fun sector(atelier: String): String? =
    if (atelier.trim().equals("AtelierO", ignoreCase = true)) "Atelier0"
    else SECTOARE.find { it.equals(atelier.trim(), ignoreCase = true) }

private fun areBifa(drepturi: Any?, cheie: String) = (drepturi as? Map<*, *>)?.get(cheie)?.toString() == "true"

private fun esteDoarCitire(userData: Map<String, Any?>) = areBifa(userData["drepturiFerestre"], "doar_citire")

/** Resetarea, intervalul și checklistul de mentenanță: doar cine are dreptul bifat, indiferent de funcție. */
fun poateModificaMentenanta(userData: Map<String, Any>): Boolean =
    !esteDoarCitire(userData) && areBifa(userData["drepturiFerestre"], DREPT_MENTENANTA)

/** Sectorul setat pe utilaj; dacă nu are unul dintre cele cinci, sectoarele pieselor lucrate pe el. */
fun sectoareUtilaj(utilaj: UtilajModel, repere: List<Map<*, *>>): Set<String> {
    sector(utilaj.atelier)?.let { return setOf(it) }
    val faraAtelier = utilaj.copy(atelier = "")
    return repere.filter { reperApartineUtilajului(faraAtelier, it) }.mapNotNull { sector(atelierPiesa(it)) }.toSet()
}

/** Sculele: responsabilul de scule, pe utilajele din sectoarele bifate la el, indiferent de funcție. */
fun poateModificaScule(userData: Map<String, Any?>, sectoare: Set<String>): Boolean {
    if (esteDoarCitire(userData) || !areBifa(userData["drepturiFerestre"], DREPT_SCULE)) return false
    val drepturi = userData["drepturiAteliere"]
    return sectoare.any { areBifa(drepturi, it) || (it == "Atelier0" && areBifa(drepturi, "AtelierO")) }
}

/** Adăugarea, mutarea, modificarea și ștergerea utilajelor, atelierelor și liniilor de pe hartă. */
fun poateModificaHarta(userData: Map<String, Any>): Boolean =
    !esteDoarCitire(userData) && (userData["functie"]?.toString() ?: "").contains("ADMIN", ignoreCase = true)
