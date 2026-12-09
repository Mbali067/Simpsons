package com.simpsonsstore.customer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Reads a photo the customer picked and shrinks it (max 2048 px on the long side) so it fits the
 * server's 5 MB upload limit. Pictures with transparency stay PNG; everything else becomes JPEG.
 * Returns the bytes and their MIME type. Phone-camera rotation (EXIF) is not applied.
 */
fun readAndShrink(context: Context, uri: Uri): Pair<ByteArray, String> {
    val resolver = context.contentResolver

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: error("Couldn't open that picture")
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("That doesn't look like a picture")

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2

    val bitmap = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Couldn't read that picture")

    val out = ByteArrayOutputStream()
    return if (bitmap.hasAlpha()) {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray() to "image/png"
    } else {
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        out.toByteArray() to "image/jpeg"
    }
}
