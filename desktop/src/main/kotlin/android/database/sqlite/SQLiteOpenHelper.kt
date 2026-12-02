package android.database.sqlite

import android.content.Context
import com.feedlauncher.desktop.platform.AppDirs
import java.io.File
import java.sql.DriverManager

abstract class SQLiteOpenHelper(
    context: Context,
    private val name: String,
    factory: Any?,
    private val version: Int
) {
    private var db: SQLiteDatabase? = null

    abstract fun onCreate(db: SQLiteDatabase)
    abstract fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int)

    @Synchronized
    private fun open(): SQLiteDatabase {
        db?.let { return it }
        val file = File(AppDirs.dataDir, name)
        file.parentFile?.mkdirs()
        val conn = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
        val database = SQLiteDatabase(conn)
        val current = conn.createStatement().use { st -> st.executeQuery("PRAGMA user_version").use { rs -> if (rs.next()) rs.getInt(1) else 0 } }
        if (current == 0) {
            onCreate(database)
            database.execSQL("PRAGMA user_version = $version")
        } else if (current < version) {
            onUpgrade(database, current, version)
            database.execSQL("PRAGMA user_version = $version")
        }
        db = database
        return database
    }

    val readableDatabase: SQLiteDatabase get() = open()
    val writableDatabase: SQLiteDatabase get() = open()
}
