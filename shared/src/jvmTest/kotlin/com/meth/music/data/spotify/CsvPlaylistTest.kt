package com.meth.music.data.spotify

import kotlin.test.Test
import kotlin.test.assertEquals

class CsvPlaylistTest {
    @Test
    fun exportifyHeaderAndQuotedFields() {
        val csv = "﻿Track URI,Track Name,Artist Name(s),Album Name\r\n" +
            "spotify:track:1,\"Hello, Again\",\"Diamond Platnumz,Koffi\",X\r\n" +
            "spotify:track:2,\"Say \"\"Yes\"\"\",Zuchu,Y\r\n"
        assertEquals(
            listOf(SpotifyImportTrack("Hello, Again", "Diamond Platnumz"), SpotifyImportTrack("Say \"Yes\"", "Zuchu")),
            CsvPlaylist.parse(csv),
        )
    }

    @Test
    fun noHeaderMeansTitleThenArtist() {
        assertEquals(
            listOf(SpotifyImportTrack("Mbagala", "Diamond Platnumz"), SpotifyImportTrack("Sukari", "")),
            CsvPlaylist.parse("Mbagala;Diamond Platnumz\n\nSukari\n"),
        )
    }

    @Test
    fun appleStyleHeader() {
        assertEquals(listOf(SpotifyImportTrack("Unavailable", "Davido")), CsvPlaylist.parse("Title\tArtist\tAlbum\nUnavailable\tDavido\tTimeless"))
    }
}
