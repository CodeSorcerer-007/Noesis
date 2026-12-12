package com.noesis.privacylens.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.noesis.privacylens.domain.logic.ExportedPrivacyReport
import com.noesis.privacylens.domain.logic.ReportFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    JSON("json", "application/json", "JSON"),
    TEXT("txt", "text/plain", "Plain Text"),
    PDF("pdf", "application/pdf", "PDF")
}

@Singleton
class ReportExporter @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    suspend fun exportToUri(
        uri: Uri,
        report: ExportedPrivacyReport,
        format: ExportFormat
    ) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            when (format) {
                ExportFormat.JSON -> out.write(ReportFormatter.toJson(report).toByteArray(Charsets.UTF_8))
                ExportFormat.TEXT -> out.write(ReportFormatter.toHumanText(report).toByteArray(Charsets.UTF_8))
                ExportFormat.PDF -> writePdf(report, out)
            }
        } ?: error("Could not open output destination")
    }

    suspend fun writeTempExportForShare(
        report: ExportedPrivacyReport,
        format: ExportFormat
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "noesis-privacy-report.${format.extension}")
        FileOutputStream(file).use { out ->
            when (format) {
                ExportFormat.JSON -> out.write(ReportFormatter.toJson(report).toByteArray(Charsets.UTF_8))
                ExportFormat.TEXT -> out.write(ReportFormatter.toHumanText(report).toByteArray(Charsets.UTF_8))
                ExportFormat.PDF -> writePdf(report, out)
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun clearCachedExports() {
        runCatching {
            File(context.cacheDir, "exports").deleteRecursively()
        }
    }

    private fun writePdf(report: ExportedPrivacyReport, outputStream: java.io.OutputStream) {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val maxLineWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 16f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }

        val lines = ReportFormatter.toHumanText(report)
            .lines()
            .flatMap { wrapLine(it, bodyPaint, maxLineWidth) }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = margin + 16f
        page.canvas.drawText("Noesis · Local Privacy Audit Report", margin, y, titlePaint)
        y += 24f

        for (line in lines) {
            if (y > pageHeight - margin) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                y = margin + 12f
            }
            page.canvas.drawText(line, margin, y, bodyPaint)
            y += 14.5f
        }
        document.finishPage(page)

        try {
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun wrapLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val result = mutableListOf<String>()
        var remaining = text
        while (remaining.isNotEmpty()) {
            val count = paint.breakText(remaining, true, maxWidth, null)
            if (count <= 0) break
            val slice = remaining.substring(0, count)
            val breakAt = if (count < remaining.length) {
                slice.lastIndexOf(' ').takeIf { it > 0 } ?: count
            } else {
                count
            }
            result += remaining.substring(0, breakAt).trimEnd()
            remaining = remaining.substring(breakAt).trimStart()
        }
        return result
    }
}
