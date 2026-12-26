package android.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Calendarul cerut de un ecran; este afișat de AplicatieWeb. */
class DatePickerDialog(
    @Suppress("UNUSED_PARAMETER") context: Context,
    internal val laAlegere: (Any?, Int, Int, Int) -> Unit,
    internal val an: Int, internal val luna: Int, internal val zi: Int
) {
    fun show() { curent = this }
    companion object {
        internal var curent by mutableStateOf<DatePickerDialog?>(null)
    }
}
