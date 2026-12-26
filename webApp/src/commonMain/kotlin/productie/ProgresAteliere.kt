package productie

/** Progresul afișat pe panoul principal, calculat ca pe Android (MainActivity.calculeazaDateAtelier). */
data class Progres(val procent: Float, val text: String)

fun progresAtelier(comanda: Map<String, Any?>?, istoric: List<Map<String, Any?>>, atelier: String): Progres {
    val scaune = (comanda?.get("cantitateScaune") as? Number)?.toInt() ?: 0
    val modelId = comanda?.get("modelId")?.toString() ?: ""
    if (comanda == null || scaune <= 0 || modelId.isEmpty()) return Progres(0f, "0 / 0 buc")
    val lansare = (comanda["timestampLansare"] as? Number)?.toLong() ?: 0L
    val raportari = istoric.filter {
        normalizeazaAtelier(it["atelier"]?.toString()?.trim() ?: "").equals(atelier, ignoreCase = true) &&
            ((it["timestamp"] as? Number)?.toLong() ?: 0L) >= lansare
    }
    fun List<Map<String, Any?>>.ok() = sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 }

    if (atelier == "Atelier4") {
        val realizat = raportari.filter {
            it["esteFazaIntermediara"] != true && (it["articolId"]?.toString() == modelId || it["modelId"]?.toString() == modelId)
        }.ok()
        return Progres((realizat.toFloat() / scaune).coerceIn(0f, 1f), "$realizat / $scaune buc ambalate")
    }

    @Suppress("UNCHECKED_CAST")
    val reteta = (comanda["retetaBOM"] as? List<*>).orEmpty().mapNotNull { it as? Map<String, Any?> }
    var tinta = 0
    var realizat = 0
    var arePiese = false
    extindeRetetaCuFaze(reteta).forEach { comp ->
        val id = comp["reperId"]?.toString() ?: ""
        val sector = normalizeazaAtelier(comp["atelierAsociat"]?.toString()?.trim() ?: "").ifEmpty { "Atelier1" }
        if (id.isEmpty() || !sector.equals(atelier, ignoreCase = true)) return@forEach
        arePiese = true
        val tintaReper = scaune * ((comp["cantitateNecesara"] as? Number)?.toInt() ?: 1)
        tinta += tintaReper
        // Ce s-a declarat peste plan la un reper nu acoperă lipsa de la altul
        realizat += raportari.filter { it["articolId"]?.toString() == id }.ok().coerceAtMost(tintaReper)
    }
    if (!arePiese) return Progres(0f, "Fără piese în rețetă")
    return Progres(if (tinta > 0) (realizat.toFloat() / tinta).coerceIn(0f, 1f) else 0f, "$realizat / $tinta buc")
}
