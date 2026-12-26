package screens

import kotlinx.browser.window

fun exportaRaportHtmlSiPrinteaza(
    titluModel: String,
    tintaTotala: Int,
    repere: List<Map<String, Any?>>,
    istoricProductie: List<Map<String, Any?>>
) {
    val htmlBuilder = StringBuilder()
    htmlBuilder.append("""
        <!DOCTYPE html>
        <html lang="ro">
        <head>
            <meta charset="UTF-8">
            <title>Raport Producție & Trasabilitate - $titluModel</title>
            <style>
                @page { size: A4; margin: 15mm; }
                body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; color: #333; margin: 0; padding: 10px; font-size: 13px; }
                .header-box { background-color: #f1f5f9; border-left: 6px solid #0d6efd; padding: 16px 20px; border-radius: 4px; margin-bottom: 20px; }
                h1 { margin: 0 0 6px 0; color: #0d47a1; font-size: 20px; }
                .meta { color: #64748b; font-size: 12px; }
                .section-title { font-size: 15px; font-weight: bold; color: #1e293b; margin: 20px 0 10px 0; border-bottom: 2px solid #e2e8f0; padding-bottom: 4px; }
                .summary-card { background: #fafafa; border: 1px solid #e2e8f0; border-radius: 6px; padding: 12px 16px; margin-bottom: 20px; }
                table { width: 100%; border-collapse: collapse; margin-top: 10px; font-size: 12px; }
                th { background-color: #0d47a1; color: white; text-align: left; padding: 8px 10px; font-weight: bold; }
                td { padding: 8px 10px; border-bottom: 1px solid #e2e8f0; }
                tr:nth-child(even) { background-color: #f8fafc; }
                .badge-ok { background: #dcfce7; color: #15803d; font-weight: bold; padding: 2px 6px; border-radius: 4px; display: inline-block; }
                .badge-warn { background: #fef9c3; color: #a16207; font-weight: bold; padding: 2px 6px; border-radius: 4px; display: inline-block; }
                .badge-crit { background: #fee2e2; color: #b91c1c; font-weight: bold; padding: 2px 6px; border-radius: 4px; display: inline-block; }
                .footer { margin-top: 30px; font-size: 11px; color: #94a3b8; text-align: center; border-top: 1px solid #e2e8f0; padding-top: 10px; }
                @media print {
                    .no-print { display: none; }
                }
            </style>
        </head>
        <body>
            <div class="no-print" style="margin-bottom: 15px; text-align: right;">
                <button onclick="window.print()" style="padding: 10px 20px; background: #0d6efd; color: white; border: none; border-radius: 6px; font-weight: bold; cursor: pointer;">
                    🖨️ Printează / Salvează PDF
                </button>
            </div>

            <div class="header-box">
                <h1>RAPORT INDUSTRIAL DE PRODUCȚIE ȘI TRASABILITATE</h1>
                <div class="meta">Sistem Integrat GearsFabrică • Emis de pe Platforma Web</div>
            </div>

            <div class="summary-card">
                <div class="section-title" style="margin-top: 0;">1. Sumar Plan de Producție</div>
                <div>• Produs Comercial / Model: <b>${titluModel.uppercase()}</b></div>
                <div>• Țintă Totală Comandă Lansată: <b>$tintaTotala bucăți</b></div>
            </div>

            <div class="section-title">2. Trasabilitate Componente & Rețetă BOM</div>
            <table>
                <thead>
                    <tr>
                        <th>Cod Reper</th>
                        <th>Denumire Piesă</th>
                        <th>Sector / Atelier</th>
                        <th>Necesar / Scaun</th>
                        <th>Țintă Totală</th>
                        <th>Realizat</th>
                        <th>Stoc Curent (Raft)</th>
                        <th>Status</th>
                    </tr>
                </thead>
                <tbody>
    """.trimIndent())

    repere.forEach { r ->
        val cod = r["reperId"]?.toString() ?: "-"
        val den = r["denumire"]?.toString() ?: cod
        val atelier = r["atelier"]?.toString() ?: "Atelier"
        val nec = (r["bucPerScaun"] as? Number)?.toInt() ?: 1
        val tinta = (r["tintaTotala"] as? Number)?.toInt() ?: (tintaTotala * nec)
        val realizat = (r["realizat"] as? Number)?.toInt() ?: 0
        val stocPeRaft = (r["stocPeRaft"] as? Number)?.toInt() ?: 0
        val procent = if (tinta > 0) ((realizat.toFloat() / tinta) * 100).toInt() else 0

        val (badgeClass, badgeText) = when {
            procent >= 100 -> "badge-ok" to "$procent% FINALIZAT"
            procent > 0 -> "badge-warn" to "$procent% ÎN LUCRU"
            else -> "badge-crit" to "0% ÎNTÂRZIAT"
        }

        htmlBuilder.append("""
            <tr>
                <td><b>$cod</b></td>
                <td>$den</td>
                <td>$atelier</td>
                <td>$nec buc</td>
                <td>$tinta buc</td>
                <td><b>$realizat buc</b></td>
                <td><b style="color: #15803d;">$stocPeRaft buc</b></td>
                <td><span class="$badgeClass">$badgeText</span></td>
            </tr>
        """.trimIndent())
    }

    htmlBuilder.append("""
                </tbody>
            </table>

            <div class="footer">
                Document generat automat prin Sistemul Web Multiplatform GearsFabrică • Pagina 1 / 1
            </div>

            <script>
                window.onload = function() {
                    window.print();
                };
            </script>
        </body>
        </html>
    """.trimIndent())

    val popup = window.open("", "_blank")
    popup?.document?.write(htmlBuilder.toString())
    popup?.document?.close()
}
