package com.meth.music.data.discord

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.net.Uri
import com.meth.music.data.Http
import com.meth.music.data.TrackLog
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.data.model.youTubeThumbnailFallback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * METH: the pictures on the Discord card. Discord can only show pictures that live on the web,
 * so the ones made on the phone (the METH logo, the play/pause badge, the rotating artwork, and
 * a picture the listener picks) are put on a free file host first, then reused until the host
 * would delete them. Song artwork is already on the web and goes straight through.
 *
 * Until a made picture is ready, [urlFor] answers with the artwork (or nothing) and the picture
 * is made in the background; [onReady] then asks for the card to be sent again.
 *
 * Adapted from Mochy Music (GPL-3.0, realidkroo): discord/PictureHosts.kt, SpinningArtwork.kt,
 * PresenceImages.kt.
 */
object PresencePictures {

    private const val TAG = "DiscordPictures"
    private const val HOUR_MS = 60 * 60_000L
    private const val RETRY_AFTER_FAILURE_MS = 10 * 60_000L

    /** The badge, logo and rotating disc are drawn at this many pixels (Discord shows 40-80dp). */
    private const val SIZE = 128
    private const val SPIN_SIZE = 96
    private const val SPIN_SOURCE = 256
    private const val MAX_FRAMES = 300
    private const val MIN_FRAMES = 12

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val working = ConcurrentHashMap.newKeySet<String>()
    private val failedAt = ConcurrentHashMap<String, Long>()
    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context

    /** Called when a picture finished, so the card can be sent again with it. */
    @Volatile
    var onReady: (() -> Unit)? = null

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("meth_discord_pictures", Context.MODE_PRIVATE)
    }

    /** A web picture Discord can show for [image], or null for none (Discord then draws its own). */
    fun urlFor(image: PresenceImage, song: Song, playing: Boolean, settings: PresenceSettings, large: Boolean): String? {
        val artwork = artworkOf(song)
        return when (image) {
            PresenceImage.OFF -> null
            PresenceImage.ARTWORK -> artwork
            // METH: "logo_meth", a new name, so the old launcher-icon picture is not reused.
            PresenceImage.APP_LOGO -> made("logo_meth") { png(drawLogo()) } ?: artwork
            PresenceImage.PLAYBACK_STATUS -> made(if (playing) "status_playing" else "status_paused") { png(drawBadge(playing)) }
            PresenceImage.SPINNING_ARTWORK -> artwork?.let { source ->
                val seconds = settings.spinSeconds.coerceIn(PresenceSettings.MinSpinSeconds, PresenceSettings.MaxSpinSeconds)
                val fps = settings.spinFps
                made("spin|$source|$seconds|$fps", lasting = false) { spinningGif(source, seconds, fps) }
            }
            PresenceImage.CUSTOM -> (if (large) settings.largeCustomImage else settings.smallCustomImage).takeIf { it.startsWith("http") }
        }
    }

    /**
     * "Your own picture": the picked file, shrunk and put on the web. The address to keep in the
     * settings, or null when no host took it.
     */
    suspend fun uploadPicked(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val side = minOf(bitmap.width, bitmap.height)
            val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
            val scaled = Bitmap.createScaledBitmap(square, 512.coerceAtMost(side), 512.coerceAtMost(side), true)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            upload(out.toByteArray(), "meth.jpg", "image/jpeg", lasting = true).first
        }.onFailure { TrackLog.w(TAG, "picked picture: ${it.message}") }.getOrNull()
    }

    private fun artworkOf(song: Song): String? = song.artworkAt(480)
        ?.let { youTubeThumbnailFallback(it) ?: it }
        ?.takeIf { it.startsWith("http") }

    // ---- made pictures, kept until their host would delete them ----

    private fun made(key: String, lasting: Boolean = true, make: suspend () -> ByteArray): String? {
        val now = System.currentTimeMillis()
        prefs.getString(key, null)?.let { stored ->
            val until = stored.substringBefore('|').toLongOrNull() ?: 0L
            if (now < until) return stored.substringAfter('|')
        }
        if (failedAt[key]?.let { now - it < RETRY_AFTER_FAILURE_MS } == true) return null
        if (working.add(key)) {
            scope.launch {
                try {
                    val bytes = make()
                    val gif = bytes.size > 6 && String(bytes, 0, 3, Charsets.US_ASCII) == "GIF"
                    val hosted = upload(bytes, if (gif) "meth.gif" else "meth.png", if (gif) "image/gif" else "image/png", lasting)
                    prefs.edit().putString(key, "${hosted.second}|${hosted.first}").apply()
                    onReady?.invoke()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TrackLog.w(TAG, "couldn't make $key: ${e.message}")
                    failedAt[key] = System.currentTimeMillis()
                } finally {
                    working.remove(key)
                }
            }
        }
        return null
    }

    /** Tries each host in turn (free hosts come and go). Back: the address, and when to stop using it. */
    private suspend fun upload(bytes: ByteArray, name: String, mime: String, lasting: Boolean): Pair<String, Long> =
        withContext(Dispatchers.IO) {
            // A picture kept for good (logo, badge, your own) goes to catbox first; a rotating
            // disc made for one album goes to uguu, which deletes it after three hours.
            val order = if (lasting) listOf(CATBOX, LITTERBOX, UGUU) else listOf(UGUU, LITTERBOX, CATBOX)
            var problem: Exception? = null
            for (host in order) {
                try {
                    val url = when (host) {
                        UGUU -> json.parseToJsonElement(post("https://uguu.se/upload", "files[]", bytes, name, mime))
                            .jsonObject["files"]?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull.orEmpty()
                        CATBOX -> post("https://catbox.moe/user/api.php", "fileToUpload", bytes, name, mime, "reqtype" to "fileupload")
                        else -> post(
                            "https://litterbox.catbox.moe/resources/internals/api.php", "fileToUpload", bytes, name, mime,
                            "reqtype" to "fileupload", "time" to "72h",
                        )
                    }
                    check(url.startsWith("https://")) { "$host answered \"${url.take(80)}\"" }
                    val keeps = when (host) {
                        UGUU -> 3 * HOUR_MS
                        CATBOX -> 30 * 24 * HOUR_MS
                        else -> 72 * HOUR_MS
                    }
                    return@withContext url to System.currentTimeMillis() + keeps * 9 / 10
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    problem = e
                }
            }
            throw problem ?: IllegalStateException("no host took the picture")
        }

    private const val UGUU = "uguu.se"
    private const val CATBOX = "catbox.moe"
    private const val LITTERBOX = "litterbox"

    private fun post(url: String, field: String, bytes: ByteArray, name: String, mime: String, vararg fields: Pair<String, String>): String {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM).apply {
            fields.forEach { (k, v) -> addFormDataPart(k, v) }
            addFormDataPart(field, name, bytes.toRequestBody(mime.toMediaType()))
        }.build()
        return Http.client.newCall(Request.Builder().url(url).post(body).build()).execute().use { r ->
            val text = r.body?.string().orEmpty().trim()
            check(r.isSuccessful) { "HTTP ${r.code}" }
            text
        }
    }

    // ---- drawing ----

    private fun png(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().also {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        bitmap.recycle()
    }.toByteArray()

    /**
     * METH: the METH wordmark the app itself shows (not the launcher icon), white on black,
     * centred with room around it so Discord's rounded crop never cuts it.
     */
    private fun drawLogo(): Bitmap {
        val size = SIZE * 2
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val logo = androidx.core.content.ContextCompat.getDrawable(app, com.meth.music.R.drawable.ic_logo)?.mutate()
            ?: return bitmap
        logo.setTint(Color.WHITE)
        val width = (size * 0.72f).toInt()
        val height = (width * 484f / 730f).toInt()
        val left = (size - width) / 2
        val top = (size - height) / 2
        logo.setBounds(left, top, left + width, top + height)
        logo.draw(canvas)
        return bitmap
    }

    /** A round badge: a play triangle while playing, two bars while paused. */
    private fun drawBadge(playing: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val half = SIZE / 2f
        paint.color = if (playing) Color.rgb(35, 165, 90) else Color.rgb(88, 101, 242)
        canvas.drawCircle(half, half, half, paint)
        paint.color = Color.WHITE
        if (playing) {
            val path = Path().apply {
                moveTo(SIZE * 0.40f, SIZE * 0.30f)
                lineTo(SIZE * 0.72f, SIZE * 0.50f)
                lineTo(SIZE * 0.40f, SIZE * 0.70f)
                close()
            }
            canvas.drawPath(path, paint)
        } else {
            val w = SIZE * 0.10f
            canvas.drawRoundRect(SIZE * 0.36f, SIZE * 0.31f, SIZE * 0.36f + w, SIZE * 0.69f, w / 3, w / 3, paint)
            canvas.drawRoundRect(SIZE * 0.54f, SIZE * 0.31f, SIZE * 0.54f + w, SIZE * 0.69f, w / 3, w / 3, paint)
        }
        return bitmap
    }

    /** The artwork cut into a circle and turned once round, as a looping GIF. */
    private fun spinningGif(source: String, secondsPerTurn: Int, fps: Int): ByteArray {
        val bytes = Http.client.newCall(Request.Builder().url(source).build()).execute().use { r ->
            check(r.isSuccessful) { "artwork HTTP ${r.code}" }
            r.body!!.bytes()
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("artwork isn't a picture")
        val side = minOf(decoded.width, decoded.height)
        val square = Bitmap.createScaledBitmap(
            Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side),
            SPIN_SOURCE, SPIN_SOURCE, true,
        )
        val turnCentis = secondsPerTurn * 100
        var centis = (100f / fps).roundToInt().coerceAtLeast(2)
        if (turnCentis / centis > MAX_FRAMES) centis = ceil(turnCentis / MAX_FRAMES.toFloat()).toInt()
        val frames = (turnCentis / centis.toFloat()).roundToInt().coerceAtLeast(MIN_FRAMES)

        val frame = Bitmap.createBitmap(SPIN_SIZE, SPIN_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
        val matrix = Matrix()
        val pixels = IntArray(SPIN_SIZE * SPIN_SIZE)
        val half = SPIN_SIZE / 2f
        val scale = SPIN_SIZE.toFloat() / square.width
        fun draw(degrees: Float) {
            frame.eraseColor(Color.TRANSPARENT)
            matrix.setScale(scale, scale)
            matrix.postRotate(degrees, half, half)
            shader.setLocalMatrix(matrix)
            canvas.drawCircle(half, half, half, paint)
            frame.getPixels(pixels, 0, SPIN_SIZE, 0, 0, SPIN_SIZE, SPIN_SIZE)
        }
        // The first frame holds every colour any frame will have.
        draw(0f)
        val palette = GifPalette.of(pixels)
        val encoder = GifEncoder(SPIN_SIZE, SPIN_SIZE, palette.colors)
        val indexes = ByteArray(SPIN_SIZE * SPIN_SIZE)
        for (i in 0 until frames) {
            if (i > 0) draw(360f * i / frames)
            for (p in pixels.indices) indexes[p] = palette.indexOf(pixels[p]).toByte()
            encoder.addFrame(indexes, centis)
        }
        frame.recycle()
        square.recycle()
        return encoder.finish()
    }
}

/** Up to 255 colours picked from a picture by median cut, and a quick lookup to the nearest one. */
internal class GifPalette(val colors: IntArray) {
    private val nearest = IntArray(1 shl 15) { -1 }

    fun indexOf(argb: Int): Int {
        if (argb ushr 24 < 128) return GifEncoder.Transparent
        val key = (argb shr 9 and 0x7C00) or (argb shr 6 and 0x3E0) or (argb shr 3 and 0x1F)
        val known = nearest[key]
        if (known >= 0) return known
        val r = argb shr 16 and 0xFF
        val g = argb shr 8 and 0xFF
        val b = argb and 0xFF
        var best = 0
        var bestDistance = Int.MAX_VALUE
        for (i in colors.indices) {
            val c = colors[i]
            val dr = (c shr 16 and 0xFF) - r
            val dg = (c shr 8 and 0xFF) - g
            val db = (c and 0xFF) - b
            val distance = 2 * dr * dr + 4 * dg * dg + 3 * db * db
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        nearest[key] = best
        return best
    }

    companion object {
        fun of(pixels: IntArray): GifPalette {
            var count = 0
            val opaque = IntArray(pixels.size)
            for (c in pixels) if (c ushr 24 >= 128) opaque[count++] = c
            if (count == 0) return GifPalette(intArrayOf(0))
            val boxes = mutableListOf(opaque.copyOf(count))
            while (boxes.size < GifEncoder.Transparent) {
                val widest = boxes.withIndex().filter { it.value.size > 1 }.maxByOrNull { spread(it.value) } ?: break
                if (spread(widest.value) == 0) break
                val (low, high) = split(widest.value)
                boxes[widest.index] = low
                boxes.add(high)
            }
            return GifPalette(boxes.map(::average).toIntArray())
        }

        private fun channel(argb: Int, which: Int) = argb shr (16 - which * 8) and 0xFF

        private fun range(box: IntArray, which: Int): Int {
            var min = 255
            var max = 0
            for (c in box) {
                val v = channel(c, which)
                if (v < min) min = v
                if (v > max) max = v
            }
            return max - min
        }

        private fun spread(box: IntArray) = maxOf(range(box, 0), range(box, 1), range(box, 2))

        private fun split(box: IntArray): Pair<IntArray, IntArray> {
            val which = (0..2).maxBy { range(box, it) }
            val starts = IntArray(257)
            for (c in box) starts[channel(c, which) + 1]++
            for (v in 1..256) starts[v] += starts[v - 1]
            val sorted = IntArray(box.size)
            for (c in box) sorted[starts[channel(c, which)]++] = c
            val middle = sorted.size / 2
            return sorted.copyOfRange(0, middle) to sorted.copyOfRange(middle, sorted.size)
        }

        private fun average(box: IntArray): Int {
            var r = 0L
            var g = 0L
            var b = 0L
            for (c in box) {
                r += c shr 16 and 0xFF
                g += c shr 8 and 0xFF
                b += c and 0xFF
            }
            val n = box.size
            return ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
        }
    }
}
