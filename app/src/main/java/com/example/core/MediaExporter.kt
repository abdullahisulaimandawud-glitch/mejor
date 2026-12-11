package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class ExportResult(
    val fileName: String,
    val uriString: String,
    val sizeBytes: Long
)

object MediaExporter {

    suspend fun saveBitmapToDevice(
        context: Context,
        bitmap: Bitmap,
        baseName: String
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            val safeName = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
            val fileName = "${safeName}_${System.currentTimeMillis()}.png"
            val bytes = ByteArrayOutputStream().use { bos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, bos)
                bos.toByteArray()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/HausaAIStudio"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore entry."))
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open image output stream."))
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(ExportResult(fileName, uri.toString(), bytes.size.toLong()))
            } else {
                val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "HausaAIStudio")
                if (!outDir.exists()) outDir.mkdirs()
                val file = File(outDir, fileName)
                FileOutputStream(file).use { it.write(bytes) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                Result.success(ExportResult(fileName, uri.toString(), bytes.size.toLong()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveTextDocumentToDevice(
        context: Context,
        content: String,
        baseName: String,
        extension: String = "txt"
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            val safeName = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)
            val fileName = "${safeName}_${System.currentTimeMillis()}.$extension"
            val bytes = content.toByteArray(Charsets.UTF_8)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, if (extension == "json") "application/json" else "text/plain")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/HausaAIStudio"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create download entry."))
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to open download output stream."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(ExportResult(fileName, uri.toString(), bytes.size.toLong()))
            } else {
                val outDir = File(context.filesDir, "exports")
                if (!outDir.exists()) outDir.mkdirs()
                val file = File(outDir, fileName)
                FileOutputStream(file).use { it.write(bytes) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                Result.success(ExportResult(fileName, uri.toString(), bytes.size.toLong()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun decodeBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                var sampleSize = 1
                while (maxSide / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                }
            } catch (_: Exception) {
                null
            }
        }

    fun shareBitmap(context: Context, bitmap: Bitmap, title: String) {
        val cacheFile = File(context.cacheDir, "share_${System.currentTimeMillis()}.png")
        FileOutputStream(cacheFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareText(context: Context, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
