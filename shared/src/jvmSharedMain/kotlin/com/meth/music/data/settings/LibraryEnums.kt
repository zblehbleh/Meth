package com.meth.music.data.settings

/**
 * Stable persisted ordering for a Library "Show all" grid — playlists or
 * albums. A card there only ever carries a title, so unlike `LocalMusicSort`
 * there is nothing date-based to offer.
 */
enum class LibrarySort {
    /** Whatever order the shelf itself arrived in — YouTube Music's own. */
    DEFAULT,
    TITLE_ASC,
    TITLE_DESC,
    /** METH: the ones opened most lately first (kept on the phone, so it works for every service). */
    RECENTLY_OPENED,
    /** METH: by who made it — owner, artist — then by title. */
    CREATOR,
    /** METH: the order set by hand with Edit order (kept on the phone). */
    CUSTOM,
}

/** Display mode for music lists: compact rows or grid cards. */
enum class LibraryViewType {
    LIST,
    GRID,
}
