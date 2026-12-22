package com.feedlauncher.desktop.platform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Properties
import java.util.zip.ZipInputStream
import kotlin.system.exitProcess

/**
 * Self-update of the desktop app from the build artifacts of GitHub Actions: every pushed version is built by the "Build
 * FeedLauncher Desktop" workflows, and the newest artifact is the newest version. Downloading an artifact needs a GitHub login,
 * so a personal access token (read access to Actions, e.g. a fine-grained token for this repository) is kept in the settings; the
 * token of the `gh` command line tool or GH_TOKEN / GITHUB_TOKEN is used when none is saved.
 *
 * The newest artifact is checked in the background, downloaded and unpacked into the cache, and installed the next time the app
 * starts (or at once on "Restart and update"): a small script waits for this process to end, copies the new files over the app
 * folder and starts the app again.
 *
 * Only an app folder that can be found and written to (the portable zip, the per-user MSI) is updated; a `gradle run` or a
 * system-wide install says so in the settings instead.
 */
object Updater {
    private const val REPO = "iggo48/FeedLauncher"
    private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000

    enum class Phase { IDLE, CHECKING, UP_TO_DATE, DOWNLOADING, READY, NEED_LOGIN, ERROR }

    var phase by mutableStateOf(Phase.IDLE); private set
    var latest by mutableStateOf<String?>(null); private set
    var progress by mutableStateOf(0f); private set
    var error by mutableStateOf<String?>(null); private set
    var autoUpdate by mutableStateOf(true)
    /** The token saved in the settings (never shown again); [token] also looks at gh and the environment. */
    var savedToken by mutableStateOf(""); private set

    /** The version this app was built as (from the bundled version.txt). */
    val current: String by lazy {
        try { Updater::class.java.getResourceAsStream("/version.txt")?.use { it.readBytes().toString(Charsets.UTF_8).trim() } } catch (_: Exception) { null } ?: "0"
    }

    private val updateDir: File get() = File(AppDirs.cacheDir, "update").also { it.mkdirs() }
    private val settingsFile: File get() = File(AppDirs.dataDir, "update.properties")
    private val log get() = { m: String -> com.feedlauncher.desktop.disc.DiscLog.log("update: $m") }

    /** The folder the running app lives in (the one with the launcher executable), or null for a development run. */
    val installDir: File? by lazy {
        System.getenv("FEEDLAUNCHER_FAKE_INSTALL")?.let { return@lazy File(it) }
        val exe = ProcessHandle.current().info().command().orElse(null)?.let { File(it) } ?: return@lazy null
        if (!exe.name.startsWith("feedlauncher", ignoreCase = true)) return@lazy null
        val dir = if (Os.isWindows) exe.parentFile else exe.parentFile?.parentFile       // Linux: <app>/bin/feedlauncher
        dir?.takeIf { it.isDirectory && it.canWrite() }
    }
    val supported: Boolean get() = installDir != null && current != "0"

    private fun launcher(dir: File): File = if (Os.isWindows) File(dir, "feedlauncher.exe") else File(dir, "bin/feedlauncher")

    private fun loadSettings() {
        try {
            Properties().apply {
                settingsFile.takeIf { it.isFile }?.inputStream()?.use { load(it) }
                autoUpdate = getProperty("auto", "true") != "false"
                savedToken = getProperty("token", "")
            }
        } catch (_: Exception) {}
    }

    private fun saveSettings() {
        try { Properties().apply { setProperty("auto", autoUpdate.toString()); setProperty("token", savedToken); settingsFile.outputStream().use { store(it, null) } } } catch (_: Exception) {}
    }

    fun setAuto(on: Boolean) { autoUpdate = on; saveSettings() }

    /** Saves (or, when empty, removes) the GitHub token and checks again. */
    fun setToken(t: String) {
        savedToken = t.trim(); saveSettings()
        if (phase == Phase.NEED_LOGIN || phase == Phase.ERROR) phase = Phase.IDLE
        checkNow()
    }

    /** The token to use: the saved one, GH_TOKEN / GITHUB_TOKEN, or what the `gh` tool is logged in with. */
    private fun token(): String? {
        savedToken.takeIf { it.isNotBlank() }?.let { return it }
        (System.getenv("GH_TOKEN") ?: System.getenv("GITHUB_TOKEN"))?.takeIf { it.isNotBlank() }?.let { return it }
        return try {
            val gh = Os.findExecutable(listOf("gh"), listOf("GitHub CLI")) ?: return null
            val p = ProcessBuilder(gh.path, "auth", "token").redirectErrorStream(false).start()
            val out = p.inputStream.readBytes().toString(Charsets.UTF_8).trim()
            if (p.waitFor() == 0 && out.isNotEmpty()) out else null
        } catch (_: Exception) { null }
    }

    // ---------------------------------------------------------------------------------------------------- start up

    /** Call first thing in main(): when an update was downloaded earlier, install it now (this process then ends). */
    fun applyStagedAtStartup() {
        loadSettings()
        if (!supported) return
        val staged = readStaged()
        if (staged == null) {
            // nothing waits: forget the markers of earlier installs
            updateDir.listFiles()?.forEach { if (it.name.startsWith("attempt-") && compare(it.name.removePrefix("attempt-"), current) <= 0) it.delete() }
            return
        }
        if (compare(staged.version, current) <= 0) { cleanup(); return }            // the update is in: tidy up
        val attempt = File(updateDir, "attempt-${staged.version}")
        if (attempt.exists()) { error = "The update ${staged.version} failed before; install it by hand."; phase = Phase.ERROR; return }
        attempt.writeText(System.currentTimeMillis().toString())
        if (!startInstaller(staged)) return
        log("installing ${staged.version} at startup")
        exitProcess(0)
    }

    /** Starts the background checks (at once and every few hours) when automatic updates are on. */
    fun start() {
        if (!supported) return
        readStaged()?.takeIf { compare(it.version, current) > 0 }?.let { latest = it.version; phase = Phase.READY }
        val t = Thread {
            Thread.sleep(20_000)
            while (true) {
                if (autoUpdate && phase != Phase.DOWNLOADING && phase != Phase.READY) runCatching { checkAndDownload() }
                Thread.sleep(CHECK_EVERY_MS)
            }
        }
        t.isDaemon = true; t.name = "updater"; t.start()
    }

    // --------------------------------------------------------------------------------------------- check + download

    fun checkNow() {
        if (phase == Phase.CHECKING || phase == Phase.DOWNLOADING) return
        Thread { runCatching { checkAndDownload() } }.apply { isDaemon = true; start() }
    }

    private class Release(val version: String, val name: String, val url: String, val sha256: String?, val size: Long)

    private fun checkAndDownload() {
        phase = Phase.CHECKING; error = null
        try {
            val tok = token()
            if (tok == null) { phase = Phase.NEED_LOGIN; return }
            val rel = fetchLatest(tok)
            if (rel == null) { phase = Phase.UP_TO_DATE; return }
            latest = rel.version
            if (compare(rel.version, current) <= 0) { phase = Phase.UP_TO_DATE; return }
            val staged = readStaged()
            if (staged != null && staged.version == rel.version && File(staged.dir).isDirectory) { phase = Phase.READY; return }
            download(rel, tok)
        } catch (e: Exception) {
            log("failed: $e")
            error = e.message ?: e.toString()
            if (phase != Phase.NEED_LOGIN) phase = Phase.ERROR
        }
    }

    private fun api(): String = System.getenv("FEEDLAUNCHER_UPDATE_API")?.trimEnd('/') ?: "https://api.github.com"

    private fun open(url: String, token: String?, redirects: Boolean = true): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 60000; c.instanceFollowRedirects = redirects
        c.setRequestProperty("User-Agent", "FeedLauncher-updater"); c.setRequestProperty("Accept", "application/vnd.github+json")
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        return c
    }

    private fun getJson(url: String, token: String): JSONObject {
        val c = open(url, token)
        when (c.responseCode) {
            200 -> {}
            401, 403 -> { phase = Phase.NEED_LOGIN; throw IllegalStateException("GitHub refused the token (${c.responseCode})") }
            else -> throw IllegalStateException("GitHub answered ${c.responseCode}")
        }
        return JSONObject(c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
    }

    /** The newest build of this system's app that has not expired, and the version it was built as. */
    private fun fetchLatest(token: String): Release? {
        val name = if (Os.isWindows) "FeedLauncher-Desktop-Windows-portable" else "FeedLauncher-Desktop-Linux-bundle"
        val list = getJson("${api()}/repos/$REPO/actions/artifacts?name=$name&per_page=20", token).optJSONArray("artifacts") ?: return null
        var best: JSONObject? = null
        for (i in 0 until list.length()) {
            val a = list.getJSONObject(i)
            if (a.optBoolean("expired")) continue
            if (best == null || a.optString("created_at") > best.optString("created_at")) best = a
        }
        val art = best ?: return null
        // an artifact does not say which version it holds: read it from the build file of the commit that was built
        val sha = art.optJSONObject("workflow_run")?.optString("head_sha").orEmpty()
        val version = versionAt(sha, token) ?: return null
        val digest = art.optString("digest").removePrefix("sha256:").takeIf { it.length == 64 }
        return Release(version, name, art.getString("archive_download_url"), digest, art.optLong("size_in_bytes"))
    }

    private fun versionAt(sha: String, token: String): String? {
        if (sha.isEmpty()) return null
        val c = open("${api()}/repos/$REPO/contents/desktop/build.gradle.kts?ref=$sha", token)
        c.setRequestProperty("Accept", "application/vnd.github.raw+json")
        if (c.responseCode != 200) return null
        val text = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        return Regex("""(?m)^version = "([^"]+)"""").find(text)?.groupValues?.get(1)
    }

    private fun download(rel: Release, token: String) {
        phase = Phase.DOWNLOADING; progress = 0f
        cleanup()
        val dest = File(updateDir, rel.version).also { it.deleteRecursively(); it.mkdirs() }
        val archive = File(dest, "artifact.zip")
        // GitHub answers with a redirect to a storage address, which must not get the token
        var c = open(rel.url, token, redirects = false)
        var code = c.responseCode
        if (code in 301..303 || code == 307 || code == 308) {
            val loc = c.getHeaderField("Location") ?: throw IllegalStateException("no download address")
            c = open(loc, null); code = c.responseCode
        }
        if (code != 200) throw IllegalStateException("download answered $code")
        val total = c.contentLengthLong.takeIf { it > 0 } ?: rel.size
        val md = MessageDigest.getInstance("SHA-256")
        c.inputStream.use { input ->
            archive.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); md.update(buf, 0, n); done += n
                    if (total > 0) progress = (done.toFloat() / total).coerceIn(0f, 1f)
                }
            }
        }
        val sum = md.digest().joinToString("") { "%02x".format(it) }
        if (rel.sha256 != null && !sum.equals(rel.sha256, ignoreCase = true)) { dest.deleteRecursively(); throw IllegalStateException("the download is damaged (checksum)") }
        // the artifact is a zip holding the app's own archive (a zip on Windows, a tar.gz on Linux)
        val stage = File(dest, "stage").also { it.mkdirs() }
        unzip(archive, stage)
        archive.delete()
        val out = File(dest, "files").also { it.mkdirs() }
        val inner = stage.listFiles()?.firstOrNull { it.name.endsWith(".zip") || it.name.endsWith(".tar.gz") } ?: throw IllegalStateException("the update has no app archive")
        if (inner.name.endsWith(".zip")) unzip(inner, out) else untar(inner, out)
        stage.deleteRecursively()
        val app = File(out, "feedlauncher").takeIf { launcher(it).isFile } ?: throw IllegalStateException("the update has no launcher")
        File(updateDir, "staged.properties").outputStream().use { Properties().apply { setProperty("version", rel.version); setProperty("dir", app.absolutePath) }.store(it, null) }
        log("downloaded ${rel.version}")
        progress = 1f; phase = Phase.READY
    }

    private fun unzip(zip: File, to: File) {
        val root = to.canonicalPath + File.separator
        ZipInputStream(zip.inputStream().buffered()).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                val f = File(to, e.name)
                if (!f.canonicalPath.startsWith(root)) throw IllegalStateException("bad path in the update")
                if (e.isDirectory) f.mkdirs() else { f.parentFile.mkdirs(); f.outputStream().use { zin.copyTo(it) } }
            }
        }
    }

    private fun untar(tgz: File, to: File) {
        val p = ProcessBuilder("tar", "-xzf", tgz.absolutePath, "-C", to.absolutePath).redirectErrorStream(true).start()
        val out = p.inputStream.readBytes().toString(Charsets.UTF_8)
        if (p.waitFor() != 0) throw IllegalStateException("tar failed: $out")
    }

    // -------------------------------------------------------------------------------------------------- installing

    private class Staged(val version: String, val dir: String)

    private fun readStaged(): Staged? = try {
        val f = File(updateDir, "staged.properties")
        if (!f.isFile) null else Properties().apply { f.inputStream().use { load(it) } }.let { p ->
            val v = p.getProperty("version"); val d = p.getProperty("dir")
            if (v != null && d != null && File(d).isDirectory) Staged(v, d) else null
        }
    } catch (_: Exception) { null }

    private fun cleanup() {
        try { updateDir.listFiles()?.forEach { if (it.name != "attempts") it.deleteRecursively() } } catch (_: Exception) {}
    }

    /** "Restart and update": starts the installer and ends the app. */
    fun installNow() {
        val staged = readStaged() ?: return
        File(updateDir, "attempt-${staged.version}").writeText(System.currentTimeMillis().toString())
        if (startInstaller(staged)) { log("installing ${staged.version} on request"); exitProcess(0) }
    }

    private fun startInstaller(staged: Staged): Boolean {
        val target = installDir ?: return false
        val pid = ProcessHandle.current().pid()
        val exe = launcher(target)
        return try {
            if (Os.isWindows) {
                val script = File(updateDir, "install.cmd")
                script.writeText(
                    "@echo off\r\n" +
                        ":wait\r\ntasklist /FI \"PID eq $pid\" 2>NUL | find \"$pid\" >NUL\r\nif not errorlevel 1 (timeout /t 1 /nobreak >NUL & goto wait)\r\n" +
                        "robocopy \"${staged.dir}\" \"${target.absolutePath}\" /E /IS /IT /R:5 /W:1 /NFL /NDL /NJH /NJS >NUL\r\n" +
                        "if errorlevel 8 exit /b 1\r\n" +
                        "rmdir /s /q \"${File(staged.dir).parentFile.parentFile.absolutePath}\"\r\n" +
                        "start \"\" \"${exe.absolutePath}\"\r\n"
                )
                ProcessBuilder("cmd", "/c", "start", "\"\"", "/min", script.absolutePath).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            } else {
                val script = File(updateDir, "install.sh")
                script.writeText(
                    "#!/bin/sh\n" +
                        "while kill -0 $pid 2>/dev/null; do sleep 1; done\n" +
                        "cp -a '${staged.dir}/.' '${target.absolutePath}/' || exit 1\n" +
                        "rm -rf '${File(staged.dir).parentFile.parentFile.absolutePath}'\n" +
                        "nohup '${exe.absolutePath}' >/dev/null 2>&1 &\n"
                )
                script.setExecutable(true)
                val cmd = if (Os.findExecutable(listOf("setsid")) != null) listOf("setsid", "sh", script.absolutePath) else listOf("sh", script.absolutePath)
                ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            }
            true
        } catch (e: Exception) {
            log("cannot start the installer: $e"); error = e.message ?: e.toString(); phase = Phase.ERROR; false
        }
    }

    /** -1, 0, 1 like compareTo for "1.25.7" style versions. */
    fun compare(a: String, b: String): Int {
        val x = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }
}
