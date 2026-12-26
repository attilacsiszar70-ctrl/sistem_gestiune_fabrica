@file:JsModule("./rapoarte-pdf.js")
package compat

@JsName("pregatestePdf") internal external fun jsPregatestePdf(gata: (String) -> Unit)
@JsName("latimeText") internal external fun jsLatimeText(text: String, marime: Double, bold: Boolean): Double
@JsName("creeazaPdf") internal external fun jsCreeazaPdf(json: String): String
@JsName("deschideFisier") internal external fun jsDeschideFisier(nume: String, tip: String, base64: String, distribuie: Boolean)
@JsName("alegeFisier") internal external fun jsAlegeFisier(tipuri: String, gata: (String) -> Unit)
@JsName("citesteFont") internal external fun jsCitesteFont(nume: String, gata: (String) -> Unit)
