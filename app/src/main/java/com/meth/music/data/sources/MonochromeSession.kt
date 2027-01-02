package com.meth.music.data.sources

import com.meth.music.MethApplication

/**
 * METH: the short session Monochrome's streamer hands a browser after its
 * challenge. Search is anonymous; `/track/<id>` is not. The token is sent as
 * `?s=` on the file check and the stream, and it never leaves the device
 * except to Monochrome itself.
 */
object MonochromeSession {

    private const val KEY_TOKEN = "monochrome_session"
    private const val KEY_EXPIRES = "monochrome_session_expires"

    /** Enough time left to open a file before the token would expire mid-request. */
    private const val MIN_MARGIN_SEC = 30L

    private val TOKEN = Regex("""^[0-9]{10}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}$""")

    /** The stored token while it is still usable, else null. */
    fun token(nowSec: Long = now()): String? {
        val store = MethApplication.authStore
        val raw = store.settingSecret(KEY_TOKEN)?.trim().orEmpty()
        val expires = store.settingSecret(KEY_EXPIRES)?.toLongOrNull() ?: 0L
        if (raw.isBlank() || expires <= nowSec + MIN_MARGIN_SEC || !TOKEN.matches(raw)) {
            if (raw.isNotBlank()) clear()
            return null
        }
        return raw
    }

    fun save(rawToken: String, rawExpires: String, nowSec: Long = now()): Boolean {
        val parsed = parse(rawToken, rawExpires, nowSec) ?: return false
        MethApplication.authStore.setSettingSecret(KEY_TOKEN, parsed.first)
        MethApplication.authStore.setSettingSecret(KEY_EXPIRES, parsed.second.toString())
        return true
    }

    fun clear() {
        MethApplication.authStore.setSettingSecret(KEY_TOKEN, null)
        MethApplication.authStore.setSettingSecret(KEY_EXPIRES, null)
    }

    fun expires(): Long = MethApplication.authStore.settingSecret(KEY_EXPIRES)?.toLongOrNull() ?: 0L

    /** `?s=` for [url], or the bare url when there is no usable session. */
    fun append(url: String, token: String? = token()): String {
        if (token.isNullOrBlank()) return url
        val separator = if ('?' in url) '&' else '?'
        return "$url${separator}s=${java.net.URLEncoder.encode(token, "UTF-8")}"
    }

    /** The token and expiry inside a captured session, or null when it is malformed or expired. */
    internal fun parse(rawToken: String, rawExpires: String, nowSec: Long): Pair<String, Long>? {
        val token = rawToken.trim()
        if (!TOKEN.matches(token)) return null
        val expires = normalizeExpiry(rawExpires, token)
        if (expires <= nowSec + MIN_MARGIN_SEC) return null
        return token to expires
    }

    private fun normalizeExpiry(rawExpires: String, token: String): Long {
        val parsed = rawExpires.trim().toLongOrNull() ?: 0L
        return when {
            parsed > 10_000_000_000L -> parsed / 1000L
            parsed > 0L -> parsed
            else -> token.substringBefore('.').toLongOrNull() ?: 0L
        }
    }

    private fun now() = System.currentTimeMillis() / 1000L
}
