package com.meth.music.data.scrobbling

/**
 * Returns the first credited artist for services that do not handle joint
 * artist credits well. The original value is preserved when no separator is
 * present so names such as "AC/DC" remain intact.
 */
internal fun String.primaryArtist(): String =
    split(PRIMARY_ARTIST_SEPARATOR, limit = 2).first().trim().ifBlank { this }

// A comma before "The ..." belongs to the artist's own name (Tyler, The Creator).
private val PRIMARY_ARTIST_SEPARATOR = Regex(
    """\s*,(?!\s*the\b)\s*|\s+&\s+|\s+＆\s+""",
    RegexOption.IGNORE_CASE,
)
