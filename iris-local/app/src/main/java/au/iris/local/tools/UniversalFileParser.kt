package au.iris.local.tools

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Zero-dependency offline parser for .docx, .xlsx, .epub, and .zip files
 * using java.util.zip.ZipInputStream and org.xmlpull.v1.XmlPullParser.
 */
object UniversalFileParser {
    const val ZIP_MAX_EXTRACTED_CHARS = 2 * 1024 * 1024 // 2 MB zip-bomb safety cap
    private const val MAX_ZIP_ENTRIES = 250

    fun parseDocx(input: InputStream): String {
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xmlBytes = readBoundedEntryBytes(zis, ZIP_MAX_EXTRACTED_CHARS)
                    return extractDocxXmlText(ByteArrayInputStream(xmlBytes))
                }
                entry = zis.nextEntry
            }
        }
        return ""
    }

    fun parseXlsx(input: InputStream): String {
        val sharedStrings = mutableListOf<String>()
        var sheet1Bytes: ByteArray? = null

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.lowercase()
                    when {
                        name == "xl/sharedstrings.xml" -> {
                            val bytes = readBoundedEntryBytes(zis, ZIP_MAX_EXTRACTED_CHARS)
                            sharedStrings.addAll(extractXlsxSharedStrings(ByteArrayInputStream(bytes)))
                        }
                        name == "xl/worksheets/sheet1.xml" -> {
                            sheet1Bytes = readBoundedEntryBytes(zis, ZIP_MAX_EXTRACTED_CHARS)
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }

        val sheetBytes = sheet1Bytes ?: return ""
        return extractXlsxSheetText(ByteArrayInputStream(sheetBytes), sharedStrings)
    }

    fun parseEpub(input: InputStream): String {
        val sb = StringBuilder()
        var totalChars = 0
        var entriesSeen = 0

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null && entriesSeen < MAX_ZIP_ENTRIES && totalChars < ZIP_MAX_EXTRACTED_CHARS) {
                entriesSeen++
                val name = entry.name.lowercase()
                if (!entry.isDirectory && (name.endsWith(".xhtml") || name.endsWith(".html") || name.endsWith(".htm"))) {
                    val remaining = ZIP_MAX_EXTRACTED_CHARS - totalChars
                    val bytes = readBoundedEntryBytes(zis, remaining)
                    val html = String(bytes, Charsets.UTF_8)
                    val text = stripHtmlTags(html)
                    if (text.isNotBlank()) {
                        sb.appendLine(text)
                        sb.appendLine()
                        totalChars += text.length + 2
                    }
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim()
    }

    fun parseZip(input: InputStream, maxExtractedChars: Int = ZIP_MAX_EXTRACTED_CHARS): String {
        val safeCap = maxExtractedChars.coerceIn(1024, ZIP_MAX_EXTRACTED_CHARS)
        val listings = mutableListOf<String>()
        val previews = StringBuilder()
        var totalChars = 0
        var entriesSeen = 0

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null && entriesSeen < MAX_ZIP_ENTRIES) {
                entriesSeen++
                if (!entry.isDirectory) {
                    val sizeLabel = if (entry.size >= 0) "${entry.size} bytes" else "unknown size"
                    listings.add("• ${entry.name} ($sizeLabel)")
                    if (isPreviewableTextEntry(entry.name) && totalChars < safeCap) {
                        val budget = (safeCap - totalChars).coerceAtMost(20_000)
                        val bytes = readBoundedEntryBytes(zis, budget)
                        val text = String(bytes, Charsets.UTF_8).trim()
                        if (text.isNotEmpty()) {
                            previews.appendLine("--- ${entry.name} ---")
                            previews.appendLine(text)
                            previews.appendLine()
                            totalChars += text.length
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }

        val out = StringBuilder()
        out.appendLine("Archive contents (${listings.size} file(s)):")
        listings.take(50).forEach { out.appendLine(it) }
        if (previews.isNotEmpty()) {
            out.appendLine()
            out.append(previews.toString().trim())
        }
        return out.toString().trim()
    }

    internal fun extractDocxXmlText(xmlStream: InputStream): String {
        val parser = newXmlParser(xmlStream)
        val sb = StringBuilder()
        var inTextNode = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val localName = parser.name.substringAfterLast(':')
                    if (localName == "t") {
                        inTextNode = true
                    } else if (localName == "tab") {
                        sb.append(' ')
                    } else if (localName == "br") {
                        sb.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTextNode) {
                        sb.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val localName = parser.name.substringAfterLast(':')
                    if (localName == "t") {
                        inTextNode = false
                    } else if (localName == "p") {
                        sb.append('\n')
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString().trim()
    }

    private fun extractXlsxSharedStrings(xmlStream: InputStream): List<String> {
        val parser = newXmlParser(xmlStream)
        val strings = mutableListOf<String>()
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.substringAfterLast(':')
                    if (name == "si") {
                        inSi = true
                        current.clear()
                    } else if (inSi && name == "t") {
                        inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.substringAfterLast(':')
                    if (name == "t") {
                        inT = false
                    } else if (name == "si") {
                        inSi = false
                        strings.add(current.toString())
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun extractXlsxSheetText(xmlStream: InputStream, sharedStrings: List<String>): String {
        val parser = newXmlParser(xmlStream)
        val sb = StringBuilder()
        val rowCells = mutableListOf<String>()
        var cellType = ""
        var inValue = false
        val valBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.substringAfterLast(':')
                    when (name) {
                        "row" -> rowCells.clear()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                        }
                        "v", "t" -> {
                            inValue = true
                            valBuf.clear()
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue) valBuf.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.substringAfterLast(':')
                    when (name) {
                        "v", "t" -> {
                            inValue = false
                            val raw = valBuf.toString().trim()
                            val resolved = if (cellType == "s") {
                                val idx = raw.toIntOrNull()
                                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                            } else {
                                raw
                            }
                            if (resolved.isNotEmpty()) rowCells.add(resolved)
                        }
                        "row" -> {
                            if (rowCells.isNotEmpty()) {
                                sb.appendLine(rowCells.joinToString(" | "))
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString().trim()
    }

    private fun newXmlParser(input: InputStream): XmlPullParser {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        return factory.newPullParser().apply {
            setInput(input, Charsets.UTF_8.name())
        }
    }

    private fun readBoundedEntryBytes(zis: ZipInputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(4096)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val read = zis.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun stripHtmlTags(html: String): String {
        return html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("(?i)<(br|p|div|li|h[1-6]|tr)[^>]*>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun isPreviewableTextEntry(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".txt") ||
            lower.endsWith(".md") ||
            lower.endsWith(".csv") ||
            lower.endsWith(".json") ||
            lower.endsWith(".xml")
    }
}
