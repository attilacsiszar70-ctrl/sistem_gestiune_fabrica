package androidx.core.content

import android.content.Context
import android.net.Uri
import java.io.File

object FileProvider {
    fun getUriForFile(@Suppress("UNUSED_PARAMETER") context: Context, @Suppress("UNUSED_PARAMETER") autoritate: String, fisier: File) = Uri(fisier.name, fisier.readBytes())
}
