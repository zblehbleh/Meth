package com.meth.music.data.settings

import com.meth.music.data.model.Provider

/** Kilex: which Home the listener sees. */
enum class HomeSource { EXTENSIONS, YOUTUBE_MUSIC, BOTH }

/** Kilex: who picks songs when the queue runs out. */
enum class UpNextSource { EXTENSION, YOUTUBE_MUSIC, MAIN_ACCOUNT }

/** Kilex: one service, the other, or both. */
enum class ServiceChoice { YOUTUBE_MUSIC, EXTENSION, BOTH }

/** Kilex: the tab Search opens on. */
enum class SearchStart { YOUTUBE_MUSIC, EXTENSION, LIBRARY }

/** Kilex: where the sound comes from first. The other is the fallback. */
enum class PlayFrom { YOUTUBE, EXTENSION }

/** METH: which service's artist page opens: the one the song came from, or always one service. */
enum class ArtistPages { FOLLOW_SONG, YOUTUBE_MUSIC, EXTENSION }

/**
 * Kilex: Settings → Sources, as one value. Read by [com.meth.music.data.hub.MusicHub];
 * stored by the app's settings.
 */
data class SourceSettings(
    /** Where likes and follows go; which artist page opens first. */
    val mainAccount: Provider = Provider.EXTENSION,
    val home: HomeSource = HomeSource.BOTH,
    val upNext: UpNextSource = UpNextSource.YOUTUBE_MUSIC,
    /** Kilex: where a heart goes. A song the extension can't find is liked on YouTube Music instead. */
    val likesTo: ServiceChoice = ServiceChoice.YOUTUBE_MUSIC,
    /** Kilex: the tab Search opens on. */
    val searchStart: SearchStart = SearchStart.YOUTUBE_MUSIC,
    /** Kilex: whether Explore and Radio open on the extension's side. */
    val browseOnExtension: Boolean = false,
    /** BitChord's YouTube player first by default; the extension only when YouTube can't. */
    val playFrom: PlayFrom = PlayFrom.YOUTUBE,
    /**
     * METH: a Spotify song plays Spotify's own audio (true), or is matched to its YouTube Music
     * copy first (false), as METH did before 0.0.3.
     */
    val spotifySongsDirect: Boolean = true,
    /** Let the extension's history and recommendations learn from what is played. */
    val sendListens: Boolean = true,
    /** METH: Settings → Sources → "Artist pages open on". Default: where the song came from. */
    val artistPages: ArtistPages = ArtistPages.FOLLOW_SONG,
)
