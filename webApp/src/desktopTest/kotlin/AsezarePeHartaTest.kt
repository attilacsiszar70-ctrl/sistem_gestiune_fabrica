import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import com.example.sistem_gestiune_fabrica.screens.asezatPeHarta
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalComposeUiApi::class)
class AsezarePeHartaTest {
    private fun verifica(densitate: Float) {
        val k = densitate / 2.625f
        var x by mutableStateOf(105f)
        var y by mutableStateOf(210f)
        var salvari = 0
        var card = androidx.compose.ui.geometry.Rect.Zero
        val scena = ImageComposeScene(1200, 900, Density(densitate)) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.asezatPeHarta("u", x, y, 100f, 60f, true) { nx, ny -> x = nx; y = ny; salvari++ }
                        .clickable { }.background(Color.Red).onGloballyPositioned { card = it.boundsInRoot() }.fillMaxSize()
                )
            }
        }
        var timp = 0L
        fun deseneaza() = repeat(3) { timp += 16_000_000L; scena.render(timp).close() }
        fun trage(dx: Float, dy: Float) {
            val start = card.topLeft + Offset(20f, 20f)
            scena.sendPointerEvent(PointerEventType.Press, start, timeMillis = timp / 1_000_000)
            for (i in 1..20) { deseneaza(); scena.sendPointerEvent(PointerEventType.Move, start + Offset(dx, dy) * (i / 20f), timeMillis = timp / 1_000_000) }
            scena.sendPointerEvent(PointerEventType.Release, start + Offset(dx, dy), timeMillis = timp / 1_000_000)
            deseneaza()
        }
        try {
            deseneaza()
            assertEquals(105f * k, card.left, 1f)
            assertEquals(210f * k, card.top, 1f)
            assertEquals(100f * densitate, card.width, 1f)

            // Două mutări la rând: a doua pornește de unde a rămas prima
            trage(200f, 100f)
            val dupaPrima = card.topLeft
            assertEquals(1, salvari)
            assertEquals(105f * k + 200f, card.left, 20f * densitate)
            trage(-100f, 50f)
            assertEquals(2, salvari)
            assertEquals(dupaPrima.x - 100f, card.left, 20f * densitate)
            assertEquals(x * k, card.left, 1f)
            assertEquals(y * k, card.top, 1f)

            // X/Y scrise de mână, apoi o mutare mică: cardul nu sare la poziția veche
            x = 300f; y = 0f
            deseneaza()
            assertEquals(300f * k, card.left, 1f)
            assertEquals(0f, card.top, 1f)
            trage(60f, 0f)
            assertEquals(300f * k + 60f, card.left, 20f * densitate)
            assertEquals(0f, card.top, 1f)
        } finally { scena.close() }
    }

    @Test fun peWeb() = verifica(1f)
    @Test fun peTelefon() = verifica(2.625f)
}
