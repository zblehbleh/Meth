package com.meth.music.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.meth.music.data.canvas.CanvasArtwork
import com.meth.music.data.settings.LibrarySort
import kotlinx.coroutines.flow.StateFlow

/**
 * What the shared pages — Home, Explore, Library, Search and the rows they are
 * built from — need from the app around them: a handful of the user's settings
 * and which tracks are on disk. The phone answers from `AppSettings` and
 * `Downloads`, the desktop from its own stores; the pages read the same values
 * either way. Installed once at start, beside [com.meth.music.ui.player.PlayerPlatform].
 */
interface AppUiHost {
    /** A swipe on a track row plays it next rather than adding it to the end of the queue. */
    val swipeToPlayNext: StateFlow<Boolean>

    /** Playlist browse ids pinned to the front of the Library's Playlists shelf, in pin order. */
    val pinnedPlaylists: StateFlow<List<String>>

    /** How a Library "Show all" grid is ordered. */
    val librarySort: StateFlow<LibrarySort>

    /** METH: when each Library entry (by browse id) was last opened, for the "Recently opened" sort. */
    val libraryOpened: StateFlow<Map<String, Long>> get() = NO_OPENS

    /** METH: [browseId] was opened from the Library just now. */
    fun noteLibraryOpened(browseId: String) {}

    /** METH: the Library's hand-set order (browse ids), from Edit order. */
    val libraryOrder: StateFlow<List<String>> get() = NO_ORDER

    fun setLibraryOrder(browseIds: List<String>) {}

    /** METH: the ids of releases downloaded whole (their browse ids), for the Library's download mark. */
    @Composable
    fun downloadedCollectionIds(): Set<String> = emptySet()

    /** METH: the release a downloaded-copy card stands for (its original browse id), or null. */
    fun downloadedRecordOf(browseId: String): String? = null

    /**
     * METH: the root tabs' titles (and Home's logo) sit in the top bar, level with the
     * profile picture, instead of as a large heading in the page.
     */
    val titlesInTopBar: Boolean get() = false

    /**
     * METH: the surface of a small control (a chip, the service switch) in the look the listener
     * chose: light Liquid Glass while that is on, else the plain [fallback] fill.
     */
    @androidx.compose.runtime.Composable
    fun controlSurface(shape: androidx.compose.foundation.shape.CornerBasedShape, fallback: androidx.compose.ui.graphics.Color): androidx.compose.ui.Modifier =
        androidx.compose.ui.Modifier.clip(shape).background(fallback, shape)

    /** METH: the Don't-play artists; a song by one is greyed out in lists, like Not interested. */
    val blockedArtists: StateFlow<Set<String>> get() = NO_HIDDEN
    fun byBlockedArtist(song: com.meth.music.data.model.Song): Boolean = false

    /** METH: the Don't-play songs (Don't play this song); greyed out in lists the same way. */
    val blockedSongs: StateFlow<Set<String>> get() = NO_HIDDEN
    fun isBlockedSong(song: com.meth.music.data.model.Song): Boolean = false

    /** METH: Explore's Customise: its sections' order and the ones turned off, by title. */
    val exploreOrder: StateFlow<List<String>> get() = NO_ORDER
    fun setExploreOrder(titles: List<String>) {}
    val exploreHidden: StateFlow<Set<String>> get() = NO_HIDDEN
    fun setExploreHidden(titles: Set<String>) {}

    /** METH (Customise Library): the chip the Library opens on (a LibraryKind name, "" = All). */
    val libraryStartKind: StateFlow<String> get() = NO_TEXT

    /** METH (Customise Library): the service it opens on: "both", "youtube" or "spotify". */
    val libraryStartSource: StateFlow<String> get() = NO_TEXT

    /** METH (Customise Library): what the main list leaves out ("artists"). */
    val libraryHidden: StateFlow<Set<String>> get() = NO_HIDDEN

    /** METH: the Library shows a grid (true) or a list; kept across tabs and restarts. */
    val libraryGrid: StateFlow<Boolean>? get() = null

    /** METH: Home items removed with Remove from Home, by browse id. */
    val homeHidden: StateFlow<Set<String>> get() = NO_HIDDEN
    fun setHomeHidden(ids: Set<String>) = Unit
    fun setLibraryGrid(grid: Boolean) = Unit

    /** METH: every downloaded song, for the Library's Downloads → Songs chip. */
    suspend fun downloadedSongs(): List<com.meth.music.data.model.Song> = emptyList()

    /** Video ids of the tracks already downloaded, for the mark on their rows. */
    @Composable
    fun downloadedIds(): Set<String>

    /**
     * A release's motion cover, for Home's Top Picks — the same lookup the
     * album page makes. Null is the normal answer, and the only one where the
     * user has animated artwork off or the platform has no lookup.
     */
    suspend fun releaseMotion(album: String, artist: String): CanvasArtwork? = null

    /**
     * Apple Music's looping clip of the YouTube artist [browseId], billed as
     * [artistName], for Home's Top Picks. Null as for [releaseMotion].
     */
    suspend fun artistMotion(browseId: String, artistName: String): CanvasArtwork? = null
}

private val NO_OPENS: StateFlow<Map<String, Long>> = kotlinx.coroutines.flow.MutableStateFlow(emptyMap())
private val NO_ORDER: StateFlow<List<String>> = kotlinx.coroutines.flow.MutableStateFlow(emptyList())
private val NO_HIDDEN: StateFlow<Set<String>> = kotlinx.coroutines.flow.MutableStateFlow(emptySet())
private val NO_TEXT: StateFlow<String> = kotlinx.coroutines.flow.MutableStateFlow("")

object AppUi {
    @Volatile
    private var installed: AppUiHost? = null

    fun install(host: AppUiHost) {
        installed = host
    }

    val host: AppUiHost
        get() = checkNotNull(installed) { "AppUi.install was not called" }
}

/**
 * Whether the feeds answer a pull at the top with a refresh.
 *
 * On a phone that is a drag with a finger. A window has no such gesture — only
 * the mouse wheel, which scrolling up past the top of a page would turn into a
 * refresh nobody asked for — so the desktop switches it off.
 */
val LocalPullToRefreshEnabled = staticCompositionLocalOf { true }
