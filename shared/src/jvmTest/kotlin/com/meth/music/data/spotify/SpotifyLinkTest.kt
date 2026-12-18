package com.meth.music.data.spotify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpotifyLinkTest {

    @Test
    fun `reads playlist album and track links`() {
        assertEquals(
            SpotifyLink.Parsed(SpotifyLink.Kind.PLAYLIST, "37i9dQZF1DXcBWIGoYBM5M"),
            SpotifyLink.parse("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc123"),
        )
        assertEquals(
            SpotifyLink.Parsed(SpotifyLink.Kind.ALBUM, "4yP0hdKOZPNshxUOjY0cZj"),
            SpotifyLink.parse("open.spotify.com/intl-de/album/4yP0hdKOZPNshxUOjY0cZj"),
        )
        assertEquals(
            SpotifyLink.Parsed(SpotifyLink.Kind.TRACK, "0VjIjW4GlUZAMYd2vXMi3b"),
            SpotifyLink.parse("Listen to this: https://open.spotify.com/track/0VjIjW4GlUZAMYd2vXMi3b"),
        )
        assertEquals(
            SpotifyLink.Parsed(SpotifyLink.Kind.PLAYLIST, "37i9dQZF1DXcBWIGoYBM5M"),
            SpotifyLink.parse("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"),
        )
    }

    @Test
    fun `ordinary searches are not links`() {
        assertNull(SpotifyLink.parse("blinding lights"))
        assertNull(SpotifyLink.parse("spotify playlist"))
        assertNull(SpotifyLink.parse("https://music.youtube.com/watch?v=abc"))
    }
}
