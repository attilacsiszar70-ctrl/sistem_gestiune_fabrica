package androidx.activity.compose

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import compat.alegeFisier

class LansatorFisiere(private val laAlegere: (Uri?) -> Unit) {
    fun launch(tipuri: String) = alegeFisier(tipuri) { laAlegere(Uri("imagine", it)) }
}

@Composable
fun rememberLauncherForActivityResult(@Suppress("UNUSED_PARAMETER") contract: ActivityResultContracts.GetContent, onResult: (Uri?) -> Unit): LansatorFisiere {
    val actual = rememberUpdatedState(onResult)
    return androidx.compose.runtime.remember { LansatorFisiere { actual.value(it) } }
}
