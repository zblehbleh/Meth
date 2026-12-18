package com.meth.music.dj

import android.content.Context
import android.util.Log
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * METH: a Mix saved from New → Mix stays a mix, not a frozen playlist. YouTube Music lets no app
 * make one of its own server mixes, so the saved playlist keeps its recipe here (the picks and
 * the tune settings), and once a day the app builds it again from them — with the listener's
 * liked songs as they are now and YouTube Music's fresh radio — and swaps the playlist's songs
 * for the new ones. Same name, same place in the Library, new music: what a mix is.
 *
 * Cheap: at most once a day per mix, one rebuild and two playlist edits, run in the background
 * a while after the app opens; a mix whose playlist was deleted is forgotten.
 */
object LivingMixes {

    @Serializable
    private data class StoredSeed(
        val name: String,
        val image: String? = null,
        val isArtist: Boolean,
        val browseId: String? = null,
        val isLikes: Boolean = false,
    )

    @Serializable
    private data class Recipe(
        val playlistId: String,
        val title: String,
        val seeds: List<StoredSeed>,
        val variety: String,
        val discovery: String,
        val filters: List<String>,
        val updatedAt: Long,
    )

    @Serializable
    private data class StoredFile(val mixes: List<Recipe> = emptyList())

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var file: File

    fun init(context: Context) {
        file = File(context.filesDir, FILE_NAME)
    }

    private fun read(): List<Recipe> = runCatching {
        if (!this::file.isInitialized || !file.exists()) emptyList()
        else json.decodeFromString(StoredFile.serializer(), file.readText()).mixes
    }.getOrDefault(emptyList())

    @Synchronized
    private fun write(mixes: List<Recipe>) {
        if (!this::file.isInitialized) return
        ids = mixes.map { it.playlistId }.toSet()
        runCatching { file.writeText(json.encodeToString(StoredFile.serializer(), StoredFile(mixes))) }
    }

    /** Whether [playlistId] is a living mix (its page can say "Updates every day"). */
    fun isMix(playlistId: String): Boolean {
        val known = ids ?: read().map { it.playlistId }.toSet().also { if (this::file.isInitialized) ids = it }
        return playlistId.removePrefix("VL") in known
    }

    /** The mixes' ids, kept in memory once read (a Library draw asks for each card). */
    @Volatile private var ids: Set<String>? = null

    /** Keeps the recipe of the mix just saved as [playlistId]. */
    @Synchronized
    fun remember(playlistId: String, title: String, seeds: List<CustomMix.Seed>, settings: CustomMix.Settings) {
        val id = playlistId.removePrefix("VL")
        val recipe = Recipe(
            playlistId = id,
            title = title,
            seeds = seeds.map { StoredSeed(it.name, it.image, it.isArtist, it.browseId, it.isLikes) },
            variety = settings.variety.name,
            discovery = settings.discovery.name,
            filters = settings.filters.map { it.name },
            updatedAt = System.currentTimeMillis(),
        )
        write(read().filterNot { it.playlistId == id } + recipe)
    }

    /**
     * Builds again each mix last built more than a day ago and puts the new songs in its playlist.
     * [liked] is the listener's liked songs now (a Liked Songs pick uses them).
     */
    suspend fun refreshDue(liked: List<Song>) {
        val now = System.currentTimeMillis()
        val due = read().filter { now - it.updatedAt > DAY_MS }
        for (recipe in due) {
            runCatching { refresh(recipe, liked) }
                .onFailure { Log.w(TAG, "mix ${recipe.title} not refreshed: ${it.message}") }
        }
    }

    private suspend fun refresh(recipe: Recipe, liked: List<Song>) {
        val current = YtMusicRepository.allSongs("VL${recipe.playlistId}").getOrElse { error ->
            // Gone from the account (or emptied by the listener): forget it. Anything else (no
            // network) is tried again later.
            if (error.message?.contains("No tracks", ignoreCase = true) == true) {
                synchronized(this) { write(read().filterNot { it.playlistId == recipe.playlistId }) }
                return
            }
            throw error
        }
        val settings = CustomMix.Settings(
            variety = runCatching { CustomMix.Variety.valueOf(recipe.variety) }.getOrDefault(CustomMix.Variety.MEDIUM),
            discovery = runCatching { CustomMix.Discovery.valueOf(recipe.discovery) }.getOrDefault(CustomMix.Discovery.BLEND),
            filters = recipe.filters.mapNotNull { f -> runCatching { CustomMix.Filter.valueOf(f) }.getOrNull() }.toSet(),
        )
        val seeds = recipe.seeds.map { CustomMix.Seed(it.name, it.image, it.isArtist, it.browseId, it.isLikes) }
        val fresh = CustomMix.build(seeds, settings, liked).map { it.videoId }.filter { it.isNotBlank() }.distinct()
        // Never empty a mix because one build came back short.
        if (fresh.size < MIN_SONGS) return
        val old = current.mapNotNull { song -> song.setVideoId?.let { it to song.videoId } }
        YtMusicRepository.addToPlaylist(recipe.playlistId, fresh).getOrThrow()
        if (old.isNotEmpty()) YtMusicRepository.removeFromPlaylist(recipe.playlistId, old).getOrThrow()
        synchronized(this) {
            write(read().map { if (it.playlistId == recipe.playlistId) it.copy(updatedAt = System.currentTimeMillis()) else it })
        }
        Log.i(TAG, "mix ${recipe.title}: ${fresh.size} new songs")
    }

    private const val TAG = "MethMixes"
    private const val FILE_NAME = "living_mixes.json"
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val MIN_SONGS = 20
}
