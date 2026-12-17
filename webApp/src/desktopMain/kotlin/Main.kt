import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import firebase.FirestoreRestApi
import screens.*

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Sistem Gestiune Fabrica"
    ) {
        val api = remember { FirestoreRestApi() }
        var ecranCurent by remember { mutableStateOf("Login") }
        var utilizatorLogat by remember { mutableStateOf<Map<String, Any?>?>(null) }

        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Color(0xFF2E7D32),
                secondary = Color(0xFF1B5E20),
                background = Color(0xFF121212),
                surface = Color(0xFF1E1E1E)
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                val user = utilizatorLogat ?: emptyMap()

                when (ecranCurent) {
                    "Login" -> {
                        WebLoginScreen(
                            api = api,
                            onLoginSuccess = { u ->
                                utilizatorLogat = u
                                ecranCurent = "PanouPrincipal"
                            }
                        )
                    }
                    "PanouPrincipal" -> {
                        WebPanouPrincipalScreen(
                            api = api,
                            userData = user,
                            onNavigheazaLa = { dest -> ecranCurent = dest },
                            onLogout = {
                                utilizatorLogat = null
                                ecranCurent = "Login"
                            }
                        )
                    }
                    "Trasabilitate" -> {
                        WebTrasabilitateArboreScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" },
                            onExportPdf = { titlu, tinta, repere, istoric ->
                                println("Export PDF solicitat pentru: $titlu (tinta: $tinta)")
                            }
                        )
                    }
                    "Dashboard" -> {
                        WebDashboardAnalyticsScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "GestiuneStocuri" -> {
                        WebGestiuneStocuriScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "LansarePlan" -> {
                        WebLansarePlanScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "NomenclatorBom" -> {
                        WebNomenclatorBomScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "RaportareProductie" -> {
                        WebRaportareProductieScreen(
                            api = api,
                            userData = user,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "FisaOperatori" -> {
                        WebFisaZilnicaOperatoriScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "Cerneluri" -> {
                        WebGestiuneCerneluriScreen(
                            api = api,
                            userData = user,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "Inventariere" -> {
                        WebInventariereScreen(
                            api = api,
                            userData = user,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "DrepturiUtilizatori" -> {
                        WebDrepturiUtilizatoriScreen(
                            api = api,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                    "Tutorial" -> {
                        WebTutorialScreen(
                            userData = user,
                            onBackClick = { ecranCurent = "PanouPrincipal" }
                        )
                    }
                }
            }
        }
    }
}

