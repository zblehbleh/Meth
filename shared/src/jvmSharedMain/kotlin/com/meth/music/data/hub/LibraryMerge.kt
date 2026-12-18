package com.meth.music.data.hub

import com.meth.music.data.YtMusicRepository
import com.meth.music.data.model.HomeShelf
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtRef
import com.meth.music.data.model.LibraryPage
import com.meth.music.data.model.Provider
import com.meth.music.data.model.ShelfItem

/**
 * Kilex Music: one library from YouTube Music and the installed extensions.
 *
 * The YouTube Music library stays exactly as BitChord builds it; the extensions' playlists and
 * albums join its Playlists row as ordinary cards (see
 * [com.meth.music.extension.ExtensionContent]), so BitChord's own Library draws them. The
 * main account's go first.
 */
object LibraryMerge {

    /**
     * Both as one page, or null when neither has anything. [youtube] null: not signed in to
     * YouTube Music, or its library failed; [extensionCards] empty: no extension has any.
     */
    fun merge(youtube: LibraryPage?, extensionCards: List<ShelfItem>, mainAccount: Provider): LibraryPage? {
        if (extensionCards.isEmpty()) return youtube?.takeUnless { it.isEmpty }
        val base = youtube ?: LibraryPage(likedSongs = emptyList(), librarySongs = emptyList(), shelves = emptyList())
        // METH: each card joins the shelf of its kind (albums with albums, artists with
        // artists), so the Library's chips work for the extension as they do for YouTube Music.
        val byShelf = extensionCards.groupBy { card ->
            when (ExtRef.parse(card.browseId)?.kind) {
                CardKind.ALBUM -> ALBUMS
                CardKind.ARTIST -> ARTISTS
                CardKind.SHOW -> PODCASTS
                else -> YtMusicRepository.PLAYLISTS_SHELF
            }
        }
        val shelves = base.shelves.toMutableList()
        for (title in listOf(YtMusicRepository.PLAYLISTS_SHELF, ALBUMS, ARTISTS, PODCASTS)) {
            val cards = byShelf[title].orEmpty()
            if (cards.isEmpty()) continue
            val at = shelves.indexOfFirst { it.title == title }
            if (at < 0) {
                // A new shelf goes where YouTube Music would have it: playlists first.
                val place = if (title == YtMusicRepository.PLAYLISTS_SHELF) 0 else shelves.size
                shelves.add(place, HomeShelf(title = title, items = cards))
            } else {
                val own = shelves[at]
                shelves[at] = own.copy(items = if (mainAccount == Provider.EXTENSION) cards + own.items else own.items + cards)
            }
        }
        return base.copy(shelves = shelves)
    }

    private const val ALBUMS = "Albums"
    private const val ARTISTS = "Artists"
    private const val PODCASTS = "Podcasts"
}
