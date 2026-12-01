package com.example.schoolmgmt.student

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.ExamSchedule
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore

class ExamScheduleActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam_schedule_view)
        LastSeenStore.markSeen(this, "exams")

        findViewById<Button>(R.id.hallTicketButton).setOnClickListener {
            startActivity(Intent(this, HallTicketActivity::class.java))
        }
        load()
    }

    private fun load() {
        val uid = FirebaseHelper.studentUid ?: return
        val db = FirebaseHelper.firestore
        db.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { userDoc ->
                val classId = userDoc.getString("classId") ?: ""
                if (classId.isEmpty()) {
                    findViewById<TextView>(R.id.examNameText).text = "No class assigned to your account"
                    return@addOnSuccessListener
                }
                db.collection(FirebaseHelper.COL_EXAM_SCHEDULES).document(classId).get()
                    .addOnSuccessListener { doc ->
                        val schedule = doc.toObject(ExamSchedule::class.java)
                        if (schedule == null) {
                            findViewById<TextView>(R.id.examNameText).text = "No exam schedule posted yet"
                        } else {
                            render(schedule)
                        }
                    }
            }
    }

    private fun render(schedule: ExamSchedule) {
        findViewById<TextView>(R.id.examNameText).text = schedule.examName
        findViewById<TextView>(R.id.instructionsText).text =
            if (schedule.instructions.isNotEmpty()) "Instructions:\n${schedule.instructions}" else ""
        findViewById<View>(R.id.hallTicketButton).visibility = View.VISIBLE

        val table = findViewById<LinearLayout>(R.id.tableContainer)
        table.removeAllViews()
        table.addView(makeRow("Date", "Subject", "Time", header = true))
        for (e in schedule.exams) table.addView(makeRow(e.date, e.subject, e.time, header = false))
    }

    private fun makeRow(date: String, subject: String, time: String, header: Boolean): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(6), dp(10), dp(6), dp(10))
        if (header) row.setBackgroundColor(0xFFE0E0E0.toInt())

        fun cell(text: String, weight: Float): TextView {
            val tv = TextView(this)
            tv.text = text
            tv.textSize = 13f
            if (header) tv.setTypeface(null, Typeface.BOLD)
            tv.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
            return tv
        }
        row.addView(cell(date, 1.2f))
        row.addView(cell(subject, 1.4f))
        row.addView(cell(time, 1f))
        return row
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}