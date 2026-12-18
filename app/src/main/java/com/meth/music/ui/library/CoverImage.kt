package com.meth.music.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * METH: a picture from the phone made into a playlist cover Spotify takes: cut to a square from
 * its middle, at most [SIDE] pixels, and a JPEG small enough that its base64 stays under
 * Spotify's 256 KB limit.
 */
object CoverImage {

    fun base64Jpeg(context: Context, uri: Uri): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIDE) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val side = minOf(decoded.width, decoded.height)
        val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
        val scaled = if (side > SIDE) Bitmap.createScaledBitmap(square, SIDE, SIDE, true) else square
        var quality = START_QUALITY
        while (true) {
            val bytes = ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (encoded.length <= MAX_BASE64 || quality <= MIN_QUALITY) return encoded.takeIf { it.length <= MAX_BASE64 }
            quality -= QUALITY_STEP
        }
    }

    private const val SIDE = 640
    private const val MAX_BASE64 = 256 * 1024
    private const val START_QUALITY = 90
    private const val MIN_QUALITY = 30
    private const val QUALITY_STEP = 10
}
