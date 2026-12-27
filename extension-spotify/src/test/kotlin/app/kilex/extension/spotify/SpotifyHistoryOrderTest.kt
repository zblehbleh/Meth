package app.kilex.extension.spotify

import app.myspoti.api.MediaKind
import app.myspoti.api.RecentEntry
import app.myspoti.api.RecentItem
import kotlin.test.Test
import kotlin.test.assertEquals

class SpotifyHistoryOrderTest {
    private fun track(id: String, title: String) = RecentItem(
        uri = "spotify:track:$id",
        kind = MediaKind.TRACK,
        title = title,
        subtitle = "Artist",
        images = emptyList(),
        durationMs = 180_000,
    )

    private fun context(id: String) = RecentItem(
        uri = "spotify:playlist:$id",
        kind = MediaKind.PLAYLIST,
        title = "Playlist $id",
        subtitle = null,
        images = emptyList(),
    )

    @Test
    fun keepsServerPlayOrderInsteadOfGroupingByContext() {
        val entries = listOf(
            RecentEntry(context("c1"), childrenGroup = "1"),
            RecentEntry(track("a", "First"), group = "1"),
            RecentEntry(context("c2"), childrenGroup = "2"),
            RecentEntry(track("b", "Second"), group = "2"),
            RecentEntry(context("c1"), childrenGroup = "3"),
            RecentEntry(track("c", "Third"), group = "3"),
            RecentEntry(track("saved", "Saved"), saved = true),
        )
        val songs = historySongsFromEntries(entries)
        assertEquals(listOf("First", "Second", "Third"), songs.map { it.title })
        assertEquals(listOf("a", "b", "c"), songs.map { it.id })
    }
}
