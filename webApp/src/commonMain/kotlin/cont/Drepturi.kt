package cont

/** Drepturile utilizatorului conectat. Aceleași condiții sunt impuse și de firestore.rules. */
class Drepturi(user: Map<String, Any?>) {
    private val functie = user["functie"]?.toString().orEmpty().uppercase()
    private val ferestre = user["drepturiFerestre"] as? Map<*, *> ?: emptyMap<Any, Any>()

    fun are(drept: String) = ferestre[drept]?.toString() == "true"

    val sefSauAdmin = functie.contains("ADMIN") || functie.contains("MAISTRU")
    val admin = are("administrare_drepturi")
    val poateScrie = !are("doar_citire") || admin || functie.contains("ADMIN")
}
