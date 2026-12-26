package cont

/** Păstrează pe acest dispozitiv jetonul de sesiune pentru „Ține-mă minte”. PIN-ul nu se salvează. */
expect object StocareSesiune {
    fun citeste(): String?
    fun scrie(valoare: String?)
}
