package com.meth.music.data.stats

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.meth.music.BuildConfig
import com.meth.music.MethApplication
import com.meth.music.auth.AuthStore
import com.meth.music.data.OfflinePlaylists
import com.meth.music.data.edits.SongEdits
import com.meth.music.data.innertube.Innertube
import com.meth.music.data.local.ListenHistory
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.SearchHistory
import com.meth.music.data.spotify.LocalPlaylistStore
import com.meth.music.download.Downloads
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Required
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Everything this app knows about you, as one file, for moving phones and for seeing what is kept.
 *
 * The plain file holds every preference except credentials ([AppSettings.exportPrefs]), every month
 * of listening, the local listen history, hand-edited songs, device playlists and extension playlist
 * imports. The password-protected variant also holds [AuthStore]'s logins, which are only ever
 * written inside the encrypted payload.
 *
 * Each preference carries its type, because a Float read back from plain JSON as a Double would
 * crash later with a class cast. Unrecognised entries are skipped.
 */
object Backup {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /** The same rules without the indentation, for copies no one reads by eye. */
    private val compactJson = Json(json) { prettyPrint = false }

    /** A suggested filename, dated so successive exports don't collide. */
    fun suggestedName(): String =
        "METH-backup-${DateTimeFormatter.ofPattern("yyyy-MM-dd").format(
            Instant.now().atZone(ZoneId.systemDefault()),
        )}.json"

    /** What an export carries, and whether it is locked with a password. */
    data class ExportOptions(
        val includeCredentials: Boolean = false,
        val password: String? = null,
    )

    /**
     * Writes a backup to [target], a document the user picked.
     *
     * Through the content resolver rather than a [java.io.File] because the
     * destination is wherever they chose — Drive, a USB stick, a folder this app
     * has no path to and no permission for. The picker grants access to that one
     * document and nothing else, which is the correct amount.
     *
     * A backup that includes logins must have a password. That is checked here,
     * not only in the screen, so a future caller cannot write a plaintext
     * credential file by forgetting the check.
     */
    suspend fun exportTo(
        context: Context,
        target: Uri,
        options: ExportOptions = ExportOptions(),
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(!options.includeCredentials || !options.password.isNullOrBlank()) {
                "Set a password to include login data"
            }
            context.contentResolver.openOutputStream(target, "wt")
                ?.use { writeTo(context, it, pretty = true, options) }
                ?: error("Couldn't open that file for writing")
        }.onFailure { if (it is CancellationException) throw it }
    }

    /**
     * Writes a backup into [out], returning how many months of listening it
     * held. [out] is left open: the caller owns it.
     *
     * [options] with a password writes [EncryptedBackupEnvelope] around the same
     * JSON, so old builds still refuse it as an unknown file rather than reading
     * half of it. [options.includeCredentials] adds [AuthStore]'s encrypted
     * store's contents to the payload; without a password that is refused.
     */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun writeTo(
        context: Context,
        out: OutputStream,
        pretty: Boolean,
        options: ExportOptions = ExportOptions(),
    ): Int = withContext(Dispatchers.IO) {
        require(!options.includeCredentials || !options.password.isNullOrBlank()) {
            "Set a password to include login data"
        }
        val buckets = ListeningStats.exportAll()
        val file = BackupFile(
            versionName = BuildConfig.VERSION_NAME,
            exportedAt = Instant.now().toString(),
            settings = AppSettings.exportPrefs().mapNotNull { (key, value) ->
                PrefValue.of(value)?.let { key to it }
            }.toMap(),
            listening = buckets,
            listenHistory = context.fileText("listen_history.jsonl"),
            songEdits = context.fileText("song_edits.json"),
            extras = EXTRA_PREFS.mapNotNull { name ->
                runCatching { name to context.prefsSnapshot(name) }.getOrNull()
            }.toMap(),
            credentials = if (options.includeCredentials) authStore(context).exportCredentials() else null,
        )
        val encode = if (pretty) json else compactJson
        val payload = encode.encodeToString(BackupFile.serializer(), file)
        val password = options.password?.takeIf { it.isNotBlank() }
        val bytes = if (password == null) {
            payload.toByteArray(Charsets.UTF_8)
        } else {
            encode.encodeToString(
                EncryptedBackupEnvelope.serializer(),
                BackupCrypto.seal(payload, password),
            ).toByteArray(Charsets.UTF_8)
        }
        out.write(bytes)
        out.flush()
        buckets.size
    }

    /**
     * Reads [source] and replaces this device's settings and listening with it.
     *
     * Validated before anything is written: a file that isn't one of ours, or is
     * from a schema this build can't read, is refused whole. A half-applied
     * import is worse than a refused one — it leaves settings from two devices
     * mixed together with nothing to say which came from where.
     *
     * An encrypted file needs its [password]; a plain one ignores it.
     */
    suspend fun importFrom(context: Context, source: Uri, password: String? = null): Result<Summary> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(source)
                    ?.use { readFrom(context, it, password) }
                    ?: error("Couldn't open that file")
            }.onFailure { if (it is CancellationException) throw it }
        }

    /**
     * Reads a backup from [input] and applies it, under the same all-or-nothing
     * rule as [importFrom]: everything is parsed and checked before anything on
     * this device is touched. [input] is left open: the caller owns it.
     */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun readFrom(context: Context, input: InputStream, password: String? = null): Summary =
        withContext(Dispatchers.IO) {
            val text = input.readBytes().toString(Charsets.UTF_8)
            val file = decode(text, password)
            require(file.app == APP_TAG) { "That backup is from another app" }
            require(file.version in 1..SCHEMA_VERSION) {
                "That backup was written by a newer version of METH"
            }

            ListeningStats.importAll(file.listening)
            AppSettings.importPrefs(file.settings.mapValues { it.value.decoded() })
            // Extras are only touched when the file says it carries them; an
            // older plain backup must not erase device playlists it never knew.
            if (file.version >= 2) {
                restorePrefs(context, "bitchord_offline_playlists", file.extras[OFFLINE_PLAYLISTS])
                restorePrefs(context, "bitchord_local_playlists", file.extras[LOCAL_PLAYLISTS])
                restoreFile(context, "listen_history.jsonl", file.listenHistory)
                restoreFile(context, "song_edits.json", file.songEdits)
                runCatching { OfflinePlaylists.reload() }
                runCatching { LocalPlaylistStore.reload() }
                runCatching { ListenHistory.init(context) }
                runCatching { SongEdits.load(context.getFileStreamPath("song_edits.json")) }
            }
            // Credentials last: their restore may change what the settings
            // flows above read for scrobbling, Discord and the account.
            file.credentials?.let { restoreCredentials(context, it) }
            AppSettings.reload()
            // Share AppSettings' preference file, so the line above already overwrote them;
            // they just don't know yet.
            SearchHistory.reload()
            Downloads.reload()
            Summary(
                months = file.listening.size,
                settings = file.settings.size,
                from = file.versionName,
                at = file.exportedAt,
                credentials = file.credentials != null,
                localHistory = file.listenHistory != null,
                extras = file.extras.keys.toList(),
            )
        }

    private fun decode(text: String, password: String?): BackupFile {
        val envelope = runCatching {
            json.decodeFromString(EncryptedBackupEnvelope.serializer(), text)
        }.getOrNull()
        if (envelope != null && envelope.format == ENCRYPTED_FORMAT) {
            require(!password.isNullOrBlank()) {
                "This backup is encrypted. Enter its password."
            }
            val plain = BackupCrypto.open(envelope, password)
            return runCatching { json.decodeFromString(BackupFile.serializer(), plain) }
                .getOrElse {
                    if (it is CancellationException) throw it
                    error("That doesn't look like a METH backup")
                }
        }
        return runCatching { json.decodeFromString(BackupFile.serializer(), text) }
            .getOrElse {
                if (it is CancellationException) throw it
                error("That doesn't look like a METH backup")
            }
    }

    private fun authStore(context: Context): AuthStore =
        runCatching { MethApplication.authStore }.getOrElse { AuthStore(context) }

    /**
     * Replaces the logins this device holds with the backup's, then hands the
     * restored account to the HTTP layer so the app is signed in without a
     * restart. The account adapter's own cookie remains the source of truth;
     * this is its mirror, exactly as at launch.
     */
    private fun restoreCredentials(context: Context, values: Map<String, String>) {
        val auth = authStore(context)
        auth.importCredentials(values)
        val session = auth.activeSession
        auth.cookie = session?.cookie
        Innertube.cookie = session?.cookie
        if (session != null) {
            session.profiles.firstOrNull { it.profileId == session.activeProfileId }
                ?.let { profile ->
                    Innertube.selectChannel(profile.pageId, profile.dataSyncId, profile.authUser)
                }
        }
    }

    /**
     * The login store, sealed for a Drive manifest. The same AES-GCM envelope
     * as the local backup, so a Drive copy is protected by the listener's own
     * password rather than by the Drive account alone.
     */
    fun sealCredentials(values: Map<String, String>, password: String): String {
        val plain = compactJson.encodeToString(MapSerializer(String.serializer(), String.serializer()), values)
        return compactJson.encodeToString(EncryptedBackupEnvelope.serializer(), BackupCrypto.seal(plain, password))
    }

    /** Opens a sealed login store, or null when the password is wrong. */
    fun openCredentials(sealed: String, password: String): Map<String, String>? = runCatching {
        val envelope = compactJson.decodeFromString(EncryptedBackupEnvelope.serializer(), sealed)
        val plain = BackupCrypto.open(envelope, password)
        compactJson.decodeFromString(MapSerializer(String.serializer(), String.serializer()), plain)
    }.getOrNull()

    /** Applies a restored login store to the encrypted auth store and the live HTTP layer. */
    fun applyCredentials(context: Context, values: Map<String, String>) {
        restoreCredentials(context, values)
        AppSettings.reload()
    }

    private fun Context.fileText(name: String): String? = runCatching {
        getFileStreamPath(name).takeIf { it.isFile }?.readText()
    }.getOrNull()

    private fun restoreFile(context: Context, name: String, text: String?) {
        val file = context.getFileStreamPath(name)
        runCatching {
            if (text == null) file.delete() else file.writeText(text)
        }
    }

    private fun Context.prefsSnapshot(name: String): Map<String, PrefValue> =
        getSharedPreferences(name, Context.MODE_PRIVATE).all.mapNotNull { (key, value) ->
            PrefValue.of(value)?.let { key to it }
        }.toMap()

    private fun restorePrefs(context: Context, name: String, values: Map<String, PrefValue>?) {
        if (values == null) return
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        prefs.edit().clear().apply {
            values.forEach { (key, value) -> putPref(this, key, value.decoded()) }
        }.apply()
    }

    private fun putPref(editor: SharedPreferences.Editor, key: String, value: Any?) {
        when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is String -> editor.putString(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            else -> Unit
        }
    }

    /** What an import turned out to contain, for the line shown afterwards. */
    data class Summary(
        val months: Int,
        val settings: Int,
        val from: String,
        val at: String,
        val credentials: Boolean = false,
        val localHistory: Boolean = false,
        val extras: List<String> = emptyList(),
    )

    private const val APP_TAG = "bitchord"

    /**
     * Bump when the shape below stops being readable by an older build. A file
     * from a *newer* schema is refused rather than partially read; one from an
     * older schema is read as-is, since every field has a default.
     */
    private const val SCHEMA_VERSION = 2

    private const val ENCRYPTED_FORMAT = "meth-backup-encrypted"

    private const val OFFLINE_PLAYLISTS = "bitchord_offline_playlists"
    private const val LOCAL_PLAYLISTS = "bitchord_local_playlists"
    private val EXTRA_PREFS = listOf(OFFLINE_PLAYLISTS, LOCAL_PLAYLISTS)

    @Serializable
    data class BackupFile(
        @Required val app: String = APP_TAG,
        @Required val version: Int = SCHEMA_VERSION,
        /** Which build wrote it — for the reader, not for any logic here. */
        val versionName: String = "",
        val exportedAt: String = "",
        @Required val settings: Map<String, PrefValue> = emptyMap(),
        @Required val listening: List<StoredBucket> = emptyList(),
        /** Raw JSON lines from the local listen history file. */
        val listenHistory: String? = null,
        /** Raw JSON from the Edit song store. */
        val songEdits: String? = null,
        /** Device-only playlists and imports, by prefs file name. */
        val extras: Map<String, Map<String, PrefValue>> = emptyMap(),
        /**
         * [AuthStore]'s decrypted contents. Null in every plain export; only
         * present inside [EncryptedBackupEnvelope] when the user asked for
         * login data and set a password.
         */
        val credentials: Map<String, String>? = null,
    )

    /** One preference, with the type it has to be restored as. */
    @Serializable
    data class PrefValue(
        val type: String,
        val value: String? = null,
        val values: List<String> = emptyList(),
    ) {
        fun decoded(): Any? = when (type) {
            BOOLEAN -> value?.toBooleanStrictOrNull()
            INT -> value?.toIntOrNull()
            LONG -> value?.toLongOrNull()
            FLOAT -> value?.toFloatOrNull()
            STRING -> value
            STRING_SET -> values.toSet()
            else -> null
        }

        companion object {
            /**
             * Numbers go out as strings on purpose. JSON has one number type and
             * every parser picks its own Kotlin type back off it, which is
             * exactly the ambiguity this whole class exists to remove.
             */
            fun of(value: Any?): PrefValue? = when (value) {
                is Boolean -> PrefValue(BOOLEAN, value.toString())
                is Int -> PrefValue(INT, value.toString())
                is Long -> PrefValue(LONG, value.toString())
                is Float -> PrefValue(FLOAT, value.toString())
                is String -> PrefValue(STRING, value)
                is Set<*> -> PrefValue(STRING_SET, values = value.filterIsInstance<String>())
                else -> null
            }

            private const val BOOLEAN = "bool"
            private const val INT = "int"
            private const val LONG = "long"
            private const val FLOAT = "float"
            private const val STRING = "string"
            private const val STRING_SET = "stringSet"
        }
    }
}

/** The password-protected wrapper around a [Backup.BackupFile] JSON payload. */
@Serializable
internal data class EncryptedBackupEnvelope(
    val format: String = "meth-backup-encrypted",
    val version: Int = 1,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = BackupCrypto.ITERATIONS,
    val salt: String,
    val iv: String,
    val ciphertext: String,
)

/**
 * AES-256-GCM with a PBKDF2 key. Kept separate from [Backup] so it can be
 * tested without an Android context.
 */
internal object BackupCrypto {
    const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun seal(plain: String, password: String): EncryptedBackupEnvelope {
        require(password.isNotBlank()) { "Set a password to encrypt a backup" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            key(password, salt, ITERATIONS),
            GCMParameterSpec(TAG_BITS, iv),
        )
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return EncryptedBackupEnvelope(
            salt = base64(salt),
            iv = base64(iv),
            ciphertext = base64(ciphertext),
        )
    }

    fun open(envelope: EncryptedBackupEnvelope, password: String): String {
        require(password.isNotBlank()) {
            "This backup is encrypted. Enter its password."
        }
        require(envelope.iterations in 10_000..1_000_000) {
            "That backup's encryption settings are not supported"
        }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(password, unbase64(envelope.salt), envelope.iterations),
                GCMParameterSpec(TAG_BITS, unbase64(envelope.iv)),
            )
            return String(cipher.doFinal(unbase64(envelope.ciphertext)), Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            throw IllegalArgumentException("That password is not right", e)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("That backup's encryption is damaged", e)
        }
    }

    private fun key(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun base64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private fun unbase64(text: String): ByteArray = Base64.getDecoder().decode(text)
}
