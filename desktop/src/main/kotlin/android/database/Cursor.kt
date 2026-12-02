package android.database

import java.io.Closeable
import java.sql.ResultSet

class Cursor(private val rs: ResultSet) : Closeable {
    private var first = true
    private val cols: Map<String, Int> = (1..rs.metaData.columnCount).associate { rs.metaData.getColumnLabel(it).lowercase() to it - 1 }

    fun moveToNext(): Boolean = rs.next()
    fun moveToFirst(): Boolean = rs.next()
    fun getColumnIndex(name: String): Int = cols[name.lowercase()] ?: -1
    fun getString(i: Int): String = rs.getString(i + 1) ?: ""
    fun getLong(i: Int): Long = rs.getLong(i + 1)
    fun getInt(i: Int): Int = rs.getInt(i + 1)
    fun getDouble(i: Int): Double = rs.getDouble(i + 1)
    fun isNull(i: Int): Boolean { rs.getObject(i + 1); return rs.wasNull() }
    override fun close() {
        try { rs.statement?.close() } catch (_: Exception) {}
        try { rs.close() } catch (_: Exception) {}
    }
}
