package app.myspoti.spotify.gql

import kotlinx.serialization.json.Json
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith

class GqlErrorsTest {
    private fun json(s: String) = Json.parseToJsonElement(s)

    @Test fun `writes are told from reads`() {
        assertTrue(isMutation("addToPlaylist"))
        assertTrue(isMutation("unfollowUsers"))
        assertTrue(isMutation("removeRecentSearches"))
        assertTrue(isMutation("SetItemsStateInWhatsNewFeed"))
        assertFalse(isMutation("fetchPlaylist"))
        assertFalse(isMutation("searchTracks"))
        assertFalse(isMutation("address"))
    }

    @Test fun `a refused write with partial data fails`() {
        assertFailsWith<GqlException> {
            checkErrors("addToPlaylist", json("""{"data":{"addToPlaylist":null},"errors":[{"message":"Forbidden"}]}"""))
        }
        assertFailsWith<GqlException> { checkErrors("addToPlaylist", json("""{"data":null}""")) }
    }

    @Test fun `a done write passes`() = run {
        checkErrors("addToPlaylist", json("""{"data":{"addToPlaylist":{"__typename":"AddToPlaylistResponse"}}}"""))
    }

    @Test fun `a read keeps partial data`() {
        run { checkErrors("home", json("""{"data":{"home":{}},"errors":[{"message":"one shelf failed"}]}""")) }
        assertFailsWith<GqlException> { checkErrors("home", json("""{"data":null,"errors":[{"message":"boom"}]}""")) }
    }
}
