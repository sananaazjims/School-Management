package com.example.schoolmgmt.student

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper

class StudentProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_profile)

        val uid = FirebaseHelper.studentUid ?: return

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                findViewById<TextView>(R.id.nameText).text = "Name: ${doc.getString("name") ?: ""}"
                findViewById<TextView>(R.id.emailText).text = "Email: ${doc.getString("email") ?: ""}"
                findViewById<TextView>(R.id.classText).text = "Class: ${doc.getString("classId") ?: ""}"
                findViewById<TextView>(R.id.rollNoText).text = "Roll No: ${doc.getString("rollNo").orDefault()}"
                findViewById<TextView>(R.id.admissionNoText).text = "Admission No: ${doc.getString("admissionNo").orDefault()}"
                findViewById<TextView>(R.id.dobText).text = "Date of Birth: ${doc.getString("dob").orDefault()}"
                findViewById<TextView>(R.id.genderText).text = "Gender: ${doc.getString("gender").orDefault()}"
                findViewById<TextView>(R.id.addressText).text = "Address: ${doc.getString("address").orDefault()}"
                findViewById<TextView>(R.id.phoneText).text = "Phone: ${doc.getString("phone").orDefault()}"
                findViewById<TextView>(R.id.guardianNameText).text = "Guardian Name: ${doc.getString("guardianName").orDefault()}"
                findViewById<TextView>(R.id.guardianPhoneText).text = "Guardian Phone: ${doc.getString("guardianPhone").orDefault()}"
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun String?.orDefault(): String = if (this.isNullOrBlank()) "—" else this
}