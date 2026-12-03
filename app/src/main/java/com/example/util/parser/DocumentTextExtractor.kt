package com.example.util.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream

data class ExtractedDocumentContent(
    val fileName: String,
    val mimeType: String,
    val extractedText: String,
    val pageBitmaps: List<Bitmap> = emptyList()
)

class DocumentTextExtractor(private val context: Context) {

    suspend fun extractFromUri(uri: Uri): Result<ExtractedDocumentContent> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri).orEmpty()
            val fileName = resolveFileName(uri)
            val lowerName = fileName.lowercase()

            when {
                lowerName.endsWith(".docx") ||
                    mimeType.contains("wordprocessingml", ignoreCase = true) -> {
                    val text = extractDocxText(uri)
                    if (text.isBlank()) {
                        throw IllegalStateException("DOCX dosyasından okunabilir metin çıkarılamadı.")
                    }
                    ExtractedDocumentContent(fileName, mimeType, text)
                }

                lowerName.endsWith(".pdf") || mimeType.contains("pdf", ignoreCase = true) -> {
                    val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("PDF dosyası okunamadı.")
                    val directText = extractPdfTextHeuristic(rawBytes)
                    val renderedPages = renderPdfPages(uri, maxPages = 4)
                    if (directText.isBlank() && renderedPages.isEmpty()) {
                        throw IllegalStateException("PDF dosyası boş veya bozuk görünüyor.")
                    }
                    ExtractedDocumentContent(fileName, mimeType, directText, renderedPages)
                }

                lowerName.endsWith(".txt") || lowerName.endsWith(".md") || mimeType.startsWith("text/") -> {
                    val text = resolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(StandardCharsets.UTF_8).readText()
                    }.orEmpty().trim()
                    if (text.isBlank()) {
                        throw IllegalStateException("Metin dosyası boş.")
                    }
                    ExtractedDocumentContent(fileName, mimeType, text)
                }

                else -> throw IllegalArgumentException(
                    "Desteklenmeyen dosya türü ($fileName). Lütfen .pdf veya .docx dosyası seçin."
                )
            }
        }
    }

    private fun resolveFileName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment ?: "cv_belgesi"
    }

    private fun extractDocxText(uri: Uri): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml" || entry.name.startsWith("word/header") || entry.name.startsWith("word/footer")) {
                        val xmlBytes = zip.readBytes()
                        sb.append(parseWordXml(xmlBytes)).append('\n')
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: throw IllegalStateException("DOCX dosyası açılamadı.")
        return sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private fun parseWordXml(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), StandardCharsets.UTF_8.name())

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "w:t", "t" -> sb.append(parser.nextText())
                        "w:tab", "tab" -> sb.append("  ")
                        "w:br", "br" -> sb.append('\n')
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "w:p" || parser.name == "p" || parser.name == "w:tr" || parser.name == "tr") {
                        sb.append('\n')
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun renderPdfPages(uri: Uri, maxPages: Int): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return bitmaps
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = (1240f / page.width.coerceAtLeast(1)).coerceIn(1f, 2f)
                        val width = (page.width * scale).toInt().coerceIn(600, 1600)
                        val height = (page.height * scale).toInt().coerceIn(800, 2200)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bitmap)
                    }
                }
            }
        }
        return bitmaps
    }

    /**
     * Lightweight UTF-8 / FlateDecode PDF text extractor to capture selectable text streams
     * immediately without heavy native dependencies; paired with PdfRenderer bitmaps for
     * multimodal Gemini extraction when PDF uses custom glyph encodings or scans.
     */
    private fun extractPdfTextHeuristic(pdfBytes: ByteArray): String {
        val collected = StringBuilder()
        val latin = String(pdfBytes, StandardCharsets.ISO_8859_1)

        // Attempt direct text from uncompressed content and inflated FlateDecode streams
        extractTextOperators(latin, collected)

        var searchIdx = 0
        while (searchIdx < latin.length) {
            val streamStart = latin.indexOf("stream", searchIdx)
            if (streamStart == -1) break
            var dataStart = streamStart + 6
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++
            val streamEnd = latin.indexOf("endstream", dataStart)
            if (streamEnd == -1) break

            if (streamEnd > dataStart && streamEnd - dataStart < 2_500_000) {
                val slice = pdfBytes.copyOfRange(dataStart, streamEnd)
                val inflated = tryInflate(slice)
                if (inflated != null) {
                    val textStream = String(inflated, StandardCharsets.UTF_8)
                    extractTextOperators(textStream, collected)
                }
            }
            searchIdx = streamEnd + 9
        }

        return collected.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun tryInflate(bytes: ByteArray): ByteArray? {
        return try {
            InflaterInputStream(ByteArrayInputStream(bytes)).use { inf ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var read: Int
                var total = 0
                while (inf.read(buf).also { read = it } != -1) {
                    total += read
                    if (total > 4_000_000) break
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTextOperators(source: String, out: StringBuilder) {
        val literalRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*(?:Tj|'|\\\")")
        literalRegex.findAll(source).forEach { match ->
            val decoded = decodePdfEscapes(match.groupValues[1])
            if (isLikelyReadable(decoded)) {
                out.append(decoded).append(' ')
            }
        }
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", setOf(RegexOption.DOT_MATCHES_ALL))
        tjArrayRegex.findAll(source).forEach { arrayMatch ->
            val inner = arrayMatch.groupValues[1]
            val innerPart = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)").findAll(inner)
            val line = StringBuilder()
            innerPart.forEach { part ->
                line.append(decodePdfEscapes(part.groupValues[1]))
            }
            val text = line.toString()
            if (isLikelyReadable(text)) {
                out.append(text).append('\n')
            }
        }
    }

    private fun decodePdfEscapes(raw: String): String {
        return raw.replace("\\n", "\n")
            .replace("\\r", "")
            .replace("\\t", " ")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
    }

    private fun isLikelyReadable(text: String): Boolean {
        if (text.isBlank()) return false
        val printable = text.count { it.isLetterOrDigit() || it.isWhitespace() || it in ".,;:-_+/@()•" }
        return printable >= (text.length * 0.65)
    }
}
