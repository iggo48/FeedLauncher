import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}

group = "com.feedlauncher"
version = "1.36.1"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// The desktop app reuses the Android app's platform-independent sources (data layer, parsers, Compose screens).
// Android-only pieces are replaced by the thin compatibility layer in src/main/kotlin.
val androidSrc = "../app/src/main/java"
val sharedExcludes = listOf(
    "**/MainActivity.kt",
    "**/FeedLauncherApplication.kt",
    "**/service/PlaybackForegroundService.kt",
    "**/util/PodcastAudioPlayer.kt",
    "**/util/IcoDecoder.kt",
    "**/screens/AppDrawer.kt",
    "**/gamepad/AndroidGamepad.kt",
    "**/data/GameLibrary.kt",
    "**/data/PlatformRoms.kt",
    "**/screens/PlatformRomSettings.kt",
    "**/screens/PlatformDisc.kt",
    "**/screens/PlatformUpdate.kt",
    "**/screens/PlatformAutostart.kt",
    "**/screens/PlatformDisplayMode.kt",
    "**/screens/PlatformScrollbar.kt",
    "**/screens/PlatformVideo.kt",
    "**/screens/PlatformWindow.kt",
    "**/screens/PodcastsWebPlayers.kt"
)
sourceSets.main {
    kotlin.srcDir(androidSrc)
    kotlin.exclude(sharedExcludes.map { it.removePrefix("**/") }.flatMap { listOf("**/$it") })
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.1")
    implementation("org.json:json:20240303")
    // built-in MP3 decoding for podcasts when mpv is not installed
    implementation("com.googlecode.soundlibs:mp3spi:1.9.5.4")
    implementation("net.java.dev.jna:jna:5.14.0")
    implementation("org.xerial:sqlite-jdbc:3.46.1.3")
    implementation("io.coil-kt.coil3:coil-compose:3.0.4")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.0.4")
    implementation("io.coil-kt.coil3:coil-svg:3.0.4")
    // FLAC: ripping audio CDs to lossless files and playing them from the shelf
    implementation("net.sourceforge.javaflacencoder:java-flac-encoder:0.3.7")
    implementation("org.jflac:jflac-codec:1.5.2")
}

// --- Android string resources -> R.string ids + bundled XML -------------------------------------
val androidRes = file("../app/src/main/res")
val generatedRDir = layout.buildDirectory.dir("generated/r")
val generatedResDir = layout.buildDirectory.dir("generated/stringres")

val generateR by tasks.registering {
    val xml = File(androidRes, "values/strings.xml")
    inputs.dir(androidRes)
    outputs.dir(generatedRDir)
    outputs.dir(generatedResDir)
    doLast {
        val names = Regex("""<string\s+name="([A-Za-z0-9_]+)"""").findAll(xml.readText()).map { it.groupValues[1] }.toList()
        val dir = generatedRDir.get().asFile.resolve("com/feedlauncher/app").also { it.mkdirs() }
        val body = StringBuilder("package com.feedlauncher.app\n\nobject R {\n    object string {\n")
        names.forEachIndexed { i, n -> body.append("        const val $n = ${i + 1}\n") }
        body.append("    }\n}\n\nval R_STRING_NAMES: Array<String> = arrayOf(\n")
        names.forEach { body.append("    \"$it\",\n") }
        body.append(")\n")
        dir.resolve("R.kt").writeText(body.toString())
        val resOut = generatedResDir.get().asFile.resolve("strings").also { it.mkdirs() }
        androidRes.listFiles { f -> f.isDirectory && f.name.startsWith("values") }?.forEach { d ->
            val f = File(d, "strings.xml")
            if (f.exists()) f.copyTo(resOut.resolve("${d.name}.xml"), overwrite = true)
        }
    }
}
// the version number as a resource, so the app knows which version it is (self-update)
val generatedVersionDir = layout.buildDirectory.dir("generated/versionres")
val generateVersion by tasks.registering {
    val v = project.version.toString()
    inputs.property("version", v)
    outputs.dir(generatedVersionDir)
    doLast { generatedVersionDir.get().asFile.also { it.mkdirs() }.resolve("version.txt").writeText(v) }
}
tasks.named("processResources") { dependsOn(generateVersion) }
sourceSets.main {
    kotlin.srcDir(generatedRDir)
    resources.srcDir(generatedResDir)
    resources.srcDir(generatedVersionDir)
}
tasks.named("compileKotlin") { dependsOn(generateR) }
tasks.named("processResources") { dependsOn(generateR) }

compose.desktop {
    application {
        mainClass = "com.feedlauncher.desktop.MainKt"
        nativeDistributions {
            // Linux: deb / AppImage; Windows: MSI + a portable app folder (createDistributable)
            targetFormats(TargetFormat.Deb, TargetFormat.AppImage, TargetFormat.Msi)
            // jpackage trims the bundled Java runtime; these modules are needed at runtime (SQLite, HTTPS, XML, ...)
            modules("java.sql", "java.instrument", "java.naming", "java.net.http", "java.management", "jdk.unsupported", "jdk.crypto.ec", "jdk.localedata")
            packageName = "feedlauncher"
            packageVersion = "1.36.1"
            description = "FeedLauncher for desktop"
            windows {
                menuGroup = "FeedLauncher"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "6f1d2a0e-4c7b-4a52-9d0e-3f6a1b8c5e21"
            }
        }
    }
}
