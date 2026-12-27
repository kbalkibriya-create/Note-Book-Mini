package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class SavedAttachment(
    val filePath: String,
    val thumbnailPath: String,
    val sizeBytes: Long
)

/**
 * Manages app-private local image attachments with compression, thumbnail generation,
 * safe rotation, and camera FileProvider URIs. Zero broad storage permissions needed.
 */
class StorageManager(private val context: Context) {

    val attachmentsDir: File
        get() = File(context.filesDir, "attachments").apply { mkdirs() }

    val thumbsDir: File
        get() = File(attachmentsDir, "thumbs").apply { mkdirs() }

    private val exportsDir: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    private val cameraDir: File
        get() = File(context.cacheDir, "camera").apply { mkdirs() }

    fun createCameraUri(): Pair<Uri, File> {
        val file = File(cameraDir, "cap_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file
    }

    fun getExportFile(fileName: String): File = File(exportsDir, fileName)

    fun getShareUri(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )

    suspend fun importAndCompressUri(uri: Uri): SavedAttachment? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, 1440, 1440)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@withContext null

            val id = UUID.randomUUID().toString()
            val fullFile = File(attachmentsDir, "img_$id.jpg")
            val thumbFile = File(thumbsDir, "th_$id.jpg")

            FileOutputStream(fullFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            val thumb = createThumbnail(bitmap, 320)
            FileOutputStream(thumbFile).use { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 75, out)
            }
            if (thumb != bitmap) thumb.recycle()
            bitmap.recycle()

            SavedAttachment(
                filePath = fullFile.absolutePath,
                thumbnailPath = thumbFile.absolutePath,
                sizeBytes = fullFile.length() + thumbFile.length()
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun rotateImageFile(filePath: String, thumbPath: String, degrees: Float = 90f): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val file = File(filePath)
                if (!file.exists()) return@withContext false
                val src = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext false
                val matrix = Matrix().apply { postRotate(degrees) }
                val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
                FileOutputStream(file).use { out ->
                    rotated.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                val thumbFile = File(thumbPath)
                if (thumbFile.parentFile?.exists() == true) {
                    val thumb = createThumbnail(rotated, 320)
                    FileOutputStream(thumbFile).use { out ->
                        thumb.compress(Bitmap.CompressFormat.JPEG, 75, out)
                    }
                    if (thumb != rotated) thumb.recycle()
                }
                if (rotated != src) rotated.recycle()
                src.recycle()
                true
            } catch (_: Exception) {
                false
            }
        }

    fun deleteFileSafely(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists() && f.canonicalPath.startsWith(attachmentsDir.canonicalPath)) {
                f.delete()
            }
        }
    }

    fun totalAttachmentBytes(): Long {
        return attachmentsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun totalExportBytes(): Long {
        return exportsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearExportsAndCache(): Long {
        var cleared = 0L
        exportsDir.walkTopDown().filter { it.isFile }.forEach {
            cleared += it.length()
            it.delete()
        }
        cameraDir.walkTopDown().filter { it.isFile }.forEach {
            cleared += it.length()
            it.delete()
        }
        return cleared
    }

    fun clearAllAttachments() {
        attachmentsDir.deleteRecursively()
        attachmentsDir.mkdirs()
    }

    private fun computeInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun createThumbnail(src: Bitmap, maxDim: Int): Bitmap {
        val ratio = minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height, 1f)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    fun listAttachmentFiles(): List<File> =
        attachmentsDir.listFiles()?.filter { it.isFile && it.extension.lowercase() == "jpg" } ?: emptyList()
}
