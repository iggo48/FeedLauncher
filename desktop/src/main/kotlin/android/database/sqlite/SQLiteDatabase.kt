package android.database.sqlite

import android.content.ContentValues
import android.database.Cursor
import java.sql.Connection

/** android.database.sqlite.SQLiteDatabase on top of sqlite-jdbc (just what the shared code uses). */
class SQLiteDatabase(internal val conn: Connection) {
    private var depth = 0
    private var success = false

    fun execSQL(sql: String) {
        conn.createStatement().use { it.execute(sql) }
    }

    fun rawQuery(sql: String, args: Array<String>?): Cursor {
        val ps = conn.prepareStatement(sql)
        args?.forEachIndexed { i, a -> ps.setString(i + 1, a) }
        return Cursor(ps.executeQuery())
    }

    private fun bind(ps: java.sql.PreparedStatement, startIndex: Int, values: Collection<Any?>) {
        var i = startIndex
        for (v in values) {
            when (v) {
                null -> ps.setObject(i, null)
                is String -> ps.setString(i, v)
                is Long -> ps.setLong(i, v)
                is Int -> ps.setInt(i, v)
                is Double -> ps.setDouble(i, v)
                is Boolean -> ps.setInt(i, if (v) 1 else 0)
                else -> ps.setObject(i, v)
            }
            i++
        }
    }

    fun insertWithOnConflict(table: String, nullColumnHack: String?, values: ContentValues, conflictAlgorithm: Int): Long {
        val m = values.valueSet()
        val verb = if (conflictAlgorithm == CONFLICT_REPLACE) "INSERT OR REPLACE" else "INSERT"
        val sql = "$verb INTO $table (${m.keys.joinToString(",")}) VALUES (${m.keys.joinToString(",") { "?" }})"
        conn.prepareStatement(sql).use { ps ->
            bind(ps, 1, m.values)
            ps.executeUpdate()
        }
        return 1L
    }

    fun update(table: String, values: ContentValues, whereClause: String?, whereArgs: Array<String>?): Int {
        val m = values.valueSet()
        val sql = "UPDATE $table SET ${m.keys.joinToString(",") { "$it = ?" }}" +
            (if (whereClause != null) " WHERE $whereClause" else "")
        conn.prepareStatement(sql).use { ps ->
            bind(ps, 1, m.values)
            whereArgs?.forEachIndexed { i, a -> ps.setString(m.size + i + 1, a) }
            return ps.executeUpdate()
        }
    }

    fun delete(table: String, whereClause: String?, whereArgs: Array<String>?): Int {
        val sql = "DELETE FROM $table" + (if (whereClause != null) " WHERE $whereClause" else "")
        conn.prepareStatement(sql).use { ps ->
            whereArgs?.forEachIndexed { i, a -> ps.setString(i + 1, a) }
            return ps.executeUpdate()
        }
    }

    fun beginTransaction() {
        if (depth == 0) { conn.autoCommit = false; success = false }
        depth++
    }

    fun setTransactionSuccessful() { success = true }

    fun endTransaction() {
        depth--
        if (depth == 0) {
            if (success) conn.commit() else conn.rollback()
            conn.autoCommit = true
        }
    }

    fun close() { try { conn.close() } catch (_: Exception) {} }

    companion object {
        const val CONFLICT_REPLACE = 5
        const val CONFLICT_NONE = 0
    }
}
