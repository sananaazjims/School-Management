package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper

class TeacherProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_profile)

        val uid = FirebaseHelper.auth.currentUser?.uid ?: return

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                findViewById<TextView>(R.id.nameText).text = "Name: ${doc.getString("name") ?: ""}"
                findViewById<TextView>(R.id.emailText).text = "Email: ${doc.getString("email") ?: ""}"
                findViewById<TextView>(R.id.employeeIdText).text = "Employee ID: ${doc.getString("employeeId").orDefault()}"
                findViewById<TextView>(R.id.qualificationText).text = "Qualification: ${doc.getString("qualification").orDefault()}"
                findViewById<TextView>(R.id.doJText).text = "Date of Joining: ${doc.getString("dateOfJoining").orDefault()}"
                findViewById<TextView>(R.id.addressText).text = "Address: ${doc.getString("address").orDefault()}"
                findViewById<TextView>(R.id.phoneText).text = "Phone: ${doc.getString("phone").orDefault()}"

                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val classId = doc.getString("classId") ?: ""
                findViewById<TextView>(R.id.roleText).text = if (isClassTeacher) {
                    "Class Teacher of: $classId"
                } else {
                    "Not a Class Teacher"
                }

                @Suppress("UNCHECKED_CAST")
                val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                val assignmentsDisplay = assignments.joinToString(", ") { "${it["classId"]}:${it["subject"]}" }
                findViewById<TextView>(R.id.assignmentsText).text = "Teaches: ${assignmentsDisplay.ifEmpty { "—" }}"
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun String?.orDefault(): String = if (this.isNullOrBlank()) "—" else this
}