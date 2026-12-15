package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.ai.ChatAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    suspend fun savePdfDocumentToDevice(
        context: Context,
        title: String,
        bodyText: String,
        baseName: String
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val marginX = 44f
            val contentWidth = (pageWidth - (marginX * 2)).toInt()
            val maxContentBottom = pageHeight - 54f
            val cleanTitle = title.trim().ifBlank { "Hausa AI Document" }.take(90)
            val cleanBody = bodyText.trim().ifBlank { "(No content)" }
            val dateStr = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date())

            val headerBgPaint = Paint().apply { color = Color.rgb(18, 24, 48) }
            val accentPaint = Paint().apply { color = Color.rgb(147, 83, 255) }
            val brandPaint = Paint().apply {
                color = Color.rgb(56, 189, 248)
                textSize = 10f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 15f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val metaPaint = Paint().apply {
                color = Color.rgb(175, 190, 220)
                textSize = 9.5f
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = Color.rgb(115, 125, 150)
                textSize = 9f
                isAntiAlias = true
            }
            val bodyPaint = TextPaint().apply {
                color = Color.rgb(25, 30, 48)
                textSize = 11.5f
                isAntiAlias = true
            }

            val bodyLayout = StaticLayout.Builder
                .obtain(cleanBody, 0, cleanBody.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .setIncludePad(false)
                .build()

            fun drawPageHeader(canvas: Canvas, pageNum: Int) {
                if (pageNum == 1) {
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBgPaint)
                    canvas.drawRect(0f, 96f, pageWidth.toFloat(), 100f, accentPaint)
                    canvas.drawText("HAUSA AI VIDEO GENERATOR • GEMINI PDF", marginX, 32f, brandPaint)
                    canvas.drawText(cleanTitle.take(54), marginX, 58f, titlePaint)
                    canvas.drawText("Generated on $dateStr", marginX, 80f, metaPaint)
                } else {
                    canvas.drawText(
                        "HAUSA AI VIDEO GENERATOR — ${cleanTitle.take(45)}",
                        marginX,
                        36f,
                        footerPaint
                    )
                    canvas.drawRect(marginX, 44f, pageWidth - marginX, 45.5f, accentPaint)
                }
            }

            fun drawPageFooter(canvas: Canvas, pageNum: Int) {
                canvas.drawText("Page $pageNum • Hausa AI Studio", marginX, pageHeight - 24f, footerPaint)
            }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas
            drawPageHeader(canvas, pageNumber)
            var cursorY = 126f

            for (lineIndex in 0 until bodyLayout.lineCount) {
                val lineHeight = (bodyLayout.getLineBottom(lineIndex) - bodyLayout.getLineTop(lineIndex)).toFloat()
                if (cursorY + lineHeight > maxContentBottom) {
                    drawPageFooter(canvas, pageNumber)
                    pdfDocument.finishPage(page)
                    pageNumber += 1
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    drawPageHeader(canvas, pageNumber)
                    cursorY = 70f
                }
                val start = bodyLayout.getLineStart(lineIndex)
                val end = bodyLayout.getLineEnd(lineIndex)
                val lineText = cleanBody.substring(start, end).trimEnd('\n', '\r')
                val baselineOffset = (bodyLayout.getLineBaseline(lineIndex) - bodyLayout.getLineTop(lineIndex)).toFloat()
                canvas.drawText(lineText, marginX, cursorY + baselineOffset, bodyPaint)
                cursorY += lineHeight
            }
            drawPageFooter(canvas, pageNumber)
            pdfDocument.finishPage(page)

            val pdfBytes = ByteArrayOutputStream().use { bos ->
                pdfDocument.writeTo(bos)
                bos.toByteArray()
            }

            val safeName = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "HausaAI_Doc" }.take(50)
            val fileName = "${safeName}_${System.currentTimeMillis()}.pdf"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/HausaAIStudio"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create PDF download entry."))
                resolver.openOutputStream(uri)?.use { it.write(pdfBytes) }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to write PDF stream."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(ExportResult(fileName, uri.toString(), pdfBytes.size.toLong()))
            } else {
                val outDir = File(context.filesDir, "exports")
                if (!outDir.exists()) outDir.mkdirs()
                val file = File(outDir, fileName)
                FileOutputStream(file).use { it.write(pdfBytes) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                Result.success(ExportResult(fileName, uri.toString(), pdfBytes.size.toLong()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            pdfDocument.close()
        }
    }

    suspend fun saveWavAudioToDevice(
        context: Context,
        sourceFile: File,
        baseName: String
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            val safeName = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "HausaAI_Track" }.take(50)
            val fileName = "${safeName}_${System.currentTimeMillis()}.wav"
            val bytes = sourceFile.readBytes()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/HausaAIStudio"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create audio download entry."))
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to write WAV output stream."))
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

    fun shareAudioFile(context: Context, sourceFile: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sourceFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    suspend fun readAttachmentFromUri(
        context: Context,
        uri: Uri,
        maxBytes: Int = 15_000_000
    ): ChatAttachment? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            var fileName = "attachment"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        throw IllegalArgumentException("File exceeds 15 MB Gemini inline limit.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext null

            ChatAttachment(fileName = fileName, mimeType = mime, bytes = bytes)
        } catch (_: Exception) {
            null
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

    fun sharePdfUri(context: Context, uriString: String, title: String) {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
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
