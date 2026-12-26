package com.meth.music.extension

import android.app.Application
import android.content.Context
import android.net.Uri
import com.meth.music.data.DebugLog as Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** One added extension and what it said about itself. */
data class InstalledExtension(
    val info: ExtensionInfo,
    val status: ExtensionStatus,
    val service: ExtensionService,
) {
    val id: String get() = info.id
    val name: String get() = info.name
    val connected: Boolean get() = status.connected
    fun has(feature: ExtensionFeature) = feature in info.features
}

/**
 * Kilex Music: the extensions added in Settings → Extensions, each a signed .kxt file (see
 * [ExtensionFiles]) loaded into the app.
 *
 * Speed comes first: an extension never holds the app up.
 * - What each extension said last time is remembered, so the app knows from its first frame
 *   which ones are there and connected; their code loads off the main thread straight after,
 *   and a call made before then simply waits for it.
 * - Every call has a short time limit and runs off the main thread (see [ExtensionCalls]).
 *
 * Nothing here knows any service by name: the rest of the app reads [extensions].
 */
object ExtensionHost {
    private const val TAG = "ExtensionHost"
    private const val STATUS_TIMEOUT_MS = 3_000L
    private const val LOAD_WAIT_MS = 6_000L
    private const val PREFS = "kilex_extensions"
    private const val KEY_KNOWN = "known"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _extensions = MutableStateFlow<List<InstalledExtension>>(emptyList())

    /** Every added extension, connected or not, in a stable order. */
    val extensions: StateFlow<List<InstalledExtension>> = _extensions.asStateFlow()

    private lateinit var app: Context

    /** Each extension's loaded code, filled in once it has loaded. */
    private val loaded = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<ExtensionService?>>()
    private var statusJob: Job? = null

    @Serializable
    private data class Known(val info: ExtensionInfo, val status: ExtensionStatus)

    private val json = Json { ignoreUnknownKeys = true }
    private val knownSerializer = ListSerializer(Known.serializer())

    fun init(application: Application) {
        app = application
        _extensions.value = remembered()
        scope.launch { _extensions.drop(1).collect(::remember) }
        scope.launch { loadAll() }
    }

    /** The connected extensions that fill [feature]. */
    fun serving(feature: ExtensionFeature): List<InstalledExtension> =
        _extensions.value.filter { it.connected && it.has(feature) }

    fun find(id: String): InstalledExtension? = _extensions.value.firstOrNull { it.id == id }

    /**
     * Adds the extension file at [uri] (replacing an older copy of the same one). Its name on
     * success; on failure, a reason the listener can read.
     */
    suspend fun add(uri: Uri): Result<String> = runCatching {
        val bytes = withContext(Dispatchers.IO) {
            // Bounded, not readBytes(): a 4 GB document picked in the add-extension flow used to
            // OOM the app before the 40 MB check inside read() could run.
            app.contentResolver.openInputStream(uri)?.use {
                com.meth.music.data.sources.readBounded(it, ExtensionFiles.MAX_FILE_BYTES.toLong())
            } ?: throw ExtensionFiles.BadExtension("Couldn't open that file.")
        }
        val pkg = withContext(Dispatchers.Default) { ExtensionFiles.read(bytes) }
        write(pkg.manifest.id, bytes)
        start(pkg) ?: throw ExtensionFiles.BadExtension(startError ?: "This extension couldn't start.")
        pkg.manifest.name
    }.recoverCatching { error ->
        throw if (error is ExtensionFiles.BadExtension) error else ExtensionFiles.BadExtension("Couldn't add that extension.")
    }

    /**
     * METH: puts a downloaded extension file in place of the one the listener added, when it is
     * signed for METH ([ExtensionFiles.read] checks), is the same extension, and is newer. If the new
     * copy won't start, the old one goes back. The new version on success, else null.
     */
    internal suspend fun update(bytes: ByteArray): String? = runCatching {
        val pkg = withContext(Dispatchers.Default) { ExtensionFiles.read(bytes) }
        val id = pkg.manifest.id
        // Let the copy on the phone finish loading first, so it can't replace the new one after.
        withTimeoutOrNull(STATUS_TIMEOUT_MS) { deferredFor(id).await() }
        val current = find(id) ?: return@runCatching null
        if (!com.meth.music.data.AppUpdateChecker.isNewerExtension(pkg.manifest.version, current.info.version)) return@runCatching null
        val target = ExtensionFiles.fileFor(app, id)
        val old = withContext(Dispatchers.IO) { target.takeIf { it.exists() }?.readBytes() }
        write(id, bytes)
        if (start(pkg) != null) return@runCatching pkg.manifest.version
        Log.w(TAG, "$id ${pkg.manifest.version} didn't start; keeping ${current.info.version}")
        if (old != null) {
            write(id, old)
            runCatching { ExtensionFiles.read(old) }.getOrNull()?.let { start(it) }
        }
        null
    }.onFailure { Log.w(TAG, "Update not used: ${it.message}") }.getOrNull()

    private suspend fun write(id: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val target = ExtensionFiles.fileFor(app, id)
        val temp = java.io.File(target.path + ".part").apply { writeBytes(bytes) }
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
    }

    /** Removes an extension: its rows, cards and code go. */
    fun remove(id: String) {
        loaded.remove(id)
        _extensions.update { list -> list.filterNot { it.id == id } }
        scope.launch(Dispatchers.IO) {
            ExtensionFiles.delete(app, id)
            ExtensionCalls.forgetHome(app, id)
        }
    }

    // ---- Loading ----

    private suspend fun loadAll() {
        val files = withContext(Dispatchers.IO) { ExtensionFiles.dir(app).listFiles { f -> f.extension == "kxt" }.orEmpty().toList() }
        val ids = files.map { it.nameWithoutExtension }.toSet()
        // Remembered from last time but its file is gone.
        _extensions.update { list -> list.filter { it.id in ids } }
        files.forEach { file ->
            val pkg = withContext(Dispatchers.IO) {
                runCatching { ExtensionFiles.read(file.readBytes()) }
                    .onFailure { Log.w(TAG, "${file.name}: ${it.message}") }
                    .getOrNull()
            }
            if (pkg == null) {
                deferredFor(file.nameWithoutExtension).complete(null)
                _extensions.update { list -> list.filterNot { it.id == file.nameWithoutExtension } }
            } else {
                start(pkg)
            }
        }
    }

    /** Why the last [start] failed, when the file said; shown when adding. */
    @Volatile private var startError: String? = null

    /** Loads [pkg]'s code, asks it what it is, and lists it. Null when it can't start. */
    private suspend fun start(pkg: ExtensionFiles.Package): InstalledExtension? {
        val id = pkg.manifest.id
        val service = withContext(Dispatchers.IO) {
            runCatching { ExtensionFiles.load(app, pkg) }
                .onFailure {
                    Log.w(TAG, "$id didn't load: ${it.message}")
                    startError = (it as? ExtensionFiles.BadExtension)?.message
                }
                .onSuccess { startError = null }
                .getOrNull()
        }
        // A new copy (an update) replaces the old one for every later call.
        val line = CompletableDeferred(service)
        loaded.put(id, line)?.complete(service)
        if (service == null) return null
        val info = withTimeoutOrNull(STATUS_TIMEOUT_MS) { runCatching { withContext(Dispatchers.IO) { service.info() } }.getOrNull() }
            ?.takeIf { it.id == id }
            ?: return null.also { Log.w(TAG, "$id didn't say what it is") }
        val entry = InstalledExtension(info, askStatus(service), waiting(id))
        _extensions.update { list -> (list.filterNot { it.id == id } + entry).sortedBy { it.name } }
        return entry
    }

    private fun deferredFor(id: String): CompletableDeferred<ExtensionService?> = loaded.computeIfAbsent(id) { CompletableDeferred() }

    /** Calls go to [id]'s loaded code, waiting briefly for it right after the app starts. */
    private fun waiting(id: String): ExtensionService = object : ExtensionService {
        suspend fun target(): ExtensionService =
            withTimeoutOrNull(LOAD_WAIT_MS) { deferredFor(id).await() } ?: error("$id isn't loaded")

        override suspend fun info() = target().info()
        override suspend fun status() = target().status()
        override suspend fun home() = target().home()
        override suspend fun library() = target().library()
        override suspend fun page(card: ExtCard, cursor: String?) = target().page(card, cursor)
        override suspend fun song(id: String) = target().song(id)
        // Every call the contract has must pass through, or it silently answers with the default.
        override suspend fun moods() = target().moods()
        override suspend fun mood(id: String) = target().mood(id)
        override suspend fun search(query: String, kind: SearchKind?) = target().search(query, kind)
        override suspend fun suggestions(query: String) = target().suggestions(query)
        override suspend fun like(songIds: List<String>, liked: Boolean) = target().like(songIds, liked)
        override suspend fun liked(songIds: List<String>) = target().liked(songIds)
        override suspend fun save(card: ExtCard, saved: Boolean) = target().save(card, saved)
        override suspend fun addToPlaylist(playlistId: String, songIds: List<String>) = target().addToPlaylist(playlistId, songIds)
        override suspend fun radio(songId: String) = target().radio(songId)
        override suspend fun playlistSuggestions(playlistId: String, skipIds: List<String>, limit: Int) =
            target().playlistSuggestions(playlistId, skipIds, limit)
        override suspend fun playlistFaces(playlistId: String) = target().playlistFaces(playlistId)
        override suspend fun removeFromPlaylist(playlistId: String, songIds: List<String>) = target().removeFromPlaylist(playlistId, songIds)
        override suspend fun renamePlaylist(playlistId: String, name: String) = target().renamePlaylist(playlistId, name)
        override suspend fun setPlaylistCover(playlistId: String, jpegBase64: String) = target().setPlaylistCover(playlistId, jpegBase64)
        override suspend fun audioUrl(songId: String) = target().audioUrl(songId)
        override suspend fun createPlaylist(name: String, songIds: List<String>) = target().createPlaylist(name, songIds)
        override suspend fun deletePlaylist(playlistId: String) = target().deletePlaylist(playlistId)
        override suspend fun likedSongIds() = target().likedSongIds()
        override suspend fun invite(kind: com.meth.music.extension.InviteKind, name: String) = target().invite(kind, name)
        override suspend fun artist(id: String) = target().artist(id)
        override suspend fun plays(songIds: List<String>) = target().plays(songIds)
        override suspend fun profile(userId: String?) = target().profile(userId)
        override suspend fun people(userId: String, followers: Boolean) = target().people(userId, followers)
        override suspend fun follow(card: ExtCard, follow: Boolean) = target().follow(card, follow)
        override suspend fun block(userId: String, blocked: Boolean) = target().block(userId, blocked)
        override suspend fun radioCard(kind: CardKind, id: String) = target().radioCard(kind, id)
        override suspend fun link(kind: CardKind, id: String) = target().link(kind, id)
        override suspend fun listen(state: com.meth.music.extension.ListenState?) = target().listen(state)
        override suspend fun listenStatus() = target().listenStatus()
        override suspend fun history() = target().history()
        override suspend fun friendActivity() = target().friendActivity()
        override suspend fun drmAudio(songId: String) = target().drmAudio(songId)
        override suspend fun drmPrepare(songId: String) = target().drmPrepare(songId)
        override suspend fun drmFile(songId: String) = target().drmFile(songId)
        override suspend fun premium() = target().premium()
        override suspend fun drmLicence(challenge: ByteArray) = target().drmLicence(challenge)
        override suspend fun drmCertificate() = target().drmCertificate()
    }

    private suspend fun askStatus(service: ExtensionService): ExtensionStatus =
        withTimeoutOrNull(STATUS_TIMEOUT_MS) { runCatching { withContext(Dispatchers.IO) { service.status() } }.getOrNull() }
            ?: ExtensionStatus(connected = false)

    /**
     * Asks each extension again whether it's connected — after a sign-in in Settings, say.
     * Cheap (no network), and a burst of calls asks once.
     */
    fun refreshStatus() {
        if (!::app.isInitialized) return
        statusJob?.cancel()
        statusJob = scope.launch {
            delay(150)
            _extensions.value.forEach { extension ->
                if (loaded[extension.id]?.isCompleted != true) return@forEach // Still loading: start() asks.
                val status = askStatus(extension.service)
                if (status != extension.status) {
                    _extensions.update { list -> list.map { if (it.id == extension.id) it.copy(status = status) else it } }
                }
            }
        }
    }

    // ---- What was there last time ----

    private fun remembered(): List<InstalledExtension> = runCatching {
        val text = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_KNOWN, null)
            ?: return emptyList()
        json.decodeFromString(knownSerializer, text).map { InstalledExtension(it.info, it.status, waiting(it.info.id)) }
    }.getOrDefault(emptyList())

    private suspend fun remember(list: List<InstalledExtension>) {
        val text = json.encodeToString(knownSerializer, list.map { Known(it.info, it.status) })
        withContext(Dispatchers.IO) {
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_KNOWN, text).apply()
        }
    }
}
