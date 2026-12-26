package cont

import java.util.prefs.Preferences

private const val CHEIE = "sesiune"

actual object StocareSesiune {
    private val preferinte = Preferences.userRoot().node("sistem_gestiune_fabrica")
    actual fun citeste(): String? = preferinte.get(CHEIE, null)
    actual fun scrie(valoare: String?) {
        if (valoare == null) preferinte.remove(CHEIE) else preferinte.put(CHEIE, valoare)
    }
}
