package com.meth.music.extension

import android.content.Context
import android.util.Base64
import com.meth.music.BuildConfig
import dalvik.system.DexClassLoader
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.zip.ZipInputStream

/**
 * Kilex Music: extension files (.kxt) — reading one, checking it is ours, and loading it.
 *
 * A .kxt is a zip of `extension.json` (what it is), its compiled code (`classes*.dex`) and
 * `signature`. The signature covers every other file's name and SHA-256; it must verify
 * against [BuildConfig.EXTENSION_PUBLIC_KEY] or nothing in the file is ever run — an
 * extension runs inside the app, so a file from anyone else is refused outright.
 */
internal object ExtensionFiles {
    /** What extension.json says. */
    @Serializable
    data class Manifest(
        val id: String,
        val name: String,
        val version: String,
        val apiVersion: Int,
        /** The class implementing [ExtensionService], with a no-argument constructor. */
        val entry: String,
    )

    class Package(val manifest: Manifest, val dex: List<ByteArray>)

    class BadExtension(message: String) : Exception(message)

    const val OLD_FILE = "This extension file is from an older version of the app. Add the newest file (spotify-1.5.kxt or newer)."
    private const val MAX_FILE_BYTES = 40 * 1024 * 1024
    private val DEX = Regex("classes\\d*\\.dex")
    private val SAFE_ID = Regex("[A-Za-z0-9._-]{3,100}")
    private val json = Json { ignoreUnknownKeys = true }

    /** Where added extensions are kept: one verified .kxt per extension. */
    fun dir(context: Context) = File(context.filesDir, "extensions").apply { mkdirs() }

    fun fileFor(context: Context, id: String) = File(dir(context), "$id.kxt")

    /** Reads and checks [bytes]; throws [BadExtension] with a reason the listener can read. */
    fun read(bytes: ByteArray): Package {
        if (bytes.size > MAX_FILE_BYTES) throw BadExtension("This file is too big to be an extension.")
        val files = sortedMapOf<String, ByteArray>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    if (entry.name in files) throw BadExtension("This extension file is damaged.")
                    files[entry.name] = zip.readBytes()
                }
            }
        }.onFailure { if (it is BadExtension) throw it else throw BadExtension("This isn't an extension file.") }

        val signature = files.remove("signature") ?: throw BadExtension("This extension isn't signed.")
        val unexpected = files.keys.filterNot { it == "extension.json" || DEX.matches(it) }
        if (unexpected.isNotEmpty() || "extension.json" !in files || files.keys.none { DEX.matches(it) }) {
            throw BadExtension("This isn't an extension file.")
        }
        if (!verified(files, signature)) throw BadExtension("This extension wasn't made for METH, so it can't be added.")

        val manifest = runCatching { json.decodeFromString(Manifest.serializer(), files.getValue("extension.json").decodeToString()) }
            .getOrElse { throw BadExtension("This extension file is damaged.") }
        if (!SAFE_ID.matches(manifest.id)) throw BadExtension("This extension file is damaged.")
        if (manifest.apiVersion > EXTENSION_API_VERSION) {
            throw BadExtension("This extension needs a newer METH. Update the app first.")
        }
        return Package(manifest, files.filterKeys { DEX.matches(it) }.values.toList())
    }

    /** The same check the extension's build signs: each file's name and SHA-256, in name order. */
    private fun verified(files: Map<String, ByteArray>, signature: ByteArray): Boolean = runCatching {
        val sha = MessageDigest.getInstance("SHA-256")
        val signed = files.entries.joinToString("") { (name, bytes) ->
            name + "\n" + sha.digest(bytes).joinToString("") { "%02x".format(it) } + "\n"
        }.toByteArray()
        val key = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(Base64.decode(BuildConfig.EXTENSION_PUBLIC_KEY, Base64.DEFAULT)))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(signed)
            verify(signature)
        }
    }.getOrDefault(false)

    /**
     * Starts the extension in [pkg]: its code is written out read-only (Android refuses to run
     * code a process could still change) and loaded beside the app's own, so it uses the app's
     * libraries rather than bringing its own.
     */
    fun load(context: Context, pkg: Package): ExtensionService {
        val digest = MessageDigest.getInstance("SHA-256").run {
            pkg.dex.forEach(::update)
            digest().take(8).joinToString("") { "%02x".format(it) }
        }
        val codeDir = File(context.codeCacheDir, "extensions/${pkg.manifest.id}/$digest")
        val paths = pkg.dex.mapIndexed { index, bytes ->
            File(codeDir, "classes$index.dex").also { file ->
                if (!file.exists()) {
                    codeDir.mkdirs()
                    file.writeBytes(bytes)
                }
                file.setWritable(false, false)
                file.setReadOnly()
            }.path
        }
        // Older copies of this extension's code are left behind on an update.
        codeDir.parentFile?.listFiles()?.filter { it != codeDir }?.forEach { it.deleteRecursively() }
        val loader = DexClassLoader(paths.joinToString(File.pathSeparator), null, null, ExtensionFiles::class.java.classLoader)
        // A file built for the app before it was renamed to Meth points at names that no longer
        // exist: say so plainly rather than "couldn't start".
        val instance = try {
            loader.loadClass(pkg.manifest.entry).getDeclaredConstructor().newInstance()
        } catch (e: ClassNotFoundException) {
            throw BadExtension(OLD_FILE)
        } catch (e: LinkageError) {
            throw BadExtension(OLD_FILE)
        }
        return instance as? ExtensionService ?: throw BadExtension(OLD_FILE)
    }

    /** Throws away an extension's kept file and code. */
    fun delete(context: Context, id: String) {
        fileFor(context, id).delete()
        File(context.codeCacheDir, "extensions/$id").deleteRecursively()
    }
}
