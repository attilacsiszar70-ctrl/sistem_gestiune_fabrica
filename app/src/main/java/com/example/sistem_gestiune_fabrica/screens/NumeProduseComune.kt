package com.example.sistem_gestiune_fabrica.screens

private const val PREFIX_COMUN = "COMUN:"

/**
 * Scurtează doar pentru afișare numele reperelor comune, fără să repete cuvintele identice:
 * "COMUN: ROSENTORP BLACK, ROSENTORP WHITE" -> "COMUN: ROSENTORP BLACK / WHITE".
 */
fun numeProdusScurt(nume: String): String {
    if (!nume.trim().startsWith(PREFIX_COMUN, ignoreCase = true)) return nume
    val produse = nume.trim().drop(PREFIX_COMUN.length)
        .split(",")
        .map { it.trim().split(Regex("\\s+")) }
        .filter { it.first().isNotEmpty() }

    val grupuri = produse.groupBy { it.first().lowercase() }.values.map { grup ->
        // Fiecare produs păstrează cel puțin un cuvânt propriu după partea comună
        val maxim = grup.minOf { it.size } - 1
        val comune = (0 until maxim).takeWhile { i -> grup.all { it[i].equals(grup[0][i], ignoreCase = true) } }.size
        val inceput = grup[0].take(comune).joinToString(" ")
        val diferente = grup.joinToString(" / ") { it.drop(comune).joinToString(" ") }
        "$inceput $diferente".trim()
    }
    return "$PREFIX_COMUN ${grupuri.joinToString(" + ")}"
}
