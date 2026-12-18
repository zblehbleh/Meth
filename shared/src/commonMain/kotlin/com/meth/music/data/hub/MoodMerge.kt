package com.meth.music.data.hub

import com.meth.music.data.model.HomeMood
import com.meth.music.data.model.Provider

/**
 * Kilex Music: one row of mood chips from every service on Home.
 *
 * A mood both services have ("Workout", or "Chill" and "Relax") is one chip that opens both
 * services' pages for it together. A mood only the extension has joins the end of the row —
 * a few of them, so the row stays moods, not a genre directory. With only the extension on Home,
 * its moods are the row.
 */
object MoodMerge {

    /** One extension mood, as the merge needs it. */
    data class ExtensionMood(val extensionId: String, val extensionName: String, val id: String, val title: String)

    /** Names the services give the same mood, said one way. */
    private val SAME_MOOD = mapOf(
        "relax" to "chill",
        "chillout" to "chill",
        "love" to "romance",
        "romantic" to "romance",
        "fitness" to "workout",
        "gym" to "workout",
        "mood" to "feelgood",
        "happy" to "feelgood",
        "goodvibes" to "feelgood",
        "concentration" to "focus",
        "study" to "focus",
        "sleepy" to "sleep",
        "travel" to "commute",
        "driving" to "commute",
        "energy" to "energize",
        "energise" to "energize",
        "hiphop" to "hiphop",
        "rap" to "hiphop",
        "rnb" to "rnb",
        "randb" to "rnb",
        "rb" to "rnb",
        "sad" to "sad",
        "heartbreak" to "sad",
    )

    /** How many moods only the extension has may join a row YouTube Music leads. */
    const val EXTRA_MAX = 8

    /** Lower case, letters and digits only, then the shared name: "Hip-Hop" and "hip hop" meet. */
    fun key(title: String): String {
        val plain = title.lowercase().filter { it.isLetterOrDigit() }
        return SAME_MOOD[plain] ?: plain
    }

    fun merge(youtube: List<HomeMood>, extension: List<ExtensionMood>, providers: List<Provider>): List<HomeMood> {
        val withYoutube = Provider.YOUTUBE_MUSIC in providers
        val withExtension = Provider.EXTENSION in providers
        val theirs = if (withExtension) extension else emptyList()
        if (!withYoutube) return theirs.distinctBy { key(it.title) }.map { it.asMood() }
        if (theirs.isEmpty()) return youtube
        val byKey = theirs.groupBy { key(it.title) }
        val used = mutableSetOf<String>()
        val joined = youtube.map { mood ->
            val match = byKey[key(mood.title)]?.firstOrNull() ?: return@map mood
            used += key(mood.title)
            mood.copy(extensionId = match.extensionId, extensionMoodId = match.id, extensionName = match.extensionName)
        }
        val extra = theirs.filter { key(it.title) !in used }.distinctBy { key(it.title) }.take(EXTRA_MAX).map { it.asMood() }
        return joined + extra
    }

    private fun ExtensionMood.asMood() = HomeMood(
        title = title,
        params = "",
        provider = Provider.EXTENSION,
        extensionId = extensionId,
        extensionMoodId = id,
        extensionName = extensionName,
    )
}
