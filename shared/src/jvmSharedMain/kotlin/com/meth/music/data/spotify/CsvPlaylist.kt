package com.meth.music.data.spotify

/**
 * METH: the songs in a playlist exported as CSV, by Exportify, TuneMyMusic, Soundiiz, Apple
 * Music or a spreadsheet: the title and artist columns found by their header, or, with no
 * header that names them, the first column as the title and the second as the artist.
 * Quoted fields (with commas and doubled quotes inside) are read as CSV writes them; a
 * semicolon or tab file is read the same way.
 */
object CsvPlaylist {
    private val TITLE = listOf("track name", "title", "song", "song name", "track", "name")
    private val ARTIST = listOf("artist name(s)", "artist name", "artists", "artist", "album artist")

    /** The file's songs, in order, without blank rows; at most [limit]. */
    fun parse(text: String, limit: Int = 5_000): List<SpotifyImportTrack> {
        val clean = text.removePrefix("﻿")
        val firstLine = clean.lineSequence().firstOrNull().orEmpty()
        val separator = listOf(',', ';', '\t').maxBy { sep -> firstLine.count { it == sep } }
        val rows = rows(clean, separator).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) return emptyList()
        val header = rows.first().map { it.trim().lowercase() }
        val titleAt = TITLE.firstNotNullOfOrNull { name -> header.indexOf(name).takeIf { it >= 0 } }
        val artistAt = ARTIST.firstNotNullOfOrNull { name -> header.indexOf(name).takeIf { it >= 0 } }
        val named = titleAt != null
        val t = titleAt ?: 0
        val a = artistAt ?: if (named) -1 else 1
        return rows.drop(if (named) 1 else 0).mapNotNull { row ->
            val title = row.getOrNull(t)?.trim().orEmpty()
            // Exportify joins several artists with commas inside the field: the first leads.
            val artist = row.getOrNull(a)?.trim().orEmpty().substringBefore(',').substringBefore(';').trim()
            title.takeIf { it.isNotEmpty() }?.let { SpotifyImportTrack(it, artist) }
        }.take(limit)
    }

    private fun rows(text: String, separator: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
                !quoted && c == separator -> { row += field.toString(); field.clear() }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row += field.toString(); field.clear(); rows += row; row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row += field.toString(); rows += row }
        return rows
    }
}
