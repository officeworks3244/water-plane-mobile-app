package com.example.utils

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.models.OwnerCalculations
import java.io.OutputStream

/**
 * Exports real Firebase-backed reports to native PDF (PdfDocument) and Excel-compatible UTF-8 BOM CSV
 * via Storage Access Framework (zero extra storage permissions needed).
 */
object OwnerExportUtils {

  fun buildCsvBytes(headers: List<String>, rows: List<List<Any?>>): ByteArray {
    val sb = StringBuilder()
    // UTF-8 BOM so Microsoft Excel detects Unicode (including Urdu) automatically
    sb.append('\uFEFF')
    sb.append(headers.joinToString(",") { OwnerCalculations.csvEscape(it) }).append('\n')
    for (row in rows) {
      sb.append(row.joinToString(",") { OwnerCalculations.csvEscape(it) }).append('\n')
    }
    return sb.toString().toByteArray(Charsets.UTF_8)
  }

  fun writeCsvToUri(
    context: Context,
    uri: Uri,
    headers: List<String>,
    rows: List<List<Any?>>,
  ): Result<Unit> = runCatching {
    val bytes = buildCsvBytes(headers, rows)
    context.contentResolver.openOutputStream(uri)?.use { out: OutputStream ->
      out.write(bytes)
      out.flush()
    } ?: error("Unable to open selected file for writing.")
  }

  fun writePdfToUri(
    context: Context,
    uri: Uri,
    reportTitle: String,
    subtitle: String,
    sections: List<Pair<String, List<String>>>,
  ): Result<Unit> = runCatching {
    val pdf = PdfDocument()
    val pageWidth = 595 // A4 pt
    val pageHeight = 842
    val margin = 36f
    val lineHeight = 16f

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(22, 119, 210)
      textSize = 18f
      isFakeBoldText = true
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.DKGRAY
      textSize = 10f
    }
    val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(23, 43, 77)
      textSize = 13f
      isFakeBoldText = true
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 10f
    }
    val linePaint = Paint().apply {
      color = Color.LTGRAY
      strokeWidth = 1f
    }

    var pageNum = 1
    var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
    var page = pdf.startPage(pageInfo)
    var canvas = page.canvas
    var y = margin + 12f

    canvas.drawText("The Mineral Water Shop", margin, y, subPaint)
    y += 22f
    canvas.drawText(reportTitle, margin, y, titlePaint)
    y += 18f
    canvas.drawText(subtitle, margin, y, subPaint)
    y += 12f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
    y += 20f

    fun ensureSpace(needed: Float) {
      if (y + needed > pageHeight - margin) {
        pdf.finishPage(page)
        pageNum += 1
        pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        page = pdf.startPage(pageInfo)
        canvas = page.canvas
        y = margin + 12f
        canvas.drawText("$reportTitle (Page $pageNum)", margin, y, subPaint)
        y += 20f
      }
    }

    for ((heading, lines) in sections) {
      ensureSpace(32f)
      canvas.drawText(heading, margin, y, sectionPaint)
      y += 18f
      if (lines.isEmpty()) {
        ensureSpace(lineHeight)
        canvas.drawText("No records available.", margin + 8f, y, subPaint)
        y += lineHeight
      } else {
        for (line in lines) {
          val wrapped = wrapText(line, maxChars = 90)
          for (chunk in wrapped) {
            ensureSpace(lineHeight)
            canvas.drawText(chunk, margin + 8f, y, bodyPaint)
            y += lineHeight
          }
        }
      }
      y += 12f
    }

    pdf.finishPage(page)
    context.contentResolver.openOutputStream(uri)?.use { out ->
      pdf.writeTo(out)
      out.flush()
    } ?: error("Unable to open selected PDF file for writing.")
    pdf.close()
  }

  private fun wrapText(text: String, maxChars: Int): List<String> {
    if (text.length <= maxChars) return listOf(text)
    val words = text.split(" ")
    val result = mutableListOf<String>()
    var current = StringBuilder()
    for (w in words) {
      if (current.isEmpty()) {
        current.append(w)
      } else if (current.length + 1 + w.length <= maxChars) {
        current.append(' ').append(w)
      } else {
        result.add(current.toString())
        current = StringBuilder(w)
      }
    }
    if (current.isNotEmpty()) result.add(current.toString())
    return result
  }
}
