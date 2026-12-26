import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import firebase.FirestoreRestApi

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Sistem Gestiune Fabrica") {
        AplicatieWeb(remember { FirestoreRestApi() })
    }
}
