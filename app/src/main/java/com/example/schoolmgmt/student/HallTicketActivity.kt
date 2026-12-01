package com.example.schoolmgmt.student

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.ExamSchedule
import com.example.schoolmgmt.util.FirebaseHelper

class HallTicketActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout
    private var shareText = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hall_ticket)
        container = findViewById(R.id.ticketContainer)

        findViewById<Button>(R.id.shareButton).setOnClickListener {
            val send = Intent(Intent.ACTION_SEND)
            send.type = "text/plain"
            send.putExtra(Intent.EXTRA_TEXT, shareText)
            startActivity(Intent.createChooser(send, "Share hall ticket"))
        }
        load()
    }

    private fun load() {
        val uid = FirebaseHelper.studentUid ?: return
        val db = FirebaseHelper.firestore

        db.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { userDoc ->
                val name = userDoc.getString("name") ?: ""
                val roll = userDoc.getString("rollNo") ?: ""
                val admission = userDoc.getString("admissionNo") ?: ""
                val dob = userDoc.getString("dob") ?: ""
                val classId = userDoc.getString("classId") ?: ""

                db.collection(FirebaseHelper.COL_EXAM_SCHEDULES).document(classId).get()
                    .addOnSuccessListener { doc ->
                        val schedule = doc.toObject(ExamSchedule::class.java)
                        if (schedule == null) {
                            Toast.makeText(this, "No exam schedule posted yet", Toast.LENGTH_LONG).show()
                            finish()
                            return@addOnSuccessListener
                        }
                        build(schedule, name, roll, admission, dob, classId)
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun build(schedule: ExamSchedule, name: String, roll: String, admission: String, dob: String, classId: String) {
        container.removeAllViews()

        addLine(StudentDashboardActivity.SCHOOL_NAME, 18f, bold = true, center = true)
        addLine("HALL TICKET", 16f, bold = true, center = true, topPad = 4)
        addLine(schedule.examName, 14f, bold = false, center = true, topPad = 2)

        addLine("Name: $name", 14f, bold = true, topPad = 18)
        if (roll.isNotEmpty()) addLine("Roll No: $roll", 14f)
        if (admission.isNotEmpty()) addLine("Admission No: $admission", 14f)
        if (dob.isNotEmpty()) addLine("Date of Birth: $dob", 14f)
        addLine("Class: $classId", 14f)

        addLine("Exam Schedule", 14f, bold = true, topPad = 18)
        val sb = StringBuilder()
        sb.append("${StudentDashboardActivity.SCHOOL_NAME}\nHALL TICKET - ${schedule.examName}\n")
        sb.append("Name: $name\nClass: $classId\n")
        if (roll.isNotEmpty()) sb.append("Roll No: $roll\n")
        if (admission.isNotEmpty()) sb.append("Admission No: $admission\n")
        sb.append("\nSchedule:\n")

        for (e in schedule.exams) {
            addLine("${e.date}   ${e.subject}   ${e.time}", 13f, topPad = 6)
            sb.append("${e.date}  ${e.subject}  ${e.time}\n")
        }

        if (schedule.instructions.isNotEmpty()) {
            addLine("Instructions", 14f, bold = true, topPad = 18)
            addLine(schedule.instructions, 13f)
            sb.append("\nInstructions:\n${schedule.instructions}\n")
        }

        shareText = sb.toString()
        findViewById<View>(R.id.shareButton).visibility = View.VISIBLE
    }

    private fun addLine(text: String, size: Float, bold: Boolean = false, center: Boolean = false, topPad: Int = 4) {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = size
        if (bold) tv.setTypeface(null, Typeface.BOLD)
        if (center) tv.gravity = Gravity.CENTER
        tv.setPadding(0, (topPad * resources.displayMetrics.density).toInt(), 0, 0)
        container.addView(tv)
    }
}