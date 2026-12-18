package au.iris.local.tools

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Zero-dependency offline parser for .docx, .xlsx, .epub, and .zip files
 * using java.util.zip.ZipInputStream and javax.xml.parsers.DocumentBuilderFactory.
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
        val doc = parseXmlDocument(xmlStream)
        val sb = StringBuilder()
        walkDocxNode(doc.documentElement, sb)
        return sb.toString().trim()
    }

    private fun walkDocxNode(node: Node?, sb: StringBuilder) {
        if (node == null) return
        val localName = node.nodeName.substringAfterLast(':')
        when (localName) {
            "t" -> {
                sb.append(node.textContent.orEmpty())
                return
            }
            "tab" -> {
                sb.append(' ')
                return
            }
            "br" -> {
                sb.append('\n')
                return
            }
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            walkDocxNode(children.item(i), sb)
        }
        if (localName == "p") {
            sb.append('\n')
        }
    }

    private fun extractXlsxSharedStrings(xmlStream: InputStream): List<String> {
        val doc = parseXmlDocument(xmlStream)
        val strings = mutableListOf<String>()
        val siNodes = doc.getElementsByTagName("*")
        for (i in 0 until siNodes.length) {
            val item = siNodes.item(i)
            if (item.nodeName.substringAfterLast(':') == "si") {
                val buf = StringBuilder()
                collectTextNodesByTag(item, "t", buf)
                strings.add(buf.toString())
            }
        }
        return strings
    }

    private fun collectTextNodesByTag(node: Node?, targetTag: String, out: StringBuilder) {
        if (node == null) return
        if (node.nodeName.substringAfterLast(':') == targetTag) {
            out.append(node.textContent.orEmpty())
            return
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            collectTextNodesByTag(children.item(i), targetTag, out)
        }
    }

    private fun extractXlsxSheetText(xmlStream: InputStream, sharedStrings: List<String>): String {
        val doc = parseXmlDocument(xmlStream)
        val sb = StringBuilder()
        val allNodes = doc.getElementsByTagName("*")
        for (i in 0 until allNodes.length) {
            val rowNode = allNodes.item(i)
            if (rowNode.nodeName.substringAfterLast(':') != "row") continue
            val rowCells = mutableListOf<String>()
            val children = rowNode.childNodes
            for (j in 0 until children.length) {
                val cell = children.item(j) as? Element ?: continue
                if (cell.nodeName.substringAfterLast(':') != "c") continue
                val cellType = cell.getAttribute("t")
                val rawBuf = StringBuilder()
                val cellChildren = cell.childNodes
                for (k in 0 until cellChildren.length) {
                    val child = cellChildren.item(k)
                    val childName = child.nodeName.substringAfterLast(':')
                    if (childName == "v" || childName == "t") {
                        rawBuf.append(child.textContent.orEmpty())
                    }
                }
                val raw = rawBuf.toString().trim()
                val resolved = if (cellType == "s") {
                    val idx = raw.toIntOrNull()
                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                } else {
                    raw
                }
                if (resolved.isNotEmpty()) rowCells.add(resolved)
            }
            if (rowCells.isNotEmpty()) {
                sb.appendLine(rowCells.joinToString(" | "))
            }
        }
        return sb.toString().trim()
    }

    private fun parseXmlDocument(input: InputStream): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(input)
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
