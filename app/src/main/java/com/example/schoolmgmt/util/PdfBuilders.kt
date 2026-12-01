package com.example.schoolmgmt.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.schoolmgmt.model.FeePayment
import com.example.schoolmgmt.model.Mark
import com.example.schoolmgmt.student.StudentDashboardActivity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A tiny A4 PDF writer: text, tables, dividers, signature lines. New pages are added automatically. */
class PdfWriter {
    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 40f
    private val contentWidth = pageWidth - 2 * margin
    private val document = PdfDocument()
    private var page: PdfDocument.Page? = null
    private lateinit var canvas: Canvas
    private var pageNumber = 0
    private var y = margin
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init { newPage() }

    private fun newPage() {
        page?.let { document.finishPage(it) }
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        val p = document.startPage(info)
        page = p
        canvas = p.canvas
        y = margin
    }

    private fun ensureSpace(height: Float) {
        if (y + height > pageHeight - margin) newPage()
    }

    private fun setup(size: Float, bold: Boolean, color: Int) {
        paint.textSize = size
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.color = color
        paint.style = Paint.Style.FILL
    }

    private fun wrap(text: String, width: Float): List<String> {
        val lines = mutableListOf<String>()
        for (paragraph in text.split("\n")) {
            var rest = paragraph
            if (rest.isEmpty()) { lines.add(""); continue }
            while (rest.isNotEmpty()) {
                var count = paint.breakText(rest, true, width, null)
                if (count <= 0) count = 1
                if (count < rest.length && rest[count] != ' ') {
                    val space = rest.lastIndexOf(' ', count)
                    if (space > 0) count = space
                }
                lines.add(rest.substring(0, count).trimEnd())
                rest = rest.substring(count).trimStart()
            }
        }
        return lines
    }

    private fun fit(text: String, width: Float): String {
        if (paint.measureText(text) <= width) return text
        val count = paint.breakText(text, true, width - paint.measureText("…"), null)
        return text.substring(0, maxOf(0, count)) + "…"
    }

    fun text(
        text: String, size: Float = 12f, bold: Boolean = false, color: Int = Color.BLACK,
        center: Boolean = false, spaceAfter: Float = 4f
    ) {
        setup(size, bold, color)
        val lineHeight = size * 1.3f
        for (line in wrap(text, contentWidth)) {
            ensureSpace(lineHeight)
            val x = if (center) margin + (contentWidth - paint.measureText(line)) / 2 else margin
            canvas.drawText(line, x, y + size, paint)
            y += lineHeight
        }
        y += spaceAfter
    }

    fun space(height: Float) { y += height }

    fun divider() {
        ensureSpace(10f)
        paint.color = Color.LTGRAY
        paint.strokeWidth = 1f
        canvas.drawLine(margin, y + 3, margin + contentWidth, y + 3, paint)
        y += 10f
    }

    fun keyValue(label: String, value: String, size: Float = 12f) {
        val lineHeight = size * 1.5f
        ensureSpace(lineHeight)
        setup(size, true, Color.DKGRAY)
        canvas.drawText(label, margin, y + size, paint)
        setup(size, false, Color.BLACK)
        canvas.drawText(fit(value, contentWidth - 130f), margin + 130f, y + size, paint)
        y += lineHeight
    }

    fun table(
        headers: List<String>, rows: List<List<String>>, weights: List<Float>,
        rightAligned: Set<Int> = emptySet(), size: Float = 11f, boldLastRow: Boolean = false
    ) {
        val total = weights.sum()
        val widths = weights.map { it / total * contentWidth }
        val rowHeight = size * 2.1f

        fun drawRow(cells: List<String>, header: Boolean, boldRow: Boolean) {
            ensureSpace(rowHeight)
            val top = y
            if (header) {
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#E3F2FD")
                canvas.drawRect(margin, top, margin + contentWidth, top + rowHeight, paint)
            }
            setup(size, header || boldRow, Color.BLACK)
            var x = margin
            for ((i, cell) in cells.withIndex()) {
                val w = widths[i]
                val fitted = fit(cell, w - 10f)
                val tx = if (i in rightAligned) x + w - 5f - paint.measureText(fitted) else x + 5f
                canvas.drawText(fitted, tx, top + rowHeight / 2f + size / 3f, paint)
                x += w
            }
            paint.color = Color.LTGRAY
            paint.strokeWidth = 0.8f
            canvas.drawLine(margin, top + rowHeight, margin + contentWidth, top + rowHeight, paint)
            y += rowHeight
        }

        drawRow(headers, true, false)
        rows.forEachIndexed { index, cells -> drawRow(cells, false, boldLastRow && index == rows.lastIndex) }
        y += 6f
    }

    fun signatures(vararg labels: String) {
        ensureSpace(80f)
        y += 44f
        setup(10f, false, Color.DKGRAY)
        val colWidth = contentWidth / labels.size
        labels.forEachIndexed { i, label ->
            val x0 = margin + i * colWidth + 10f
            val x1 = margin + (i + 1) * colWidth - 10f
            canvas.drawLine(x0, y, x1, y, paint)
            canvas.drawText(label, x0 + ((x1 - x0) - paint.measureText(label)) / 2, y + 14f, paint)
        }
        y += 30f
    }

    fun finish(file: File): File {
        page?.let { document.finishPage(it) }
        page = null
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()
        return file
    }
}

object FileShare {
    fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun share(context: Context, file: File, mime: String, chooserTitle: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND)
            intent.type = mime
            intent.putExtra(Intent.EXTRA_STREAM, uri)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            Toast.makeText(context, "Could not share the file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}

object SchoolInfo {
    /** The school name saved in About School, or the default name if none is saved yet. */
    fun loadName(onResult: (String) -> Unit) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SCHOOL).document("info").get()
            .addOnSuccessListener { doc ->
                onResult(doc.getString("name")?.ifBlank { null } ?: StudentDashboardActivity.SCHOOL_NAME)
            }
            .addOnFailureListener { onResult(StudentDashboardActivity.SCHOOL_NAME) }
    }
}

object PdfBuilders {
    private val blue = Color.parseColor("#0D47A1")
    private val grey = Color.parseColor("#607D8B")

    fun money(value: Double): String =
        "₹" + if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)

    fun fmt(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.1f", value)

    // Change these boundaries to match your school's grading scale
    fun gradeFor(percent: Double): String = when {
        percent >= 90 -> "A+"
        percent >= 80 -> "A"
        percent >= 70 -> "B+"
        percent >= 60 -> "B"
        percent >= 50 -> "C"
        percent >= 40 -> "D"
        else -> "F"
    }

    private fun safeName(s: String) = s.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifEmpty { "file" }

    fun buildReportCard(
        context: Context, schoolName: String, studentName: String, classId: String,
        rollNo: String, admissionNo: String, byExam: Map<String, List<Mark>>
    ): File {
        val pdf = PdfWriter()
        pdf.text(schoolName, 20f, true, blue, center = true, spaceAfter = 2f)
        pdf.text("REPORT CARD", 14f, true, grey, center = true, spaceAfter = 10f)
        pdf.divider()
        pdf.keyValue("Student", studentName)
        pdf.keyValue("Class", classId)
        if (rollNo.isNotEmpty()) pdf.keyValue("Roll No", rollNo)
        if (admissionNo.isNotEmpty()) pdf.keyValue("Admission No", admissionNo)
        pdf.divider()

        if (byExam.isEmpty()) pdf.text("No marks have been uploaded yet.", 12f)

        for ((exam, marks) in byExam) {
            pdf.space(6f)
            pdf.text(exam, 14f, true, Color.parseColor("#1565C0"), spaceAfter = 4f)

            val got = marks.sumOf { it.score }
            val max = marks.sumOf { it.maxScore }
            val pct = if (max > 0) got * 100 / max else 0.0

            val rows = marks.sortedBy { it.subject }.map { m ->
                val p = if (m.maxScore > 0) m.score * 100 / m.maxScore else 0.0
                listOf(m.subject, fmt(m.score), fmt(m.maxScore), String.format(Locale.US, "%.1f%%", p))
            } + listOf(listOf("Total", fmt(got), fmt(max), String.format(Locale.US, "%.1f%%", pct)))

            pdf.table(
                listOf("Subject", "Marks", "Out of", "Percent"), rows,
                listOf(3f, 1.2f, 1.2f, 1.3f), rightAligned = setOf(1, 2, 3), boldLastRow = true
            )
            pdf.text(
                "Grade: ${gradeFor(pct)}     Result: ${if (pct >= 40) "Pass" else "Needs improvement"}",
                12f, true, if (pct >= 40) Color.parseColor("#2E7D32") else Color.parseColor("#C62828")
            )
        }

        pdf.signatures("Class Teacher", "Parent", "Principal")
        pdf.text(
            "Generated on " + SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date()),
            9f, false, grey, center = true
        )
        return pdf.finish(File(FileShare.exportsDir(context), "Report_Card_${safeName(studentName)}.pdf"))
    }

    fun buildReceipt(
        context: Context, schoolName: String, studentName: String, classId: String,
        rollNo: String, admissionNo: String, receiptNo: String, date: String,
        amount: Double, note: String, totalFee: Double, paidTillNow: Double
    ): File {
        val pdf = PdfWriter()
        pdf.text(schoolName, 20f, true, blue, center = true, spaceAfter = 2f)
        pdf.text("FEE RECEIPT", 14f, true, grey, center = true, spaceAfter = 10f)
        pdf.divider()
        pdf.keyValue("Receipt No", receiptNo)
        pdf.keyValue("Date", DateUtil.pretty(date))
        pdf.divider()
        pdf.keyValue("Student", studentName)
        pdf.keyValue("Class", classId)
        if (rollNo.isNotEmpty()) pdf.keyValue("Roll No", rollNo)
        if (admissionNo.isNotEmpty()) pdf.keyValue("Admission No", admissionNo)
        pdf.divider()

        pdf.text("Amount received", 12f, false, grey, spaceAfter = 0f)
        pdf.text(money(amount), 28f, true, Color.parseColor("#2E7D32"), spaceAfter = 6f)
        if (note.isNotEmpty()) pdf.keyValue("Towards", note)
        pdf.space(8f)

        pdf.table(
            listOf("Fee summary", "Amount"),
            listOf(
                listOf("Total fee", money(totalFee)),
                listOf("Paid till this receipt", money(paidTillNow)),
                listOf("Balance due", money(maxOf(0.0, totalFee - paidTillNow)))
            ),
            listOf(3f, 1.5f), rightAligned = setOf(1), boldLastRow = true
        )

        pdf.signatures("Received by", "Authorised signatory")
        pdf.text("This is a computer-generated receipt.", 9f, false, grey, center = true)
        return pdf.finish(File(FileShare.exportsDir(context), "Receipt_${safeName(receiptNo)}.pdf"))
    }
}

object ReceiptHelper {
    fun receiptNo(payment: FeePayment): String =
        "R" + SimpleDateFormat("yyMMdd", Locale.US).format(Date(payment.timestamp)) +
                "-" + payment.paymentId.takeLast(4).uppercase()

    fun share(
        activity: Activity, studentName: String, classId: String, rollNo: String, admissionNo: String,
        payment: FeePayment, allPayments: List<FeePayment>, totalFee: Double
    ) {
        SchoolInfo.loadName { school ->
            try {
                val paidTill = allPayments.filter { it.timestamp <= payment.timestamp }.sumOf { it.amount }
                val file = PdfBuilders.buildReceipt(
                    activity, school, studentName, classId, rollNo, admissionNo,
                    receiptNo(payment), payment.date, payment.amount, payment.note, totalFee, paidTill
                )
                FileShare.share(activity, file, "application/pdf", "Share receipt")
            } catch (e: Exception) {
                Toast.makeText(activity, "Could not create the receipt: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}