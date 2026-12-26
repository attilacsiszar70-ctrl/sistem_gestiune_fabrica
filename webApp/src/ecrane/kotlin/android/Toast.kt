package android.widget

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class Toast private constructor(internal val text: String) {
    fun show() { curent = this }
    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1
        internal var curent by mutableStateOf<Toast?>(null)
        fun makeText(@Suppress("UNUSED_PARAMETER") context: Context, text: String, @Suppress("UNUSED_PARAMETER") durata: Int) = Toast(text)
    }
}
