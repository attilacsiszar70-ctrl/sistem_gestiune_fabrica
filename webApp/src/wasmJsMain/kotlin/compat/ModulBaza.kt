@file:JsModule("./baza-live.js")
package compat

internal external fun configureaza(projectId: String, apiKey: String, emulator: Boolean)
@JsName("conecteaza") internal external fun jsConecteaza(email: String, parola: String, tineMinte: Boolean, gata: (String) -> Unit)
@JsName("uidPastrat") internal external fun jsUidPastrat(gata: (String) -> Unit)
@JsName("deconecteaza") internal external fun jsDeconecteaza()
@JsName("asculta") internal external fun jsAsculta(colectie: String, peSchimbari: (String) -> Unit, peEroare: (String) -> Unit): JsAny
@JsName("opreste") internal external fun jsOpreste(ascultare: JsAny)

@JsName("laStare") internal external fun jsLaStare(peStare: (Boolean) -> Unit)
