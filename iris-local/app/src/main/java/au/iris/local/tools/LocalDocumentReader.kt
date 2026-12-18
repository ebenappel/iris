package au.iris.local.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class PendingDocumentAttachment(
    val fileName: String,
    val mimeType: String,
    val extractedText: String?,
    val renderedImagePath: String?,
    val pageCount: Int = 1,
)

/**
 * On-device document reader supporting .txt, .md, .csv, .json, and .pdf files.
 * Text files are normalised and bounded to protect 8 GB RAM; PDFs are rendered
 * on-device via Android's built-in PdfRenderer so Gemma 4 E2B's vision encoder
 * can read both digital and scanned pages offline.
 */
object LocalDocumentReader {
    const val DEFAULT_MAX_CHARS = 10_000
    const val MAX_RAW_READ_CHARS = 50_000
    const val PDF_MAX_EDGE_PX = 1024
    const val PDF_JPEG_QUALITY = 85
    private const val DOC_CACHE_DIR = "doc_pages"

    val SUPPORTED_MIME_TYPES = arrayOf(
        "text/plain",
        "text/markdown",
        "text/csv",
        "application/json",
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/epub+zip",
        "application/zip",
        "application/x-zip-compressed",
    )

    fun prepareDocumentContext(
        fileName: String,
        rawText: String,
        maxChars: Int = DEFAULT_MAX_CHARS,
    ): String {
        val normalised = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()
            .joinToString("\n") { line ->
                line.replace(Regex("[ \\t\\x0B\\f]+"), " ").trim()
            }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        if (normalised.isEmpty()) {
            return "[Document: $fileName]\n(The document is empty.)"
        }

        val safeLimit = maxChars.coerceAtLeast(1)
        return if (normalised.length > safeLimit) {
            val truncated = normalised.take(safeLimit).trimEnd()
            "[Document: $fileName]\n$truncated\n\n[Document truncated at $safeLimit characters to fit on-device memory.]"
        } else {
            "[Document: $fileName]\n$normalised"
        }
    }

    fun readFromUri(context: Context, uri: Uri): Result<PendingDocumentAttachment> = runCatching {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val fileName = resolveDisplayName(appContext, uri) ?: "document"
        val resolvedMime = resolver.getType(uri)?.lowercase()?.trim().orEmpty()
        val lowerName = fileName.lowercase()
        val isPdf = resolvedMime == "application/pdf" || lowerName.endsWith(".pdf")
        val isDocx = resolvedMime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
            lowerName.endsWith(".docx")
        val isXlsx = resolvedMime == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ||
            lowerName.endsWith(".xlsx")
        val isEpub = resolvedMime == "application/epub+zip" || lowerName.endsWith(".epub")
        val isZip = resolvedMime == "application/zip" ||
            resolvedMime == "application/x-zip-compressed" ||
            lowerName.endsWith(".zip")

        when {
            isPdf -> renderPdfFirstPage(appContext, uri, fileName)
            isDocx || isXlsx || isEpub || isZip -> {
                val rawText = resolver.openInputStream(uri)?.use { stream ->
                    when {
                        isDocx -> UniversalFileParser.parseDocx(stream)
                        isXlsx -> UniversalFileParser.parseXlsx(stream)
                        isEpub -> UniversalFileParser.parseEpub(stream)
                        else -> UniversalFileParser.parseZip(stream)
                    }
                } ?: throw IllegalStateException("Could not open the selected archive.")
                val mimeType = resolvedMime.ifEmpty { guessTextMimeType(fileName) }
                val prepared = prepareDocumentContext(fileName = fileName, rawText = rawText)
                PendingDocumentAttachment(
                    fileName = fileName,
                    mimeType = mimeType,
                    extractedText = prepared,
                    renderedImagePath = null,
                    pageCount = 1,
                )
            }
            else -> {
                val mimeType = resolvedMime.ifEmpty { guessTextMimeType(fileName) }
                val rawText = readBoundedUtf8Text(appContext, uri)
                val prepared = prepareDocumentContext(fileName = fileName, rawText = rawText)
                PendingDocumentAttachment(
                    fileName = fileName,
                    mimeType = mimeType,
                    extractedText = prepared,
                    renderedImagePath = null,
                    pageCount = 1,
                )
            }
        }
    }

    fun deleteTempRenderedFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun renderPdfFirstPage(
        appContext: Context,
        uri: Uri,
        fileName: String,
    ): PendingDocumentAttachment {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var page: PdfRenderer.Page? = null
        var bitmap: Bitmap? = null

        try {
            pfd = appContext.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Could not open the selected PDF.")
            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount
            if (pageCount <= 0) {
                throw IllegalStateException("This PDF does not contain any pages.")
            }

            page = renderer.openPage(0)
            val srcWidth = page.width.coerceAtLeast(1)
            val srcHeight = page.height.coerceAtLeast(1)
            val longest = max(srcWidth, srcHeight)
            val scale = if (longest > PDF_MAX_EDGE_PX) {
                PDF_MAX_EDGE_PX.toDouble() / longest.toDouble()
            } else {
                1.0
            }
            val targetWidth = (srcWidth * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (srcHeight * scale).roundToInt().coerceAtLeast(1)

            bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            val outDir = File(appContext.cacheDir, DOC_CACHE_DIR).apply { mkdirs() }
            val outFile = File(outDir, "pdf_page_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, PDF_JPEG_QUALITY, out)) {
                    throw IllegalStateException("Could not save rendered PDF page.")
                }
            }

            return PendingDocumentAttachment(
                fileName = fileName,
                mimeType = "application/pdf",
                extractedText = null,
                renderedImagePath = outFile.absolutePath,
                pageCount = pageCount,
            )
        } finally {
            runCatching { page?.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun readBoundedUtf8Text(appContext: Context, uri: Uri): String {
        val stream = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not open the selected document.")
        return stream.bufferedReader(Charsets.UTF_8).use { reader ->
            val sb = StringBuilder()
            val buffer = CharArray(4096)
            while (sb.length < MAX_RAW_READ_CHARS) {
                val remaining = MAX_RAW_READ_CHARS - sb.length
                val read = reader.read(buffer, 0, minOf(buffer.size, remaining))
                if (read <= 0) break
                sb.append(buffer, 0, read)
            }
            sb.toString()
        }
    }

    private fun resolveDisplayName(appContext: Context, uri: Uri): String? {
        runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)?.trim()
                        if (!name.isNullOrEmpty()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun guessTextMimeType(fileName: String): String = when {
        fileName.endsWith(".md", ignoreCase = true) -> "text/markdown"
        fileName.endsWith(".csv", ignoreCase = true) -> "text/csv"
        fileName.endsWith(".json", ignoreCase = true) -> "application/json"
        fileName.endsWith(".docx", ignoreCase = true) ->
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        fileName.endsWith(".xlsx", ignoreCase = true) ->
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        fileName.endsWith(".epub", ignoreCase = true) -> "application/epub+zip"
        fileName.endsWith(".zip", ignoreCase = true) -> "application/zip"
        else -> "text/plain"
    }
}
