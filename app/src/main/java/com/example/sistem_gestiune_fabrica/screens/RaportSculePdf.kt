package com.example.sistem_gestiune_fabrica.screens

import android.content.Context
import android.graphics.Color
import java.util.Date

/** O schimbare de sculă; numele și ținta sunt cele din momentul schimbării. */
data class SchimbareScula(
    val utilajNume: String,
    val sculaNume: String,
    val timestamp: Long,
    val oreLaSchimbare: Float,
    val tintaOre: Float,
    val efectuatDe: String,
    val functie: String
)

fun citesteSchimbareScula(date: Map<String, Any?>) = SchimbareScula(
    utilajNume = date["utilajNume"]?.toString() ?: "",
    sculaNume = date["sculaNume"]?.toString() ?: "",
    timestamp = (date["timestamp"] as? Number)?.toLong() ?: 0L,
    oreLaSchimbare = (date["oreLaSchimbare"] as? Number)?.toFloat() ?: 0f,
    tintaOre = (date["tintaOre"] as? Number)?.toFloat() ?: 0f,
    efectuatDe = date["numeOperator"]?.toString() ?: "",
    functie = date["functie"]?.toString() ?: ""
)

/** Un utilaj cu orele sculelor lui și lucrările la care se pot folosi. */
class SculeRaport(val utilaj: UtilajModel, val ore: Map<String, Float>, val lucrari: List<LucrareUtilaj>)

/** Toate sculele, cele mai uzate (față de ținta lor) primele. */
fun sculeDupaUzura(utilaje: List<SculeRaport>): List<Pair<SculeRaport, SculaModel>> =
    utilaje.flatMap { u -> u.utilaj.scule.map { u to it } }
        .sortedByDescending { (u, scula) -> (u.ore[scula.id] ?: 0f) / scula.tintaOre.coerceAtLeast(0.01f) }

internal fun tabeleScule(utilaje: List<SculeRaport>, istoric: List<SchimbareScula>): List<TabelPdf> {
    val scule = sculeDupaUzura(utilaje)
    return listOf(
        TabelPdf(
            "SITUAȚIA ACTUALĂ (${scule.size} scule)",
            listOf("Utilaj" to 75f, "Descriere" to 105f, "Sculă" to 70f, "Folosită la" to 87f, "Lucrat / țintă" to 75f, "Stare" to 70f, "Se numără din" to 65f),
            scule.map { (u, scula) ->
                val oreScula = u.ore[scula.id] ?: 0f
                val alese = lucrariScula(u.utilaj, scula)
                listOf(
                    numeUtilajComplet(u.utilaj) to Color.BLACK,
                    descrierePdf(u.utilaj),
                    scula.nume to Color.BLACK,
                    u.lucrari.filter { it.id in alese }.map { it.denumire }.distinct().joinToString("\n").ifEmpty { "–" } to Color.BLACK,
                    "${ore(oreScula)} / ${ore(scula.tintaOre)}" to Color.BLACK,
                    when {
                        mentenantaAtinsa(oreScula, scula.tintaOre) -> "DE SCHIMBAT" to ROSU_PDF
                        oreScula >= scula.tintaOre * 0.8f -> "În curând" to PORTOCALIU_PDF
                        else -> "Bună" to VERDE_PDF
                    },
                    formatData.format(Date(scula.resetTimestamp)) to Color.BLACK
                )
            },
            "Nicio sculă adăugată pe utilaje."
        ),
        TabelPdf(
            "ISTORIC SCHIMBĂRI (${istoric.size})",
            listOf("Data și ora" to 92f, "Utilaj" to 110f, "Sculă" to 105f, "Lucrat / țintă" to 95f, "Schimbată de" to 145f),
            istoric.map { s ->
                listOf(
                    formatData.format(Date(s.timestamp)) to Color.BLACK,
                    s.utilajNume to Color.BLACK,
                    s.sculaNume to Color.BLACK,
                    "${ore(s.oreLaSchimbare)} / ${ore(s.tintaOre)}" to Color.BLACK,
                    persoana(s.efectuatDe, s.functie) to Color.BLACK
                )
            },
            "Nicio schimbare înregistrată."
        )
    )
}

fun exportaRaportScule(context: Context, utilaje: List<SculeRaport>, istoric: List<SchimbareScula>, doarVizualizare: Boolean) =
    exportaRaportPdf(context, "RAPORT SCULE", "Raport scule", "Raport_Scule", tabeleScule(utilaje, istoric), doarVizualizare)
