package dev.josegaldamez.app_tickethn_grupo3_final_project.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val MAX_AVATAR_BYTES = 5 * 1024 * 1024
private const val AVATAR_EDGE = 1024

internal data class ProfilePhoto(val bitmap: Bitmap, val jpeg: ByteArray)

internal suspend fun prepareProfilePhoto(resolver: ContentResolver, uri: Uri): ProfilePhoto =
    withContext(Dispatchers.IO) {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(profilePhotoSample(info.size.width, info.size.height))
            }
        } else {
            decodeLegacyPhoto(resolver, uri)
        }
        val output = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output) || output.size() > MAX_AVATAR_BYTES) {
            throw IOException("Profile photo could not be encoded")
        }
        ProfilePhoto(bitmap, output.toByteArray())
    }

internal fun decodeProfilePhoto(bytes: ByteArray): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val options = sampledOptions(bounds)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        ?: throw IOException("Invalid profile photo")
}

private fun decodeLegacyPhoto(resolver: ContentResolver, uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val options = sampledOptions(bounds)
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw IOException("Profile photo could not be opened")

    val orientation = try {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    } catch (_: IOException) {
        null
    }
    val transform = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> transform.setRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> transform.setRotate(270f)
    }
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL, ExifInterface.ORIENTATION_FLIP_VERTICAL,
        ExifInterface.ORIENTATION_TRANSPOSE, ExifInterface.ORIENTATION_TRANSVERSE -> transform.postScale(-1f, 1f)
    }
    return if (transform.isIdentity) bitmap else Bitmap.createBitmap(
        bitmap, 0, 0, bitmap.width, bitmap.height, transform, true
    )
}

private fun sampledOptions(bounds: BitmapFactory.Options): BitmapFactory.Options {
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Invalid profile photo")
    return BitmapFactory.Options().apply {
        inSampleSize = profilePhotoSample(bounds.outWidth, bounds.outHeight)
    }
}

private fun profilePhotoSample(width: Int, height: Int): Int {
    var sample = 1
    while (maxOf(width, height) / sample > AVATAR_EDGE) sample *= 2
    return sample
}
