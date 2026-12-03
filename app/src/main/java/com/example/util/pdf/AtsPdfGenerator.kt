package com.example.util.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfExportResult(
    val uri: Uri,
    val fileName: String,
    val displayLocation: String
)

class AtsPdfGenerator(private val context: Context) {

    companion object {
        private const val PAGE_WIDTH_PT = 595
        private const val PAGE_HEIGHT_PT = 842
        private const val MARGIN_X = 44f
        private const val MARGIN_TOP = 46f
        private const val MARGIN_BOTTOM = 44f
        private const val CONTENT_WIDTH = PAGE_WIDTH_PT - (MARGIN_X * 2)
    }

    suspend fun generateAndSaveToDownloads(
        cvText: String,
        candidateName: String,
        targetRole: String
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val sanitizedBase = buildSafeFileName(candidateName, targetRole)
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
            val fileName = "${sanitizedBase}_$timestamp.pdf"

            val document = buildA4PdfDocument(cvText)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CVRadar")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Downloads klasöründe PDF dosyası oluşturulamadı.")
                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            document.writeTo(out)
                        } ?: throw IllegalStateException("PDF çıkış akışı açılamadı.")
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    } catch (e: Exception) {
                        resolver.delete(uri, null, null)
                        throw e
                    }
                    PdfExportResult(
                        uri = uri,
                        fileName = fileName,
                        displayLocation = "İndirilenler / CVRadar / $fileName"
                    )
                } else {
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        "CVRadar"
                    ).apply { if (!exists()) mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        document.writeTo(out)
                    }
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    PdfExportResult(
                        uri = uri,
                        fileName = fileName,
                        displayLocation = "İndirilenler / $fileName"
                    )
                }
            } finally {
                document.close()
            }
        }
    }

    private fun buildA4PdfDocument(cvText: String): PdfDocument {
        val document = PdfDocument()

        val bodyTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.inter)
        }.getOrNull() ?: Typeface.SANS_SERIF

        val headingTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 19, 18)
            textSize = 18f
            typeface = Typeface.create(headingTypeface, Typeface.BOLD)
        }

        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(75, 93, 59)
            textSize = 11.5f
            typeface = Typeface.create(headingTypeface, Typeface.BOLD)
        }

        val subHeadingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 29, 27)
            textSize = 10.5f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 38, 36)
            textSize = 10f
            typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
        }

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(208, 214, 204)
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas
        var cursorY = MARGIN_TOP

        fun startNewPage() {
            document.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, pageNumber).create()
            page = document.startPage(pageInfo)
            canvas = page.canvas
            cursorY = MARGIN_TOP
        }

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > PAGE_HEIGHT_PT - MARGIN_BOTTOM) {
                startNewPage()
            }
        }

        val rawLines = cvText.replace("\r\n", "\n").split("\n")
        var isFirstNonEmptyLine = true

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                cursorY += 6f
                continue
            }

            when {
                isFirstNonEmptyLine -> {
                    isFirstNonEmptyLine = false
                    val wrapped = wrapLine(trimmed, namePaint, CONTENT_WIDTH)
                    for (line in wrapped) {
                        ensureSpace(24f)
                        canvas.drawText(line, MARGIN_X, cursorY, namePaint)
                        cursorY += 22f
                    }
                    cursorY += 2f
                }

                isSectionHeading(trimmed) -> {
                    cursorY += 6f
                    ensureSpace(24f)
                    canvas.drawText(trimmed, MARGIN_X, cursorY, sectionPaint)
                    cursorY += 4f
                    canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH_PT - MARGIN_X, cursorY, dividerPaint)
                    cursorY += 13f
                }

                trimmed.startsWith("•") || trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val cleanBullet = "• " + trimmed.removePrefix("•").removePrefix("-").removePrefix("*").trim()
                    val indent = 12f
                    val wrapped = wrapLine(cleanBullet, bodyPaint, CONTENT_WIDTH - indent)
                    wrapped.forEachIndexed { idx, line ->
                        ensureSpace(15f)
                        val x = if (idx == 0) MARGIN_X + 4f else MARGIN_X + 14f
                        canvas.drawText(line, x, cursorY, bodyPaint)
                        cursorY += 14.5f
                    }
                }

                trimmed.contains("|") && trimmed.length <= 120 -> {
                    val wrapped = wrapLine(trimmed, subHeadingPaint, CONTENT_WIDTH)
                    for (line in wrapped) {
                        ensureSpace(16f)
                        canvas.drawText(line, MARGIN_X, cursorY, subHeadingPaint)
                        cursorY += 15f
                    }
                }

                else -> {
                    val wrapped = wrapLine(trimmed, bodyPaint, CONTENT_WIDTH)
                    for (line in wrapped) {
                        ensureSpace(15f)
                        canvas.drawText(line, MARGIN_X, cursorY, bodyPaint)
                        cursorY += 14.5f
                    }
                }
            }
        }

        document.finishPage(page)
        return document
    }

    private fun isSectionHeading(line: String): Boolean {
        if (line.length > 60 || line.startsWith("•") || line.startsWith("-")) return false
        val letters = line.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val upperCount = letters.count { it.isUpperCase() }
        return upperCount >= (letters.length * 0.85) && !line.contains("@") && !line.contains("http")
    }

    private fun wrapLine(text: String, paint: TextPaint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return emptyList()
        if (paint.measureText(text) <= maxWidth) return listOf(text)

        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()

        for (word in words) {
            val candidate = if (currentLine.isEmpty()) word else "${currentLine} $word"
            if (paint.measureText(candidate) <= maxWidth) {
                currentLine = StringBuilder(candidate)
            } else {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine.toString())
                    currentLine = StringBuilder()
                }
                if (paint.measureText(word) <= maxWidth) {
                    currentLine.append(word)
                } else {
                    // Break extra-long token safely without cutting UTF-8 surrogate pairs
                    var start = 0
                    while (start < word.length) {
                        val count = paint.breakText(word, start, word.length, true, maxWidth, null)
                            .coerceAtLeast(1)
                        lines.add(word.substring(start, start + count))
                        start += count
                    }
                }
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }
        return lines
    }

    private fun buildSafeFileName(candidateName: String, targetRole: String): String {
        val raw = "${candidateName.ifBlank { "CV" }}_${targetRole.ifBlank { "ATS" }}_CVRadar"
        return raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .take(56)
            .trim('_')
            .ifBlank { "CVRadar_ATS_CV" }
    }
}
