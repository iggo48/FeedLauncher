package android.net

class Uri(private val s: String) {
    val path: String? get() = if (s.startsWith("file:")) java.net.URI(s).path else null
    override fun toString() = s
    companion object {
        fun parse(s: String) = Uri(s)
        fun fromFile(f: java.io.File) = Uri(f.toURI().toString())
    }
}
