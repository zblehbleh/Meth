package com.meth.music.data.model

/**
 * Kilex Music: where a song, row or page came from — the "source tag".
 *
 * Read by the badges (which source is this?) and by [com.meth.music.data.hub.MusicHub]
 * (where does an action on it go?). The app names no outside service: anything an installed
 * extension adds is [EXTENSION], and carries the extension's own name with it
 * ([ShelfItem.sourceName], [HomeShelf.sourceName]).
 */
enum class Provider {
    YOUTUBE_MUSIC,

    /** Added by an installed extension (see com.meth.music.extension). */
    EXTENSION,

    /** Files on the phone and playlists that never leave it. */
    DEVICE,
}

/**
 * What a service can do — the "checklist". A button or section is shown only when the
 * provider it would act on has the capability, so no screen needs `if (spotify)` checks.
 *
 * This says what the *service* offers. Whether Kilex has wired it yet is the hub's business.
 */
enum class Capability {
    LIKE,
    /** A dislike / "not interested" the service itself learns from. */
    DISLIKE,
    FOLLOW_ARTIST,
    EDIT_PLAYLISTS,
    RADIO,
    HOME_FEED,
    PODCASTS,
    /** Records what was played into the account's history. */
    HISTORY,
    BLEND,
    FRIEND_ACTIVITY,
    JAM,
    /** Play on, or take over from, the account's other devices. */
    CONNECT,
    CREDITS,
    /** Streams audio Kilex can play directly. */
    STREAM_AUDIO,
}

private val CAPABILITIES: Map<Provider, Set<Capability>> = mapOf(
    Provider.YOUTUBE_MUSIC to setOf(
        Capability.LIKE, Capability.DISLIKE, Capability.FOLLOW_ARTIST, Capability.EDIT_PLAYLISTS,
        Capability.RADIO, Capability.HOME_FEED, Capability.PODCASTS, Capability.HISTORY,
        Capability.STREAM_AUDIO,
    ),
    Provider.EXTENSION to setOf(
        Capability.LIKE, Capability.FOLLOW_ARTIST, Capability.EDIT_PLAYLISTS, Capability.RADIO,
        Capability.HOME_FEED, Capability.PODCASTS, Capability.HISTORY, Capability.BLEND,
        Capability.FRIEND_ACTIVITY, Capability.JAM, Capability.CONNECT, Capability.CREDITS,
    ),
    Provider.DEVICE to setOf(Capability.EDIT_PLAYLISTS, Capability.STREAM_AUDIO),
)

val Provider.capabilities: Set<Capability> get() = CAPABILITIES.getValue(this)

fun Provider.can(capability: Capability): Boolean = capability in capabilities

/** The other source (an extension ↔ YouTube Music); the phone has none. */
val Provider.other: Provider?
    get() = when (this) {
        Provider.EXTENSION -> Provider.YOUTUBE_MUSIC
        Provider.YOUTUBE_MUSIC -> Provider.EXTENSION
        Provider.DEVICE -> null
    }

/** Where this song came from: its [Song.origin] when set, otherwise read from its ids. */
val Song.provider: Provider
    get() = origin ?: when {
        localUri != null -> Provider.DEVICE
        isUnresolvedSpotify -> Provider.EXTENSION
        else -> Provider.YOUTUBE_MUSIC
    }

/**
 * The YouTube Music video this song plays as, or null when it has none: a Spotify row still
 * matching or unmatched, a phone file, or a track from an addon source.
 */
val Song.youtubeVideoId: String?
    get() = videoId.takeIf {
        it.isNotBlank() && !isUnresolvedSpotify && localUri == null && !it.startsWith("src:")
    }

/** The service ids this song has — one song identity, up to two services. */
fun Song.idOn(provider: Provider): String? = when (provider) {
    Provider.YOUTUBE_MUSIC -> youtubeVideoId
    Provider.EXTENSION -> externalId?.takeIf { it.isNotBlank() }
    Provider.DEVICE -> localUri
}

/** The services this library page holds anything from — the Library filter offers these. */
val LibraryPage.providers: Set<Provider>
    get() = shelves.flatMapTo(LinkedHashSet()) { shelf -> shelf.items.map { it.provider } }

/**
 * Only [provider]'s cards (null: everything). A row left with nothing is dropped, except the
 * Playlists row, which always stays for its "New playlist" tile.
 */
fun LibraryPage.only(provider: Provider?, keepTitle: String): LibraryPage {
    if (provider == null) return this
    return copy(
        shelves = shelves.mapNotNull { shelf ->
            val items = shelf.items.filter { it.provider == provider }
            when {
                items.isNotEmpty() -> shelf.copy(items = items)
                shelf.title == keepTitle -> shelf.copy(items = emptyList())
                else -> null
            }
        },
    )
}
