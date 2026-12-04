package com.meth.music.ui

import com.meth.music.ui.components.lightweightLiquidGlass
import com.meth.music.playback.byBlockedArtist as isByBlockedArtist
import com.meth.music.playback.isBlockedSong as isBlockedSongHere
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.data.AppleCatalogue
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.canvas.AppleArtistArtRepository
import com.meth.music.data.canvas.CanvasArtwork
import com.meth.music.data.canvas.CanvasRepository
import com.meth.music.data.settings.AppSettings
import com.meth.music.download.Downloads

/** The shared pages' settings and downloads, answered from the phone's own stores. */
object AndroidAppUiHost : AppUiHost {
    override val swipeToPlayNext = AppSettings.swipeToPlayNext
    override val pinnedPlaylists = AppSettings.pinnedPlaylists
    override val librarySort = AppSettings.librarySort
    override val libraryOpened = AppSettings.libraryOpened
    override fun noteLibraryOpened(browseId: String) = AppSettings.noteLibraryOpened(browseId)
    override val libraryOrder = AppSettings.libraryOrder
    override fun setLibraryOrder(browseIds: List<String>) = AppSettings.setLibraryOrder(browseIds)

    @Composable
    override fun downloadedCollectionIds(): Set<String> {
        val records by Downloads.collections.collectAsStateWithLifecycle()
        return records.keys
    }

    override fun downloadedRecordOf(browseId: String): String? = Downloads.recordIdOf(browseId)

    override val titlesInTopBar: Boolean get() = true

    @androidx.compose.runtime.Composable
    override fun controlSurface(shape: androidx.compose.foundation.shape.CornerBasedShape, fallback: androidx.compose.ui.graphics.Color): androidx.compose.ui.Modifier =
        androidx.compose.ui.Modifier.lightweightLiquidGlass(shape, fallback)
    override val blockedArtists = AppSettings.blockedArtists
    override fun byBlockedArtist(song: com.meth.music.data.model.Song) = song.isByBlockedArtist()
    override val blockedSongs = AppSettings.blockedSongs
    override fun isBlockedSong(song: com.meth.music.data.model.Song) = song.isBlockedSongHere()
    override val exploreOrder = AppSettings.exploreOrder
    override fun setExploreOrder(titles: List<String>) = AppSettings.setExploreOrder(titles)
    override val exploreHidden = AppSettings.exploreHidden
    override val libraryStartKind = AppSettings.libraryStartKind
    override val libraryStartSource = AppSettings.libraryStartSource
    override val libraryHidden = AppSettings.libraryHidden
    override val libraryGrid = AppSettings.libraryGrid
    override fun setLibraryGrid(grid: Boolean) = AppSettings.setLibraryGrid(grid)
    override val homeHidden = AppSettings.homeHiddenItems
    override fun setHomeHidden(ids: Set<String>) = AppSettings.setHomeHiddenItems(ids)
    override fun setExploreHidden(titles: Set<String>) = AppSettings.setExploreHidden(titles)

    /** Set by the application before [AppUi.install]. */
    lateinit var context: android.content.Context

    override suspend fun downloadedSongs(): List<com.meth.music.data.model.Song> =
        runCatching { Downloads.getDownloadedSongs(context) }.getOrDefault(emptyList())

    @Composable
    override fun downloadedIds(): Set<String> {
        val saved by Downloads.saved.collectAsStateWithLifecycle()
        return saved.keys
    }

    override suspend fun releaseMotion(album: String, artist: String): CanvasArtwork? {
        if (!AppSettings.animatedCanvas.value || album.isBlank() || artist.isBlank()) return null
        return CanvasRepository.canvasForAlbum(album, artist)
    }

    /**
     * The clip the artist page plays, off the same proven Apple lookup — so
     * opening the artist from the card costs nothing more, and a card never
     * moves with somebody else's face. The YouTube page it is proved against is
     * fetched only when that lookup hasn't settled already.
     */
    override suspend fun artistMotion(browseId: String, artistName: String): CanvasArtwork? {
        if (!AppSettings.animatedCanvas.value) return null
        val art = AppleArtistArtRepository.artFor(browseId, artistName) {
            YtMusicRepository.artistLanding(browseId).getOrNull()?.let(AppleCatalogue::titlesOf).orEmpty()
        }
        return art?.videoUrl?.let { CanvasArtwork(url = it) }
    }
}
