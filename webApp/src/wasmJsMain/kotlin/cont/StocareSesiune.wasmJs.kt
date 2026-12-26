package cont

import kotlinx.browser.localStorage

private const val CHEIE = "gestiune_sesiune"

actual object StocareSesiune {
    actual fun citeste(): String? = localStorage.getItem(CHEIE)
    actual fun scrie(valoare: String?) {
        if (valoare == null) localStorage.removeItem(CHEIE) else localStorage.setItem(CHEIE, valoare)
    }
}
