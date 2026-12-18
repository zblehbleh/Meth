import java.security.KeyPair
import java.security.MessageDigest
import java.security.Signature
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/*
 * Kilex Music's Spotify extension, built into one file — `spotify.kxt` — that the listener
 * adds inside the app (Settings → Extensions). Kilex Music works fully without it.
 *
 *   ./gradlew :extension-spotify:packageExtension   →   build/outputs/extension/spotify.kxt
 *
 * The file is a zip: `extension.json` (what it is), its compiled code (`classes*.dex`) and
 * `signature` — the app loads it only when that signature is ours (see the root build file).
 *
 * Only the extension's own code goes in: everything it uses from Kilex Music (BitChord's
 * Spotify reader, the contract, Kotlin's libraries) is the app's own copy at run time, so
 * it is compileOnly here.
 *
 * GPL-3.0, like Kilex Music, BitChord and Myspoti, whose code it is built from (see
 * THIRD_PARTY_NOTICES.md). Whoever distributes the .kxt must make this source available.
 */
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val extensionId = "app.kilex.extension.spotify"
val extensionName = "Spotify"
val extensionVersion = "0.0.2"
val extensionEntry = "app.kilex.extension.spotify.SpotifyExtension"
val extensionApiVersion = 1

android {
    namespace = extensionId
    compileSdk = 37

    defaultConfig {
        applicationId = extensionId
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = extensionVersion
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // The app's own copy at run time; see the note at the top.
    compileOnly(project(":shared"))

    testImplementation(project(":shared"))
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}

@Suppress("UNCHECKED_CAST")
val signingKey = rootProject.extra["kilexExtensionKey"] as Lazy<KeyPair>

val packageExtension by tasks.registering {
    group = "kilex"
    description = "Builds spotify.kxt, the file added in Kilex Music's Settings → Extensions."
    dependsOn("assembleDebug")
    val apkDir = layout.buildDirectory.dir("outputs/apk/debug")
    val output = layout.buildDirectory.file("outputs/extension/spotify.kxt")
    outputs.file(output)
    outputs.upToDateWhen { false }
    doLast {
        val apk = apkDir.get().asFile.listFiles { f -> f.extension == "apk" }!!.single()
        val files = sortedMapOf<String, ByteArray>()
        ZipFile(apk).use { zip ->
            zip.entries().asSequence()
                .filter { Regex("""classes\d*\.dex""").matches(it.name) }
                .forEach { files[it.name] = zip.getInputStream(it).readBytes() }
        }
        files["extension.json"] = (
            """{"id":"$extensionId","name":"$extensionName","version":"$extensionVersion",""" +
                """"apiVersion":$extensionApiVersion,"entry":"$extensionEntry"}"""
            ).toByteArray()
        // What is signed: each file's name and SHA-256, in name order. The app checks the same.
        val sha = { bytes: ByteArray -> MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } }
        val manifest = files.entries.joinToString("") { (name, bytes) -> "$name\n${sha(bytes)}\n" }.toByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(signingKey.value.private)
            update(manifest)
            sign()
        }
        val out = output.get().asFile.apply { parentFile.mkdirs() }
        ZipOutputStream(out.outputStream()).use { zip ->
            (files + ("signature" to signature)).forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        logger.lifecycle("Extension: ${out.path} (${out.length() / 1024} KB)")
    }
}
