package android.content

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

interface SharedPreferences {
    fun getString(key: String, defValue: String?): String?
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun getInt(key: String, defValue: Int): Int
    fun getLong(key: String, defValue: Long): Long
    fun getFloat(key: String, defValue: Float): Float
    fun getStringSet(key: String, defValues: Set<String>?): Set<String>?
    fun contains(key: String): Boolean
    fun getAll(): Map<String, Any?>
    fun edit(): Editor

    interface Editor {
        fun putString(key: String, value: String?): Editor
        fun putBoolean(key: String, value: Boolean): Editor
        fun putInt(key: String, value: Int): Editor
        fun putLong(key: String, value: Long): Editor
        fun putFloat(key: String, value: Float): Editor
        fun putStringSet(key: String, values: Set<String>?): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun apply()
        fun commit(): Boolean
    }
}

/** SharedPreferences backed by a small JSON file. */
class FileSharedPreferences(private val file: File) : SharedPreferences {
    private val lock = Any()
    private val data = LinkedHashMap<String, Any?>()

    init {
        try {
            if (file.exists()) {
                val obj = JSONObject(file.readText())
                for (k in obj.keys()) {
                    val v = obj.get(k)
                    data[k] = when (v) {
                        is JSONArray -> (0 until v.length()).map { v.getString(it) }.toSet()
                        JSONObject.NULL -> null
                        else -> v
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun persist() {
        try {
            file.parentFile?.mkdirs()
            val obj = JSONObject()
            for ((k, v) in data) {
                when (v) {
                    null -> {}
                    is Set<*> -> obj.put(k, JSONArray(v.toList()))
                    else -> obj.put(k, v)
                }
            }
            val tmp = File(file.path + ".tmp")
            tmp.writeText(obj.toString())
            // File.renameTo does not replace an existing file on Windows, so only the first save ever landed there
            try {
                java.nio.file.Files.move(
                    tmp.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: Exception) {
                java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (_: Exception) {
        }
    }

    override fun getString(key: String, defValue: String?) = synchronized(lock) { data[key] as? String ?: defValue }
    override fun getBoolean(key: String, defValue: Boolean) = synchronized(lock) { data[key] as? Boolean ?: defValue }
    override fun getInt(key: String, defValue: Int) = synchronized(lock) { (data[key] as? Number)?.toInt() ?: defValue }
    override fun getLong(key: String, defValue: Long) = synchronized(lock) { (data[key] as? Number)?.toLong() ?: defValue }
    override fun getFloat(key: String, defValue: Float) = synchronized(lock) { (data[key] as? Number)?.toFloat() ?: defValue }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?) =
        synchronized(lock) { data[key] as? Set<String> ?: defValues }

    override fun contains(key: String) = synchronized(lock) { data.containsKey(key) }
    override fun getAll(): Map<String, Any?> = synchronized(lock) { HashMap(data) }
    override fun edit(): SharedPreferences.Editor = EditorImpl()

    private inner class EditorImpl : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private val removed = HashSet<String>()
        private var clearAll = false

        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
        override fun putInt(key: String, value: Int) = apply { pending[key] = value }
        override fun putLong(key: String, value: Long) = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = apply { pending[key] = values?.toSet() }
        override fun remove(key: String) = apply { removed.add(key) }
        override fun clear() = apply { clearAll = true }
        override fun apply() { commit() }
        override fun commit(): Boolean {
            synchronized(lock) {
                if (clearAll) data.clear()
                removed.forEach { data.remove(it) }
                for ((k, v) in pending) if (v == null) data.remove(k) else data[k] = v
                persist()
            }
            return true
        }
    }
}
