package app.kilex.extension.spotify

import app.myspoti.spotify.gql.GqlOps
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every Spotify query the Myspoti readers send has its persisted hash in the bundled table. */
class SpotifyGqlOpsTest {
    private val used = listOf(
        "SetItemsStateInWhatsNewFeed", "browseAll", "browsePage", "fetchEntitiesForRecentlyPlayed",
        "getAlbum", "getTrack", "home", "lookupEntityImages", "queryArtistAppearsOn",
        "queryArtistDiscographyAll", "queryArtistOverview", "queryArtistRelated", "queryWhatsNewFeed",
        "recentSearches", "recents", "removeRecentSearches", "searchAlbums", "searchArtists",
        "searchAudiobooks", "searchFullEpisodes", "searchGenres", "searchPlaylists", "searchPodcasts",
        "searchSuggestions", "searchTracks", "searchUsers", "similarAlbumsBasedOnThisTrack",
    )

    @Test
    fun everyOperationInUseHasAHash() {
        val ops = GqlOps.bundled()
        val missing = used.filterNot { it in ops.names }
        assertTrue(missing.isEmpty(), "no hash for $missing")
        used.forEach { assertTrue(ops.hash(it).length == 64, "$it hash is not a sha256") }
    }
}
