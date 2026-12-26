package productie

import firebase.FirestoreRestApi
import firebase.RezultatScriere
import firebase.Scriere

/**
 * Salvează raportul, stocurile și consumabilele într-o singură tranzacție: ori se scriu toate, ori niciuna.
 * [idRaport] rămâne același la reîncercare, deci un raport trimis de două ori se înregistrează o singură dată.
 */
suspend fun salveazaRaport(
    api: FirestoreRestApi,
    piesa: PiesaRaportare,
    conforme: Int,
    neconforme: Int,
    motiv: String,
    operator: String,
    idRaport: String,
    acum: Long
): RezultatScriere {
    val modificari = modificariStoc(piesa, conforme, neconforme)
    val consumuri = consumuriConsumabile(piesa, conforme + neconforme)
        .groupBy { it.idDocument }.map { (_, c) -> c.first().copy(cantitate = c.sumOf { it.cantitate }) }

    val stocuri = api.citesteDocumente("stocuri_faze", modificari.flatMap { listOfNotNull(it.idPreferat, it.idAlternativ) }.distinct())
        ?: return RezultatScriere.EROARE
    val consumabile = api.citesteDocumente("stocuri_consumabile", consumuri.map { it.idDocument }) ?: return RezultatScriere.EROARE

    val scrieri = mutableListOf(
        Scriere("istoric_productie", idRaport, documentRaport(piesa, conforme, neconforme, motiv, operator, acum), doarDacaNuExista = true)
    )
    modificari.groupBy { m -> m.idDocument { it in stocuri } }.forEach { (id, lista) ->
        scrieri += Scriere("stocuri_faze", id, incrementuri = mapOf("stocDisponibil" to lista.sumOf { it.delta }))
    }
    consumuri.forEachIndexed { i, c ->
        val stoc = (consumabile[c.idDocument]?.get("stocDisponibil") as? Number)?.toDouble() ?: 0.0
        scrieri += Scriere("stocuri_consumabile", c.idDocument, mapOf(
            "numeConsumabil" to c.nume,
            "unitate" to c.unitate,
            "stocDisponibil" to (stoc - c.cantitate).coerceAtLeast(0.0),
            "ultimulUpdate" to acum
        ))
        scrieri += Scriere("istoric_consumabile", "${idRaport}_$i", mapOf(
            "tipTranzactie" to "consum",
            "numeConsumabil" to c.nume,
            "cantitate" to c.cantitate,
            "unitate" to c.unitate,
            "operator" to operator,
            "reperSauModel" to piesa.denumire,
            "articolId" to piesa.reperId,
            "cantitatePieseProduse" to conforme + neconforme,
            "atelier" to piesa.atelier,
            "timestamp" to acum,
            "saptamana" to perioadaSaptamana(acum),
            "luna" to perioadaLuna(acum)
        ))
    }
    return api.scrieAtomic(scrieri)
}
