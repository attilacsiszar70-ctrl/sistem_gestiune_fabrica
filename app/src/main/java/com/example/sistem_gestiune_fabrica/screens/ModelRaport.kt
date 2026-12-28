package com.example.sistem_gestiune_fabrica.screens

/** În câte modele în lucru apare fiecare reper, pe atelier (cheia: codul reperului și atelierul). */
fun modelePeReper(comenzi: List<Map<String, Any?>>): Map<Pair<String, String>, Int> =
    comenzi.filter { (it["stare"]?.toString() ?: "In Lucru") == "In Lucru" }
        .flatMap { comanda ->
            extindeRetetaCuFaze(comanda["retetaBOM"] as? List<*>).map { comp ->
                (comp["reperId"]?.toString().orEmpty() to atelierPiesa(comp)) to comanda["modelId"]?.toString().orEmpty()
            }
        }
        .distinct()
        .groupingBy { it.first }.eachCount()

/**
 * Raportul aparține modelului dat? Versiunile vechi ale aplicației nu salvau modelul în raport;
 * acele rapoarte se numără doar când reperul este al unui singur model în lucru, ca să nu intre de două ori.
 */
fun raportDeLaModel(raport: Map<String, Any?>, modelId: String, modelNume: String, reperUnic: Boolean): Boolean {
    val idRaport = raport["modelId"]?.toString().orEmpty()
    val numeRaport = raport["modelNumeScaun"]?.toString().orEmpty()
    if (modelId.isEmpty() || idRaport == modelId) return true
    if (idRaport.isBlank() && numeRaport.isBlank()) return reperUnic
    return numeRaport.equals(modelNume.split("(").first().trim(), ignoreCase = true)
}
