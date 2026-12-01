package com.example.schoolmgmt.student

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Mark
import com.example.schoolmgmt.util.FileShare
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.PdfBuilders
import com.example.schoolmgmt.util.SchoolInfo

class ProgressReportActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout
    private lateinit var downloadButton: Button

    private var studentName = ""
    private var classId = ""
    private var rollNo = ""
    private var admissionNo = ""
    private var currentByExam: Map<String, List<Mark>> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_progress_report)
        container = findViewById(R.id.reportContainer)
        downloadButton = findViewById(R.id.downloadButton)
        downloadButton.setOnClickListener { downloadPdf() }
        loadReport()
    }

    private fun loadReport() {
        val uid = FirebaseHelper.studentUid ?: return
        val db = FirebaseHelper.firestore

        db.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                studentName = doc.getString("name") ?: ""
                rollNo = doc.getString("rollNo") ?: ""
                admissionNo = doc.getString("admissionNo") ?: ""
                classId = doc.getString("classId") ?: ""
                val rollPart = if (rollNo.isNotEmpty()) " ($rollNo)" else ""
                findViewById<TextView>(R.id.studentInfoText).text = "$studentName$rollPart  •  Class $classId"
            }

        db.collection(FirebaseHelper.COL_MARKS).document(uid).collection("subjects")
            .get()
            .addOnSuccessListener { snapshot ->
                // Oldest first, so exams appear in the order they were uploaded
                val entries = snapshot.documents.mapNotNull { d ->
                    val mark = d.toObject(Mark::class.java) ?: return@mapNotNull null
                    Pair(mark, d.getLong("timestamp") ?: 0L)
                }.sortedBy { it.second }

                val byExam = LinkedHashMap<String, MutableList<Mark>>()
                for ((mark, _) in entries) byExam.getOrPut(mark.examType) { mutableListOf() }.add(mark)

                currentByExam = byExam
                downloadButton.visibility = if (byExam.isEmpty()) View.GONE else View.VISIBLE
                render(byExam)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun downloadPdf() {
        SchoolInfo.loadName { school ->
            try {
                val file = PdfBuilders.buildReportCard(
                    this, school, studentName, classId, rollNo, admissionNo, currentByExam
                )
                FileShare.share(this, file, "application/pdf", "Share report card")
            } catch (e: Exception) {
                Toast.makeText(this, "Could not create the PDF: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun render(byExam: Map<String, List<Mark>>) {
        container.removeAllViews()
        if (byExam.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No marks uploaded yet"
            container.addView(tv)
            return
        }

        for ((exam, marks) in byExam) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.tile_bg)
            card.elevation = dp(3).toFloat()
            card.setPadding(dp(14), dp(14), dp(14), dp(14))
            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            cardParams.setMargins(0, 0, 0, dp(14))
            card.layoutParams = cardParams

            val title = TextView(this)
            title.text = exam
            title.textSize = 16f
            title.setTypeface(null, Typeface.BOLD)
            card.addView(title)

            for (mark in marks.sortedBy { it.subject }) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.setPadding(0, dp(8), 0, 0)

                val subject = TextView(this)
                subject.text = mark.subject
                subject.textSize = 14f
                subject.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

                val score = TextView(this)
                score.text = "${PdfBuilders.fmt(mark.score)} / ${PdfBuilders.fmt(mark.maxScore)}"
                score.textSize = 14f

                row.addView(subject)
                row.addView(score)
                card.addView(row)
            }

            val got = marks.sumOf { it.score }
            val max = marks.sumOf { it.maxScore }
            val pct = if (max > 0) got * 100 / max else 0.0

            val summary = TextView(this)
            summary.text = "Total ${PdfBuilders.fmt(got)} / ${PdfBuilders.fmt(max)}   •   ${"%.1f".format(pct)}%   •   Grade ${PdfBuilders.gradeFor(pct)}"
            summary.textSize = 14f
            summary.setTypeface(null, Typeface.BOLD)
            summary.setTextColor(if (pct >= 40) Color.parseColor("#2E7D32") else Color.parseColor("#C62828"))
            summary.setPadding(0, dp(12), 0, 0)
            card.addView(summary)

            container.addView(card)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}