package java.io

/** Fișierele rapoartelor se țin doar în memorie, până la descărcare. */
private val continut = mutableMapOf<String, ByteArray>()

class File(private val cale: String) {
    constructor(dosar: File, nume: String) : this("${dosar.cale}/$nume")
    val name get() = cale.substringAfterLast('/')
    fun exists() = true
    fun mkdirs() = true
    fun readBytes() = continut[cale] ?: ByteArray(0)
    internal fun scrie(date: ByteArray) { continut[cale] = date }
}

abstract class OutputStream : AutoCloseable {
    abstract fun write(date: ByteArray)
    open fun flush() {}
    override fun close() {}
}

open class ByteArrayOutputStream : OutputStream() {
    private var date = ByteArray(0)
    override fun write(date: ByteArray) { this.date += date }
    fun toByteArray(): ByteArray = date
}

class FileOutputStream(private val fisier: File) : ByteArrayOutputStream() {
    override fun close() = fisier.scrie(toByteArray())
}

abstract class InputStream : AutoCloseable {
    abstract fun readBytes(): ByteArray
    override fun close() {}
}

class ByteArrayInputStream(private val date: ByteArray) : InputStream() {
    override fun readBytes() = date
}
