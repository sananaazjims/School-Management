package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.ExamEntry
import com.example.schoolmgmt.model.ExamSchedule
import com.example.schoolmgmt.util.FirebaseHelper

class ExamScheduleEditActivity : AppCompatActivity() {

    private class RowViews(val root: View, val subject: EditText, val date: EditText, val time: EditText)

    private lateinit var examNameField: EditText
    private lateinit var instructionsField: EditText
    private lateinit var rowsContainer: LinearLayout
    private lateinit var saveButton: Button

    private val rows = mutableListOf<RowViews>()
    private var teacherClassId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam_schedule_edit)

        examNameField = findViewById(R.id.examNameField)
        instructionsField = findViewById(R.id.instructionsField)
        rowsContainer = findViewById(R.id.rowsContainer)
        saveButton = findViewById(R.id.saveButton)

        findViewById<Button>(R.id.addRowButton).setOnClickListener { addRow(null) }
        saveButton.setOnClickListener { saveSchedule() }

        loadTeacherClassThenSchedule()
    }

    private fun loadTeacherClassThenSchedule() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val classId = doc.getString("classId") ?: ""
                if (!isClassTeacher || classId.isEmpty()) {
                    Toast.makeText(this, "Only the class teacher can post the exam schedule", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }
                teacherClassId = classId
                loadExisting()
            }
    }

    private fun loadExisting() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_EXAM_SCHEDULES)
            .document(teacherClassId)
            .get()
            .addOnSuccessListener { doc ->
                val schedule = doc.toObject(ExamSchedule::class.java)
                if (schedule != null) {
                    examNameField.setText(schedule.examName)
                    instructionsField.setText(schedule.instructions)
                    schedule.exams.forEach { addRow(it) }
                }
                if (rows.isEmpty()) addRow(null)
            }
    }

    private fun addRow(entry: ExamEntry?) {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(0, dp(12), 0, dp(4))

        val subject = EditText(this)
        subject.hint = "Subject"
        subject.setText(entry?.subject ?: "")

        val line = LinearLayout(this)
        line.orientation = LinearLayout.HORIZONTAL

        val date = EditText(this)
        date.hint = "Date (YYYY-MM-DD)"
        date.setText(entry?.date ?: "")
        date.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val time = EditText(this)
        time.hint = "Time (9:00-12:00)"
        time.setText(entry?.time ?: "")
        time.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        line.addView(date)
        line.addView(time)

        val remove = Button(this)
        remove.text = "Remove"
        remove.setOnClickListener {
            rowsContainer.removeView(root)
            rows.removeAll { it.root === root }
        }

        root.addView(subject)
        root.addView(line)
        root.addView(remove)
        rowsContainer.addView(root)
        rows.add(RowViews(root, subject, date, time))
    }

    private fun saveSchedule() {
        val examName = examNameField.text.toString().trim()
        val entries = rows.map {
            ExamEntry(
                subject = it.subject.text.toString().trim(),
                date = it.date.text.toString().trim(),
                time = it.time.text.toString().trim()
            )
        }.filter { it.subject.isNotEmpty() && it.date.isNotEmpty() }
            .sortedBy { it.date }

        if (examName.isEmpty() || entries.isEmpty()) {
            Toast.makeText(this, "Enter the exam name and at least one subject with a date", Toast.LENGTH_LONG).show()
            return
        }

        saveButton.isEnabled = false
        val schedule = ExamSchedule(
            classId = teacherClassId,
            examName = examName,
            instructions = instructionsField.text.toString().trim(),
            exams = entries,
            updatedBy = FirebaseHelper.auth.currentUser?.email ?: "teacher"
        )

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_EXAM_SCHEDULES)
            .document(teacherClassId)
            .set(schedule)
            .addOnSuccessListener {
                saveButton.isEnabled = true
                Toast.makeText(this, "Exam schedule published", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}