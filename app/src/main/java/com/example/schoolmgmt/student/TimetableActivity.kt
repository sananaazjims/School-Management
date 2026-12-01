package com.example.schoolmgmt.student

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper

class TimetableActivity : AppCompatActivity() {

    private val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    private lateinit var displayViews: Map<String, TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_timetable)

        displayViews = mapOf(
            "Monday" to findViewById(R.id.mondayDisplay),
            "Tuesday" to findViewById(R.id.tuesdayDisplay),
            "Wednesday" to findViewById(R.id.wednesdayDisplay),
            "Thursday" to findViewById(R.id.thursdayDisplay),
            "Friday" to findViewById(R.id.fridayDisplay),
            "Saturday" to findViewById(R.id.saturdayDisplay),
            "Sunday" to findViewById(R.id.sundayDisplay)
        )

        loadStudentClassThenTimetable()
    }

    private fun loadStudentClassThenTimetable() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val classId = doc.getString("classId") ?: ""
                if (classId.isEmpty()) {
                    Toast.makeText(this, "No class assigned to your account", Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }
                loadTimetable(classId)
            }
    }

    private fun loadTimetable(classId: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_TIMETABLES)
            .document(classId)
            .get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val days = doc.get("days") as? Map<String, String> ?: emptyMap()
                for (day in dayNames) {
                    displayViews[day]?.text = (days[day] ?: "").ifEmpty { "Not set" }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}