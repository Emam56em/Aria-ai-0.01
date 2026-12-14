package com.example.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfToolManager {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 44f

    suspend fun generatePdfFile(
        context: Context,
        title: String,
        bodyText: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeTitle = title.trim().ifBlank { "Aegis AI Report" }.take(120)
            val safeBody = bodyText.trim().ifBlank { "No content provided." }
            val outDir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
            val slug = safeTitle.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(28)
                .ifBlank { "aegis_report" }
            val outFile = File(outDir, "${slug}_${System.currentTimeMillis()}.pdf")

            try {
                generateWithAndroidPdfDocument(safeTitle, safeBody, outFile)
            } catch (_: IllegalStateException) {
                outFile.delete()
                generateFallbackPdf14(safeTitle, safeBody, outFile)
            } catch (_: UnsatisfiedLinkError) {
                outFile.delete()
                generateFallbackPdf14(safeTitle, safeBody, outFile)
            }
            outFile
        }
    }

    private fun generateWithAndroidPdfDocument(
        safeTitle: String,
        safeBody: String,
        outFile: File,
    ) {
        val document = PdfDocument()
        try {
            val contentWidth = (PAGE_WIDTH - (MARGIN * 2)).toInt()
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(11, 18, 34)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(86, 102, 128)
                textSize = 9.5f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 11.5f
            }
            val rulePaint = Paint().apply {
                color = Color.rgb(6, 182, 212)
                strokeWidth = 1.6f
            }

            val bodyLayout = StaticLayout.Builder
                .obtain(safeBody, 0, safeBody.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .setIncludePad(true)
                .build()

            val titleLayout = StaticLayout.Builder
                .obtain(safeTitle, 0, safeTitle.length, titlePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.1f)
                .build()

            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            val footerReserve = 34f
            var lineIdx = 0
            var pageNum = 1

            while (lineIdx < bodyLayout.lineCount || pageNum == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                val page = document.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var y = MARGIN
                if (pageNum == 1) {
                    canvas.save()
                    canvas.translate(MARGIN, y)
                    titleLayout.draw(canvas)
                    canvas.restore()
                    y += titleLayout.height + 6f

                    canvas.drawText("Aegis AI  •  $timestamp", MARGIN, y + 10f, metaPaint)
                    y += 18f
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, rulePaint)
                    y += 16f
                } else {
                    canvas.drawText("$safeTitle  •  Page $pageNum", MARGIN, y + 8f, metaPaint)
                    y += 20f
                }

                val maxBottomY = PAGE_HEIGHT - MARGIN - footerReserve
                val pageStartLineIdx = lineIdx
                while (lineIdx < bodyLayout.lineCount) {
                    val lineTop = bodyLayout.getLineTop(lineIdx)
                    val lineBottom = bodyLayout.getLineBottom(lineIdx)
                    val lineHeight = (lineBottom - lineTop).toFloat().coerceAtLeast(14f)
                    if (y + lineHeight > maxBottomY && lineIdx > pageStartLineIdx) {
                        break
                    }
                    val lineStart = bodyLayout.getLineStart(lineIdx)
                    val lineEnd = bodyLayout.getLineEnd(lineIdx)
                    val lineText = safeBody.substring(lineStart, lineEnd).trimEnd('\n')
                    val baselineOffset = (bodyLayout.getLineBaseline(lineIdx) - lineTop).toFloat()
                    canvas.drawText(lineText, MARGIN, y + baselineOffset, bodyPaint)
                    y += lineHeight
                    lineIdx++
                }

                canvas.drawText(
                    "Generated by Aegis AI  •  Page $pageNum",
                    MARGIN,
                    PAGE_HEIGHT - 22f,
                    metaPaint,
                )
                document.finishPage(page)
                pageNum++
                if (lineIdx >= bodyLayout.lineCount) break
            }

            FileOutputStream(outFile).use { stream ->
                document.writeTo(stream)
            }
        } finally {
            document.close()
        }
    }

    private fun generateFallbackPdf14(
        safeTitle: String,
        safeBody: String,
        outFile: File,
    ) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val wrappedLines = buildList {
            safeBody.lines().forEach { rawLine ->
                val trimmed = rawLine.trimEnd()
                if (trimmed.isEmpty()) {
                    add("")
                } else {
                    var idx = 0
                    while (idx < trimmed.length) {
                        val end = (idx + 78).coerceAtMost(trimmed.length)
                        add(trimmed.substring(idx, end))
                        idx = end
                    }
                }
            }
        }.ifEmpty { listOf("No content provided.") }

        val linesPerPage = 42
        val pageChunks = wrappedLines.chunked(linesPerPage)

        val objects = mutableListOf<String>()
        // 1: Catalog, 2: Pages placeholder, 3: Helvetica Font
        objects += "" // index 0 unused (object 1)
        objects += "" // index 1 unused (object 2)
        objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"

        val pageObjIds = mutableListOf<Int>()
        pageChunks.forEachIndexed { pageIdx, lines ->
            val pageNum = pageIdx + 1
            val streamBuilder = StringBuilder()
            streamBuilder.append("BT\n")
            if (pageNum == 1) {
                streamBuilder.append("/F1 16 Tf\n44 790 Td\n(")
                    .append(escapePdfText(safeTitle))
                    .append(") Tj\n")
                streamBuilder.append("/F1 9 Tf\n0 -18 Td\n(")
                    .append(escapePdfText("Aegis AI - $timestamp"))
                    .append(") Tj\n")
                streamBuilder.append("/F1 11 Tf\n0 -24 Td\n")
            } else {
                streamBuilder.append("/F1 9 Tf\n44 790 Td\n(")
                    .append(escapePdfText("$safeTitle - Page $pageNum"))
                    .append(") Tj\n")
                streamBuilder.append("/F1 11 Tf\n0 -22 Td\n")
            }
            lines.forEach { line ->
                streamBuilder.append("(")
                    .append(escapePdfText(line))
                    .append(") Tj\n0 -16 Td\n")
            }
            streamBuilder.append("/F1 9 Tf\n(")
                .append(escapePdfText("Generated by Aegis AI - Page $pageNum"))
                .append(") Tj\nET\n")

            val streamBytes = streamBuilder.toString().toByteArray(Charsets.US_ASCII)
            val contentObjId = objects.size + 1
            objects += "<< /Length ${streamBytes.size} >>\nstream\n${streamBuilder}endstream"

            val pageObjId = objects.size + 1
            pageObjIds += pageObjId
            objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                "/Resources << /Font << /F1 3 0 R >> >> /Contents $contentObjId 0 R >>"
        }

        val kidsRef = pageObjIds.joinToString(" ") { "$it 0 R" }
        objects[0] = "<< /Type /Catalog /Pages 2 0 R >>"
        objects[1] = "<< /Type /Pages /Kids [ $kidsRef ] /Count ${pageObjIds.size} >>"

        val pdfBuffer = StringBuilder("%PDF-1.4\n")
        val offsets = IntArray(objects.size + 1)
        objects.forEachIndexed { idx, body ->
            val objId = idx + 1
            offsets[objId] = pdfBuffer.length
            pdfBuffer.append(objId).append(" 0 obj\n").append(body).append("\nendobj\n")
        }
        val xrefOffset = pdfBuffer.length
        pdfBuffer.append("xref\n0 ").append(objects.size + 1).append("\n")
        pdfBuffer.append("0000000000 65535 f \n")
        for (objId in 1..objects.size) {
            pdfBuffer.append(String.format(Locale.US, "%010d 00000 n \n", offsets[objId]))
        }
        pdfBuffer.append("trailer\n<< /Size ").append(objects.size + 1).append(" /Root 1 0 R >>\n")
        pdfBuffer.append("startxref\n").append(xrefOffset).append("\n%%EOF\n")

        FileOutputStream(outFile).use { stream ->
            stream.write(pdfBuffer.toString().toByteArray(Charsets.US_ASCII))
        }
    }

    private fun escapePdfText(input: String): String = buildString(input.length) {
        input.forEach { ch ->
            when {
                ch == '\\' || ch == '(' || ch == ')' -> append('\\').append(ch)
                ch.code in 32..126 -> append(ch)
                else -> append('?')
            }
        }
    }

    suspend fun generateAndSharePdf(
        context: Context,
        title: String,
        bodyText: String,
        isBn: Boolean,
    ): Result<File> {
        val result = generatePdfFile(context, title, bodyText)
        result.onSuccess { file ->
            withContext(Dispatchers.Main) {
                sharePdfFile(context, file, isBn)
            }
        }
        return result
    }

    fun sharePdfFile(context: Context, file: File, isBn: Boolean): String {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(
                sendIntent,
                if (isBn) "PDF শেয়ার বা সেভ করুন" else "Share or save PDF",
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            if (isBn) "PDF তৈরি ও শেয়ার মেনু খোলা হয়েছে।" else "PDF created and share menu opened."
        } catch (e: Exception) {
            if (isBn) "PDF শেয়ার করা যায়নি: ${e.localizedMessage.orEmpty()}"
            else "Could not share PDF: ${e.localizedMessage.orEmpty()}"
        }
    }

    fun openPdfFile(context: Context, file: File, isBn: Boolean): String {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            if (isBn) "PDF খোলা হয়েছে।" else "PDF opened."
        } catch (_: ActivityNotFoundException) {
            sharePdfFile(context, file, isBn)
        }
    }

    suspend fun renderPdfPreviewBitmaps(
        context: Context,
        uri: Uri,
        maxPages: Int = 3,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val pages = mutableListOf<Bitmap>()
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext emptyList()
        pfd.use { descriptor ->
            val renderer = PdfRenderer(descriptor)
            renderer.use { pdf ->
                val count = pdf.pageCount.coerceAtMost(maxPages.coerceAtLeast(1))
                for (index in 0 until count) {
                    pdf.openPage(index).use { page ->
                        val maxDim = 1024
                        val scale = minOf(
                            maxDim.toFloat() / page.width.coerceAtLeast(1),
                            maxDim.toFloat() / page.height.coerceAtLeast(1),
                            2.0f,
                        ).coerceAtLeast(0.5f)
                        val targetW = (page.width * scale).toInt().coerceIn(200, maxDim)
                        val targetH = (page.height * scale).toInt().coerceIn(200, maxDim)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pages += bmp
                    }
                }
            }
        }
        pages
    }
}
