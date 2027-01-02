package com.meth.music.data.settings

/**
 * Stream bitrate ceiling on the YouTube fallback path — MEDIUM, HIGH and
 * LOSSLESS all mean "whatever the best available Opus format is" there; what
 * actually tells them apart is which other sources are allowed to answer
 * *before* YouTube gets asked. That part is [permits], and the rungs read:
 *
 * - [LOSSLESS] — the user's own addons asked first.
 * - [HIGH] — the addons skipped; YouTube's best.
 * - [MEDIUM] and [LOW] — both skipped; YouTube's own Opus ladder is all there
 *   is, capped at [maxKbps].
 *
 * [hourly] is what the ceiling costs in data over an hour of listening, which
 * is the only part of this a user actually cares about on a metered plan.
 */
enum class AudioQuality(
    val maxKbps: Int,
    val label: String,
    val detail: String,
    val hourly: String,
) {
    LOW(64, "Low", "~64 kbps · smallest download", "29 MB/hr"),
    MEDIUM(Int.MAX_VALUE, "Medium", "Best available · ~171 kbps Opus", "77 MB/hr"),
    HIGH(Int.MAX_VALUE, "High", "Best YouTube Music quality", "144 MB/hr"),
    LOSSLESS(Int.MAX_VALUE, "Lossless", "Your addons first, bit-exact where available", "300+ MB/hr"),
    ;
}

/** What the phone's main player stands on, below the artwork. */
enum class PlayerTheme {
    /** The artwork's own colours hung off its bottom edge, as a mesh. */
    DEFAULT,

    /** v1.5's four quantised blobs, drifting behind the whole screen. */
    LEGACY,

    /** The cover blurred across the whole screen, as the lyrics and queue are. */
    SIMPLE,

    /** METH: an iPod Classic, after Classipod — LCD screen over a click wheel. */
    IPOD,
}

/** The surface that was last open inside the expanded player. */
enum class LastPlayerScreen {
    MAIN,
    LYRICS,
    QUEUE,
}

/** METH: iPod body colour choices for the iPod player theme. */
enum class IpodColor(val key: String) {
    GRAPHITE("graphite"),
    SILVER("silver"),
    BLACK("black"),
    PURPLE("purple"),
    GOLD("gold"),
    PRODUCT_RED("red"),
    ;

    companion object {
        fun of(key: String?): IpodColor = entries.firstOrNull { it.key == key } ?: GRAPHITE
    }
}

/**
 * METH: a sticker placed on the iPod player: a picture plus where its centre
 * sits as a fraction of the player screen, and how big it is as a fraction of
 * the screen's shorter side. Stored in the app's own files; [path] is null
 * when there is no sticker.
 */
data class IpodSticker(
    val path: String? = null,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 0.3f,
)
