package com.meth.music.extension

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.meth.music.data.DebugLog as Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * Kilex Music: the extension's liked songs (Spotify's Liked Songs), kept on the phone so a heart
 * is right at once, and every like sent the way Melo sends it:
 *
 * - the heart changes first; the request goes after;
 * - one request per song at a time, and only the newest tap counts (tap, tap, tap sends once);
 * - the extension refuses → the heart goes back;
 * - no connection → the like is kept on the phone and sent when the connection comes back.
 *
 * Holds the extension's own song ids; nothing here names a service.
 */
object ExtensionLikes {
    private const val TAG = "ExtensionLikes"
    private const val PREFS = "kilex_extension_likes"
    private const val KEY_LIKED = "liked"
    private const val KEY_PENDING = "pending"

    enum class Outcome { TOOK, KEPT_FOR_LATER, REFUSED }

    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _liked = MutableStateFlow<Set<String>>(emptySet())

    /** Every liked song's id on the extension's side, with this phone's changes not yet sent on top. */
    val liked: StateFlow<Set<String>> = _liked.asStateFlow()

    /** Song id → the newest wish (liked or not) not yet taken by the extension. */
    private val pending = LinkedHashMap<String, Boolean>()
    private val locks = HashMap<String, Mutex>()

    fun init(context: Context) {
        app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _liked.value = prefs.getStringSet(KEY_LIKED, emptySet()).orEmpty().toSet()
        runCatching {
            val saved = JSONObject(prefs.getString(KEY_PENDING, "{}") ?: "{}")
            synchronized(pending) { saved.keys().forEach { pending[it] = saved.getBoolean(it) } }
        }
        val connectivity = app.getSystemService(ConnectivityManager::class.java)
        runCatching {
            connectivity?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { sendKept() }
            })
        }
        // What was kept from last time goes once the extension has loaded.
        scope.launch {
            ExtensionHost.extensions.first { list -> list.any { ExtensionFeature.EDIT in it.info.features } }
            sendKept()
        }
    }

    fun isLiked(id: String): Boolean = id in _liked.value

    /**
     * Asks the extension for its whole liked list (ids only, cheap) and keeps it; this phone's
     * unsent changes stay on top of it.
     */
    suspend fun refresh() {
        val editor = ExtensionCalls.editor() ?: return
        val fresh = ExtensionCalls.likedSongIds(editor) ?: return
        val unsent = synchronized(pending) { pending.toMap() }
        val merged = fresh.toMutableSet()
        unsent.forEach { (id, liked) -> if (liked) merged += id else merged -= id }
        _liked.value = merged
        saveLiked()
    }

    /** [id] liked or un-liked: on screen at once, then sent. Returns once the extension answered. */
    suspend fun set(id: String, liked: Boolean): Outcome {
        val before = isLiked(id)
        apply(id, liked)
        synchronized(pending) { pending[id] = liked }
        savePending()
        return send(id, before)
    }

    private suspend fun send(id: String, before: Boolean): Outcome {
        val lock = synchronized(locks) { locks.getOrPut(id) { Mutex() } }
        return lock.withLock {
            while (true) {
                val wanted = synchronized(pending) { pending[id] } ?: return@withLock Outcome.TOOK
                val editor = ExtensionCalls.editor()
                val took = editor != null && ExtensionCalls.like(editor, listOf(id), wanted)
                if (took) {
                    // A newer tap came while this one was out: send that one too.
                    val newest = synchronized(pending) { pending[id].also { if (it == wanted) pending.remove(id) } }
                    savePending()
                    if (newest == wanted) return@withLock Outcome.TOOK
                    continue
                }
                if (!online()) {
                    Log.w(TAG, "offline: like of $id kept for later")
                    return@withLock Outcome.KEPT_FOR_LATER
                }
                synchronized(pending) { pending.remove(id) }
                savePending()
                apply(id, before)
                return@withLock Outcome.REFUSED
            }
            @Suppress("UNREACHABLE_CODE") Outcome.TOOK
        }
    }

    /** Everything kept while offline, sent now. */
    private fun sendKept() {
        if (!::app.isInitialized) return
        val ids = synchronized(pending) { pending.keys.toList() }
        if (ids.isEmpty()) return
        scope.launch { ids.forEach { id -> send(id, before = !(synchronized(pending) { pending[id] } ?: return@forEach)) } }
    }

    private fun apply(id: String, liked: Boolean) {
        _liked.update { if (liked) it + id else it - id }
        saveLiked()
    }

    private fun online(): Boolean {
        val connectivity = app.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun saveLiked() {
        if (!::app.isInitialized) return
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_LIKED, _liked.value).apply()
    }

    private fun savePending() {
        if (!::app.isInitialized) return
        val text = synchronized(pending) { JSONObject(pending.mapValues { it.value } as Map<*, *>).toString() }
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PENDING, text).apply()
    }
}
