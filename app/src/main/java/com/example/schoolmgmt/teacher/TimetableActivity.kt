package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Timetable
import com.example.schoolmgmt.util.FirebaseHelper

class TimetableActivity : AppCompatActivity() {

    private val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    private lateinit var viewModeLayout: LinearLayout
    private lateinit var editModeLayout: LinearLayout
    private lateinit var editButton: Button
    private lateinit var saveButton: Button
    private lateinit var displayViews: Map<String, TextView>
    private lateinit var fieldViews: Map<String, EditText>

    private var teacherClassId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_timetable)

        viewModeLayout = findViewById(R.id.viewModeLayout)
        editModeLayout = findViewById(R.id.editModeLayout)
        editButton = findViewById(R.id.editButton)
        saveButton = findViewById(R.id.saveButton)

        displayViews = mapOf(
            "Monday" to findViewById(R.id.mondayDisplay),
            "Tuesday" to findViewById(R.id.tuesdayDisplay),
            "Wednesday" to findViewById(R.id.wednesdayDisplay),
            "Thursday" to findViewById(R.id.thursdayDisplay),
            "Friday" to findViewById(R.id.fridayDisplay),
            "Saturday" to findViewById(R.id.saturdayDisplay),
            "Sunday" to findViewById(R.id.sundayDisplay)
        )

        fieldViews = mapOf(
            "Monday" to findViewById(R.id.mondayField),
            "Tuesday" to findViewById(R.id.tuesdayField),
            "Wednesday" to findViewById(R.id.wednesdayField),
            "Thursday" to findViewById(R.id.thursdayField),
            "Friday" to findViewById(R.id.fridayField),
            "Saturday" to findViewById(R.id.saturdayField),
            "Sunday" to findViewById(R.id.sundayField)
        )

        editButton.setOnClickListener { enterEditMode() }
        saveButton.setOnClickListener { saveTimetable() }

        loadTeacherClassThenTimetable()
    }

    private fun loadTeacherClassThenTimetable() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val classId = doc.getString("classId") ?: ""

                if (!isClassTeacher || classId.isEmpty()) {
                    Toast.makeText(this, "Only the class teacher can edit the timetable", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }

                teacherClassId = classId
                loadExistingTimetable()
            }
    }

    private fun loadExistingTimetable() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_TIMETABLES)
            .document(teacherClassId)
            .get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val days = doc.get("days") as? Map<String, String> ?: emptyMap()
                for (day in dayNames) {
                    val text = days[day] ?: ""
                    displayViews[day]?.text = text.ifEmpty { "Not set" }
                    fieldViews[day]?.setText(text)
                }
            }
    }

    private fun enterEditMode() {
        viewModeLayout.visibility = View.GONE
        editModeLayout.visibility = View.VISIBLE
    }

    private fun exitEditMode() {
        editModeLayout.visibility = View.GONE
        viewModeLayout.visibility = View.VISIBLE
    }

    private fun saveTimetable() {
        val days = mutableMapOf<String, String>()
        for (day in dayNames) {
            val text = fieldViews[day]?.text?.toString()?.trim() ?: ""
            if (text.isNotEmpty()) days[day] = text
        }

        if (days.isEmpty()) {
            Toast.makeText(this, "Enter at least one day's schedule", Toast.LENGTH_SHORT).show()
            return
        }

        saveButton.isEnabled = false
        val teacherEmail = FirebaseHelper.auth.currentUser?.email ?: "teacher"

        val timetable = Timetable(
            classId = teacherClassId,
            days = days,
            updatedBy = teacherEmail
        )

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_TIMETABLES)
            .document(teacherClassId)
            .set(timetable)
            .addOnSuccessListener {
                saveButton.isEnabled = true
                Toast.makeText(this, "Timetable saved", Toast.LENGTH_SHORT).show()
                for (day in dayNames) {
                    displayViews[day]?.text = (days[day] ?: "").ifEmpty { "Not set" }
                }
                exitEditMode()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}