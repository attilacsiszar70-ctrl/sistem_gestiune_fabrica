import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import com.example.sistem_gestiune_fabrica.screens.*
import kotlin.test.*

@OptIn(ExperimentalComposeUiApi::class)
class ZoomHartaTest {
    /** Aceeași așezare ca în harta utilajelor: un card pe harta mărită și butoanele în colț. */
    @Test fun rotitaTragereaSiButoanele() {
        var vedere by mutableStateOf(VedereHarta())
        var card = androidx.compose.ui.geometry.Rect.Zero
        val scena = ImageComposeScene(1000, 600, Density(1f)) {
            Box(Modifier.fillMaxSize().zoomCuRotita { f, p -> vedere = vedere.marita(f, p) }
                .transformable(rememberTransformableState { z, d, _ -> vedere = vedere.marita(z).let { it.copy(deplasare = it.deplasare + d) } })) {
                Box(Modifier.fillMaxSize().graphicsLayer(scaleX = vedere.zoom, scaleY = vedere.zoom, translationX = vedere.deplasare.x, translationY = vedere.deplasare.y)) {
                    Box(Modifier.asezatPeHarta("u", 262.5f, 262.5f, 180f, 150f, true) { _, _ -> }
                        .clickable { }.background(Color.Red).onGloballyPositioned { card = it.boundsInRoot() })
                }
                ButoaneZoom(vedere.zoom, { vedere = vedere.marita(it) }, { vedere = VedereHarta() }, Modifier.align(Alignment.BottomEnd).padding(12.dp()))
            }
        }
        var timp = 0L
        fun deseneaza() = repeat(3) { timp += 16_000_000L; scena.render(timp).close() }
        fun trimite(tip: PointerEventType, p: Offset, scroll: Offset = Offset.Zero) { scena.sendPointerEvent(tip, p, scrollDelta = scroll, timeMillis = timp / 1_000_000); deseneaza() }
        fun apasa(p: Offset) { trimite(PointerEventType.Move, p); trimite(PointerEventType.Press, p); trimite(PointerEventType.Release, p) }
        try {
            deseneaza()
            // Cursorul pe colțul cardului: cardul crește, dar colțul rămâne sub cursor
            val colt = card.topLeft + Offset(1f, 1f)
            val latime = card.width
            trimite(PointerEventType.Move, colt)
            repeat(3) { trimite(PointerEventType.Scroll, colt, Offset(0f, -1f)) }
            assertEquals(1.15f * 1.15f * 1.15f, vedere.zoom, 0.001f)
            assertEquals(latime * vedere.zoom, card.width, 1f)
            assertEquals(colt.x, card.left, 2f)
            assertEquals(colt.y, card.top, 2f)
            // O valoare mare din browser înseamnă tot un singur pas
            trimite(PointerEventType.Scroll, colt, Offset(0f, 120f))
            assertEquals(1.15f * 1.15f, vedere.zoom, 0.001f)

            // Tragerea cu mouse-ul de o zonă liberă mută harta
            val inainte = card.left
            trimite(PointerEventType.Press, Offset(800f, 100f))
            for (i in 1..10) trimite(PointerEventType.Move, Offset(800f - 20f * i, 100f))
            trimite(PointerEventType.Release, Offset(600f, 100f))
            assertEquals(inainte - 200f, card.left, 25f)

            // Procentul, apoi + și −
            apasa(Offset(964f, 522f)); assertEquals(VedereHarta(), vedere)
            apasa(Offset(964f, 478f)); assertEquals(1.25f, vedere.zoom, 0.001f)
            apasa(Offset(964f, 566f)); assertEquals(1f, vedere.zoom, 0.001f)
        } finally { scena.close() }
    }

    @Test fun limite() {
        assertEquals(2.5f, VedereHarta().marita(100f).zoom)
        assertEquals(0.4f, VedereHarta().marita(0.001f).zoom)
        // La limită harta nu se mai mișcă
        val maxim = VedereHarta(2.5f, Offset(30f, 40f))
        assertEquals(maxim, maxim.marita(1.15f, Offset(200f, 10f)))
    }
}

private fun Int.dp() = androidx.compose.ui.unit.Dp(toFloat())
