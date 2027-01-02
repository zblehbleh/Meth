package app.kilex.extension.spotify

import app.myspoti.api.FriendActivity
import app.myspoti.spotify.feedActivity
import app.myspoti.spotify.listeningFeed
import app.myspoti.spotify.lookupAvatars
import app.myspoti.spotify.lookupEntities
import app.myspoti.spotify.proto
import com.meth.music.data.TrackLog
import com.meth.music.extension.ExtFriendActivity
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * METH: the account's Friend Activity from either place Spotify keeps it. The desktop
 * client's buddylist first; when it is empty (it is for accounts whose friends only show in
 * the phone app), the mobile client's listening feed, whose uris are then looked up for
 * names and covers. Revera's order, so a buddylist that answers costs no more than before.
 */
internal object SpotifySocial {
    private val BUDDYLIST_HOSTS = listOf("spclient.wg.spotify.com", "guc-spclient.spotify.com")
    private const val LISTENING_FEED = "https://spclient.wg.spotify.com/listening-activity/v1/feed"

    suspend fun friendActivity(): List<ExtFriendActivity>? {
        var answered = false
        for (host in BUDDYLIST_HOSTS) {
            val root = SpotifyGql.getJson("https://$host/presence-view/v1/buddylist") ?: continue
            answered = true
            val rows = friendActivitiesOf(app.myspoti.spotify.buddyList(root))
            if (rows.isNotEmpty()) return rows
        }
        // The feed only when the buddylist is silent; asking both always would double the calls.
        val feed = listening() ?: return if (answered) emptyList() else null
        return friendActivitiesOf(feed)
    }

    private suspend fun listening(): List<FriendActivity>? {
        val body = SpotifyGql.postProto(LISTENING_FEED, proto { varint(1, 1) }) ?: return null
        val entries = runCatching { listeningFeed(body) }.getOrNull() ?: return null
        if (entries.isEmpty()) return emptyList()
        val (entities, avatars) = coroutineScope {
            val names = async { runCatching { lookupEntities(SpotifyGql, entries.flatMap { listOfNotNull(it.userUri, it.itemUri, it.contextUri) }) }.getOrDefault(emptyMap()) }
            // A picture is a nicety: rows show without them.
            val pictures = async { runCatching { lookupAvatars(SpotifyGql, entries.map { it.userUri }) }.getOrDefault(emptyMap()) }
            names.await() to pictures.await()
        }
        return feedActivity(entries, entities, avatars)
    }
}

/** One row per person, as METH's own feed model, skips anyone with nothing to show. */
internal fun friendActivitiesOf(activities: List<FriendActivity>): List<ExtFriendActivity> =
    activities.map { activity ->
        val uri = activity.track?.uri.orEmpty()
        ExtFriendActivity(
            userId = activity.user.uri,
            userName = activity.user.name,
            userImageUrl = activity.user.imageUrl,
            trackId = uri.takeIf { it.startsWith("spotify:track:") }?.removePrefix("spotify:track:")
                ?: uri.takeIf { it.isNotBlank() },
            trackTitle = activity.track?.name.orEmpty(),
            artist = activity.track?.artists.orEmpty().joinToString(", ") { it.name },
            trackImageUrl = activity.trackImageUrl,
            contextName = activity.contextName,
            timestampMs = activity.timestampMs,
            nowPlaying = activity.playing == true,
        )
    }.filter { it.userName.isNotBlank() && it.trackTitle.isNotBlank() }
