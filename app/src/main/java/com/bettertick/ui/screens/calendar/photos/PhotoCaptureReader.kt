package com.bettertick.ui.screens.calendar.photos

import android.content.ContentResolver
import android.media.ExifInterface
import android.net.Uri
import android.os.OperationCanceledException
import android.provider.MediaStore
import androidx.annotation.WorkerThread
import kotlinx.coroutines.CancellationException

/** Inspect only metadata the picker exposes. Return location as a coarse area. */
@WorkerThread
internal fun readPhotoCapture(resolver: ContentResolver, uri: Uri): PhotoCapture? {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) return null
    val exif = optionalMetadata { resolver.openInputStream(uri)?.use { ExifInterface(it) } }
    val original = optionalMetadata { exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) }
    val coordinates = optionalMetadata { FloatArray(2).takeIf { exif?.getLatLong(it) == true } }
    val latitude = coordinates?.get(0)?.toDouble()
    val longitude = coordinates?.get(1)?.toDouble()
    val capture = photoCapture(original, latitude, longitude)
    if (capture?.takenAt != null) return capture

    // Some pickers omit EXIF but expose the capture time in milliseconds. Never
    // substitute a file modification or import time for a missing capture date.
    val millis = optionalMetadata {
        val column = MediaStore.Images.ImageColumns.DATE_TAKEN
        resolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(column)
            if (index < 0 || !cursor.moveToFirst() || cursor.isNull(index)) null
            else cursor.getLong(index).takeIf { it > 0 }
        }
    } ?: return capture
    return photoCapture(null, latitude, longitude, fallbackMillis = millis)
}

/** A malformed tag or unsupported provider column must not prevent pixel import. */
private inline fun <T> optionalMetadata(read: () -> T?): T? = try {
    read()
} catch (cancel: CancellationException) {
    throw cancel
} catch (cancel: OperationCanceledException) {
    throw cancel
} catch (_: Exception) {
    null
}
