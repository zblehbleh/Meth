package com.meth.music.extension

import android.content.Context
import com.meth.music.data.DebugLog as Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Kilex Music: asking extensions for content without ever making the app wait for them.
 *
 * - Every extension is asked at the same time, each with its own time limit; a slow or broken
 *   one just has nothing to show this time.
 * - The last Home, Library and opened playlists each one gave are kept on disk, so they show
 *   the moment they're wanted and fresh ones replace them when they come. A slow or failed
 *   answer never empties what was there.
 */
object ExtensionCalls {
    private const val TAG = "ExtensionCalls"
    private const val HOME_TIMEOUT_MS = 15_000L
    private const val LIBRARY_TIMEOUT_MS = 15_000L
    private const val PAGE_TIMEOUT_MS = 30_000L
    private const val SONG_TIMEOUT_MS = 8_000L
    private const val SEARCH_TIMEOUT_MS = 10_000L
    private const val SUGGEST_TIMEOUT_MS = 3_000L

    private val json = Json { ignoreUnknownKeys = true }
    private val rowsSerializer = ListSerializer(ExtRow.serializer())
    private val cardsSerializer = ListSerializer(ExtCard.serializer())

    /** Each connected Home extension's fresh rows, asked all at once. A failed one is left out. */
    suspend fun home(): Map<InstalledExtension, List<ExtRow>> =
        ask(ExtensionHost.serving(ExtensionFeature.HOME), HOME_TIMEOUT_MS) { it.service.home() }

    /** Each connected Library extension's cards, asked all at once. */
    suspend fun library(): Map<InstalledExtension, List<ExtCard>> =
        ask(ExtensionHost.serving(ExtensionFeature.LIBRARY), LIBRARY_TIMEOUT_MS) { it.service.library() }

    suspend fun page(extension: InstalledExtension, card: ExtCard, cursor: String? = null): ExtPage? =
        call(extension, PAGE_TIMEOUT_MS) { it.service.page(card, cursor) }

    suspend fun song(extension: InstalledExtension, id: String): ExtSong? =
        call(extension, SONG_TIMEOUT_MS) { it.service.song(id) }

    /** Each connected mood extension's moods and genres. */
    suspend fun moods(): Map<InstalledExtension, List<ExtMood>> =
        ask(ExtensionHost.serving(ExtensionFeature.MOODS), HOME_TIMEOUT_MS) { it.service.moods() }

    suspend fun mood(extension: InstalledExtension, id: String): List<ExtRow>? =
        call(extension, HOME_TIMEOUT_MS) { it.service.mood(id) }

    /** One search extension's answer to [query]; null when it fails or is too slow. */
    suspend fun searchOne(extension: InstalledExtension, query: String, kind: SearchKind?): ExtSearch? =
        call(extension, SEARCH_TIMEOUT_MS) { it.service.search(query, kind) }

    /** The first connected search extension's suggestions for a half-typed [query]. Kept short: typing never waits. */
    suspend fun suggestions(query: String): List<String> {
        val extension = ExtensionHost.serving(ExtensionFeature.SEARCH).firstOrNull() ?: return emptyList()
        return call(extension, SUGGEST_TIMEOUT_MS) { it.service.suggestions(query) }.orEmpty()
    }

    /** Each connected search extension's answer to [query]. */
    suspend fun search(query: String, kind: SearchKind?): Map<InstalledExtension, ExtSearch> =
        ask(ExtensionHost.serving(ExtensionFeature.SEARCH), SEARCH_TIMEOUT_MS) { it.service.search(query, kind) ?: ExtSearch() }

    // ---- Kilex: changing the account ----

    /** The first connected extension that can change the account. */
    fun editor(): InstalledExtension? = ExtensionHost.serving(ExtensionFeature.EDIT).firstOrNull()

    suspend fun like(extension: InstalledExtension, songIds: List<String>, liked: Boolean): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.like(songIds, liked) } == true

    suspend fun liked(extension: InstalledExtension, songIds: List<String>): List<Boolean> =
        call(extension, EDIT_TIMEOUT_MS) { it.service.liked(songIds) }.orEmpty()

    suspend fun save(extension: InstalledExtension, card: ExtCard, saved: Boolean): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.save(card, saved) } == true

    suspend fun addToPlaylist(extension: InstalledExtension, playlistId: String, songIds: List<String>): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.addToPlaylist(playlistId, songIds) } == true

    suspend fun removeFromPlaylist(extension: InstalledExtension, playlistId: String, songIds: List<String>): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.removeFromPlaylist(playlistId, songIds) } == true

    suspend fun renamePlaylist(extension: InstalledExtension, playlistId: String, name: String): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.renamePlaylist(playlistId, name) } == true

    suspend fun audioUrl(extension: InstalledExtension, songId: String): String? =
        call(extension, EDIT_TIMEOUT_MS) { it.service.audioUrl(songId) }

    suspend fun setPlaylistCover(extension: InstalledExtension, playlistId: String, jpegBase64: String): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.setPlaylistCover(playlistId, jpegBase64) } == true

    suspend fun createPlaylist(extension: InstalledExtension, name: String, songIds: List<String>): ExtCard? =
        call(extension, EDIT_TIMEOUT_MS) { it.service.createPlaylist(name, songIds) }

    suspend fun deletePlaylist(extension: InstalledExtension, playlistId: String): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.deletePlaylist(playlistId) } == true

    /** METH: an invitation link from [extension] (a shared playlist or a Blend); null when refused or slow. */
    suspend fun invite(extension: InstalledExtension, kind: com.meth.music.extension.InviteKind, name: String): String? =
        call(extension, EDIT_TIMEOUT_MS) { it.service.invite(kind, name) }

    /** Every liked song's id on [extension]; null when it didn't answer in time. */
    suspend fun likedSongIds(extension: InstalledExtension): List<String>? =
        call(extension, HOME_TIMEOUT_MS) { it.service.likedSongIds() }

    /** Songs like [songId] from the first extension with a radio; empty when none answers. */
    suspend fun radio(songId: String): List<com.meth.music.extension.ExtSong> {
        val extension = ExtensionHost.serving(ExtensionFeature.RADIO).firstOrNull() ?: return emptyList()
        return call(extension, HOME_TIMEOUT_MS) { it.service.radio(songId) }.orEmpty()
    }

    /** METH: songs that would fit one of the account's own playlists on [extension]; empty when it doesn't answer. */
    suspend fun playlistSuggestions(extension: InstalledExtension, playlistId: String, skipIds: List<String>, limit: Int): List<com.meth.music.extension.ExtSong> =
        call(extension, HOME_TIMEOUT_MS) { it.service.playlistSuggestions(playlistId, skipIds, limit) }.orEmpty()

    /** METH: the pictures of a shared playlist's people on [extension]; empty when it doesn't answer. */
    suspend fun playlistFaces(extension: InstalledExtension, playlistId: String): List<String> =
        call(extension, HOME_TIMEOUT_MS) { it.service.playlistFaces(playlistId) }.orEmpty()

    /** METH: the artist as [extension] shows it; null when unknown or slow. */
    suspend fun artist(extension: InstalledExtension, id: String): com.meth.music.extension.ExtArtist? =
        call(extension, PAGE_TIMEOUT_MS) { it.service.artist(id) }

    /** METH: each song's play count on [extension] (-1 unknown); empty when it doesn't answer. */
    suspend fun plays(extension: InstalledExtension, songIds: List<String>): List<Long> =
        call(extension, HOME_TIMEOUT_MS) { it.service.plays(songIds) }.orEmpty()

    /** METH: a person's profile on [extension] (null id: the account's own). */
    suspend fun profile(extension: InstalledExtension, userId: String?): com.meth.music.extension.ExtProfile? =
        call(extension, PAGE_TIMEOUT_MS) { it.service.profile(userId) }

    /** METH: a person's followers, or the people they follow. */
    suspend fun people(extension: InstalledExtension, userId: String, followers: Boolean): List<ExtCard> =
        call(extension, PAGE_TIMEOUT_MS) { it.service.people(userId, followers) }.orEmpty()

    suspend fun follow(extension: InstalledExtension, card: ExtCard, follow: Boolean): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.follow(card, follow) } == true

    suspend fun block(extension: InstalledExtension, userId: String, blocked: Boolean): Boolean =
        call(extension, EDIT_TIMEOUT_MS) { it.service.block(userId, blocked) } == true

    /** METH: the service's own radio for a song or an artist, as a playlist to open. */
    suspend fun radioCard(extension: InstalledExtension, kind: com.meth.music.extension.CardKind, id: String): ExtCard? =
        call(extension, HOME_TIMEOUT_MS) { it.service.radioCard(kind, id) }

    /** METH: the link [extension] shares for a card or a song. */
    suspend fun link(extension: InstalledExtension, kind: com.meth.music.extension.CardKind, id: String): String? =
        call(extension, SONG_TIMEOUT_MS) { it.service.link(kind, id) }

    /** METH: tells [extension] what plays now (null: nothing, or Send listens off). */
    suspend fun listen(extension: InstalledExtension, state: ListenState?) {
        call(extension, SONG_TIMEOUT_MS) { it.service.listen(state) }
    }

    suspend fun listenStatus(
        extension: InstalledExtension,
        timeoutMs: Long = SONG_TIMEOUT_MS,
    ): String? = call(extension, timeoutMs) { it.service.listenStatus() }

    /** METH: the first connected extension that exposes its account history, with its newest tracks. */
    suspend fun history(): Pair<InstalledExtension, List<ExtSong>>? {
        val extensions = ExtensionHost.serving(ExtensionFeature.LIBRARY).ifEmpty {
            ExtensionHost.extensions.value.filter { it.connected }
        }
        for (extension in extensions) {
            val songs = call(extension, LIBRARY_TIMEOUT_MS) { it.service.history() } ?: continue
            return extension to songs
        }
        return null
    }

    /** METH: the first connected extension's Friend Activity, or null when it has none. */
    suspend fun friendActivity(): Pair<InstalledExtension, List<com.meth.music.extension.ExtFriendActivity>>? {
        val extensions = ExtensionHost.serving(ExtensionFeature.LIBRARY).ifEmpty {
            ExtensionHost.extensions.value.filter { it.connected }
        }
        for (extension in extensions) {
            val friends = call(extension, LIBRARY_TIMEOUT_MS) { it.service.friendActivity() } ?: continue
            return extension to friends
        }
        return null
    }

    /**
     * METH: the service's locked audio of [songId] to play now ([ExtensionService.drmAudio]).
     * On a Free account Spotify may play an ad first (heard in full), so this may take as long.
     */
    suspend fun drmAudio(extension: InstalledExtension, songId: String): ExtAudio? =
        call(extension, com.meth.music.data.sources.ExtensionPlayback.HEARD_WAIT_MS) { it.service.drmAudio(songId) }

    /** METH: [songId]'s locked file to load ahead, nothing played ([ExtensionService.drmFile]). */
    suspend fun drmFile(extension: InstalledExtension, songId: String): ExtAudio? =
        call(extension, EDIT_TIMEOUT_MS) { it.service.drmFile(songId) }

    /** METH: gets [songId]'s locked audio ready ahead ([ExtensionService.drmPrepare]). */
    suspend fun drmPrepare(extension: InstalledExtension, songId: String) {
        call(extension, EDIT_TIMEOUT_MS) { it.service.drmPrepare(songId) }
    }

    /** METH: whether the listener's account on [extension]'s service is its paid tier. */
    suspend fun premium(extension: InstalledExtension): Boolean? =
        call(extension, SONG_TIMEOUT_MS) { it.service.premium() }

    /** METH: the Widevine licence for METH's player. */
    suspend fun drmLicence(extension: InstalledExtension, challenge: ByteArray): ByteArray? =
        call(extension, LICENCE_TIMEOUT_MS) { it.service.drmLicence(challenge) }

    suspend fun drmCertificate(extension: InstalledExtension): ByteArray? =
        call(extension, EDIT_TIMEOUT_MS) { it.service.drmCertificate() }

    private const val EDIT_TIMEOUT_MS = 20_000L

    /**
     * METH: a licence ask is not an edit. When the endpoint is refusing, the extension waits out its
     * own gate (up to 15 s) before the one POST it makes, so 20 s cut off asks that were about to
     * succeed — the field log's `took over 20 s; went on without it` and the cancelled ask that
     * followed. Matches the gate's cap with room for the request itself.
     */
    private const val LICENCE_TIMEOUT_MS = 30_000L

    private suspend fun <T> ask(
        extensions: List<InstalledExtension>,
        timeoutMs: Long,
        block: suspend (InstalledExtension) -> T,
    ): Map<InstalledExtension, T> = coroutineScope {
        extensions
            .map { extension -> async { extension to call(extension, timeoutMs, block) } }
            .awaitAll()
            .mapNotNull { (extension, value) -> value?.let { extension to it } }
            .toMap()
    }

    /**
     * Never on the main thread: an extension's code is the app's guest, not its UI. Run apart from
     * the caller, because an extension's network read can't be cancelled mid-way: inside the
     * caller, the time limit waited for it to finish anyway (a slow Spotify answer held Radio,
     * Explore and AutoPlay for minutes). Now the caller moves on when time is up, and the late
     * answer is dropped.
     */
    private suspend fun <T> call(extension: InstalledExtension, timeoutMs: Long, block: suspend (InstalledExtension) -> T): T? {
        val work = guestScope.async {
            runCatching { block(extension) }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) Log.w(TAG, "${extension.id}: ${it.message}") }
                .getOrNull()
        }
        return try {
            withTimeoutOrNull(timeoutMs) { work.await() }.also {
                if (it == null && !work.isCompleted) com.meth.music.data.TrackLog.w("Kilex", "${extension.name} took over ${timeoutMs / 1000} s; went on without it")
            }
        } finally {
            if (!work.isCompleted) work.cancel()
        }
    }

    private val guestScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    // ---- Kept on disk ----

    private fun safe(name: String) = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    private fun folder(context: Context, extensionId: String) = File(context.cacheDir, "extensions/" + safe(extensionId))
    private fun homeFile(context: Context, extensionId: String) = File(folder(context, extensionId), "home.json")
    private fun libraryFile(context: Context, extensionId: String) = File(folder(context, extensionId), "library.json")
    private fun pageFile(context: Context, extensionId: String, cardId: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(cardId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(folder(context, extensionId), "pages/$digest.json")
    }

    @OptIn(ExperimentalSerializationApi::class)
    private suspend fun <T> read(file: File, serializer: kotlinx.serialization.KSerializer<T>): T? = withContext(Dispatchers.IO) {
        runCatching { file.inputStream().buffered().use { json.decodeFromStream(serializer, it) } }.getOrNull()
    }

    @OptIn(ExperimentalSerializationApi::class)
    private suspend fun <T> write(file: File, serializer: kotlinx.serialization.KSerializer<T>, value: T) = withContext(Dispatchers.IO) {
        runCatching {
            val parent = requireNotNull(file.parentFile)
            parent.mkdirs()
            val next = File.createTempFile("extension-cache-", ".new", parent)
            try {
                next.outputStream().buffered().use { json.encodeToStream(serializer, value, it) }
                Files.move(next.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } finally {
                next.delete()
            }
        }
    }

    /** The rows [extensionId] gave last time, or empty. Read off the main thread. */
    suspend fun cachedHome(context: Context, extensionId: String): List<ExtRow> =
        read(homeFile(context, extensionId), rowsSerializer).orEmpty()

    suspend fun saveHome(context: Context, extensionId: String, rows: List<ExtRow>) =
        write(homeFile(context, extensionId), rowsSerializer, rows)

    /** The Library cards [extensionId] gave last time; null when it never gave any. */
    suspend fun cachedLibrary(context: Context, extensionId: String): List<ExtCard>? =
        read(libraryFile(context, extensionId), cardsSerializer)

    suspend fun saveLibrary(context: Context, extensionId: String, cards: List<ExtCard>) =
        write(libraryFile(context, extensionId), cardsSerializer, cards)

    /**
     * Each connected Library extension's cards: fresh when it answers in time, else what it gave
     * last time — so a slow answer never takes the listener's playlists out of the Library.
     */
    suspend fun libraryOrSaved(context: Context): Map<InstalledExtension, List<ExtCard>> {
        val fresh = library()
        return ExtensionHost.serving(ExtensionFeature.LIBRARY).mapNotNull { extension ->
            val cards = fresh[extension]?.also { saveLibrary(context, extension.id, it) }
                ?: cachedLibrary(context, extension.id)
            cards?.let { extension to it }
        }.toMap()
    }

    /** A playlist or album as it was when last opened: every song, in one page. */
    suspend fun cachedPage(context: Context, extensionId: String, cardId: String): ExtPage? =
        read(pageFile(context, extensionId, cardId), ExtPage.serializer())

    suspend fun savePage(context: Context, extensionId: String, cardId: String, page: ExtPage) =
        write(pageFile(context, extensionId, cardId), ExtPage.serializer(), page)

    /** Kilex: [cardId]'s saved copy dropped after a change there, so the next open reads it fresh. */
    suspend fun forgetPage(context: Context, extensionId: String, cardId: String) = withContext(Dispatchers.IO) {
        pageFile(context, extensionId, cardId).delete()
    }

    /** Everything kept for [extensionId]: it was removed. */
    suspend fun forgetHome(context: Context, extensionId: String) = withContext(Dispatchers.IO) {
        folder(context, extensionId).deleteRecursively()
        // Where Home was kept before it had a folder of its own.
        File(context.cacheDir, "extensions/" + safe(extensionId) + "-home.json").delete()
    }
}
