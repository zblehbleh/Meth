package com.meth.music.playback

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * METH: "Play from", the sheet the quality line opens. The listener picks one source and the
 * playing song is looked up on that source alone, for a few seconds, then swapped in without a
 * break (the same audition swap the automatic upgrade uses). YouTube means "go back to the
 * original copy".
 *
 * The sheet and [PlaybackService] live in one process, so a plain shared flow carries the
 * request, the same way [SongSound] carries the speed and pitch.
 */
object PlayFrom {

    /** How long one source gets to find the song before the sheet says "Not found". */
    // METH: add-ons that front several catalogues often need more than 8 s; 15 s stops "Not found"
    // for songs they do have. 25 s: a module walks its backends for 7-13 s before the file opens.
    const val TRY_MS = 25_000L

    /** What the sheet shows on a source's row while, and after, it is tried. */
    enum class Status { TRYING, NOT_FOUND, FAILED }

    private val _requests = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Source config ids the listener tapped; [PlaybackService] acts on them. */
    val requests: SharedFlow<String> = _requests

    private val _status = MutableStateFlow<Map<String, Status>>(emptyMap())
    /** Per source config id, for the song in [statusFor]. Cleared when the song changes. */
    val status: StateFlow<Map<String, Status>> = _status

    @Volatile
    private var statusFor: String? = null

    private val _sheetOpen = MutableStateFlow(false)
    val sheetOpen: StateFlow<Boolean> = _sheetOpen

    fun openSheet() { _sheetOpen.value = true }
    fun closeSheet() { _sheetOpen.value = false }

    fun ask(configId: String) { _requests.tryEmit(configId) }

    /** Called by the service as it works. Null clears that source's row. */
    fun report(mediaId: String, configId: String, status: Status?) {
        if (statusFor != mediaId) {
            statusFor = mediaId
            _status.value = emptyMap()
        }
        _status.value = if (status == null) _status.value - configId else _status.value + (configId to status)
    }

    /** A new song: last song's "Not found" marks no longer apply. */
    fun onTrack(mediaId: String?) {
        if (mediaId == statusFor) return
        statusFor = mediaId
        _status.value = emptyMap()
    }
}
