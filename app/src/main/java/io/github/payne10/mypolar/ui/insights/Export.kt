package io.github.payne10.mypolar.ui.insights

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import io.github.payne10.mypolar.data.MoodEntry
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun buildCsv(entries: List<MoodEntry>): String {
    val sb = StringBuilder()
    sb.appendLine("date,mood,energy,anxiety,irritability,sleep_hours,note")
    val fmt = DateTimeFormatter.ISO_LOCAL_DATE
    for (e in entries.sortedBy { it.date }) {
        val date = LocalDate.ofEpochDay(e.date).format(fmt)
        sb.appendLine("$date,${e.mood},${e.energy},${e.anxiety},${e.irritability},${e.sleepHours},${csvField(e.note)}")
    }
    return sb.toString()
}

/**
 * RFC 4180 quoting so a note containing commas, quotes, or newlines stays in one column.
 * The leading apostrophe keeps spreadsheets from treating a note that begins with =, +, -
 * or @ as a formula.
 */
private fun csvField(value: String): String = "\"'${value.replace("\"", "\"\"")}\""

/** Export files live in a dedicated directory so the FileProvider does not expose the whole cache. */
fun exportDir(context: Context): File = File(context.cacheDir, "exports").apply { mkdirs() }

fun exportCsv(context: Context, entries: List<MoodEntry>) {
    val file = File(exportDir(context), "mypolar_export.csv")
    file.writeText(buildCsv(entries))
    shareFile(context, file, "text/csv", "Export CSV")
}

fun buildPdf(context: Context, entries: List<MoodEntry>): File {
    val doc = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 40f
    var pageNumber = 1
    var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    val titlePaint = Paint().apply { textSize = 18f; color = Color.BLACK; isFakeBoldText = true; isAntiAlias = true }
    val bodyPaint = Paint().apply { textSize = 11f; color = Color.BLACK; isAntiAlias = true }
    val headerPaint = Paint().apply { textSize = 11f; color = Color.BLACK; isFakeBoldText = true; isAntiAlias = true }
    var y = margin + 20f

    fun newPage() {
        doc.finishPage(page)
        pageNumber++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page.canvas
        y = margin + 20f
    }

    canvas.drawText("MyPolar mood export", margin, y, titlePaint); y += 24f
    canvas.drawText(
        "Generated ${LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))}",
        margin, y, bodyPaint,
    ); y += 16f
    canvas.drawText("Entries: ${entries.size}", margin, y, bodyPaint); y += 16f
    canvas.drawText(
        "Average mood: ${String.format(Locale.getDefault(), "%+.2f", InsightsViewModel.averageMood(entries))}",
        margin, y, bodyPaint,
    ); y += 16f
    canvas.drawText(
        "Average sleep: ${String.format(Locale.getDefault(), "%.1f h", InsightsViewModel.averageSleep(entries))}",
        margin, y, bodyPaint,
    ); y += 24f

    val xPositions = listOf(margin, margin + 78f, margin + 124f, margin + 164f, margin + 204f, margin + 244f, margin + 284f)
    val headers = listOf("Date", "Mood", "Energy", "Anx", "Irr", "Sleep", "Note")
    headers.forEachIndexed { i, c -> canvas.drawText(c, xPositions[i], y, headerPaint) }
    y += 14f
    canvas.drawLine(margin, y, pageWidth - margin, y, bodyPaint); y += 6f

    val rowFmt = DateTimeFormatter.ofPattern("d MMM yy", Locale.getDefault())
    for (e in entries.sortedBy { it.date }) {
        if (y > pageHeight - margin - 20f) newPage()
        val row = listOf(
            LocalDate.ofEpochDay(e.date).format(rowFmt),
            MoodEntry.MOOD_LABELS[e.mood] ?: e.mood.toString(),
            MoodEntry.ENERGY_LABELS.getOrElse(e.energy - 1) { "?" },
            MoodEntry.LEVEL_LABELS.getOrElse(e.anxiety) { "?" },
            MoodEntry.LEVEL_LABELS.getOrElse(e.irritability) { "?" },
            String.format(Locale.getDefault(), "%.1f", e.sleepHours.coerceIn(0f, 24f)),
            e.note.take(34),
        )
        row.forEachIndexed { i, v -> canvas.drawText(v, xPositions[i], y, bodyPaint) }
        y += 14f
    }

    doc.finishPage(page)
    val file = File(exportDir(context), "mypolar_export.pdf")
    FileOutputStream(file).use { doc.writeTo(it) }
    doc.close()
    return file
}

fun exportPdf(context: Context, entries: List<MoodEntry>) {
    val file = buildPdf(context, entries)
    shareFile(context, file, "application/pdf", "Export PDF")
}

private fun shareFile(context: Context, file: File, mime: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
