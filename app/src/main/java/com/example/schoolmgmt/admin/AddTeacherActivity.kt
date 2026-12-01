package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.User
import com.example.schoolmgmt.util.FirebaseHelper

class AddTeacherActivity : AppCompatActivity() {

    private lateinit var nameField: EditText
    private lateinit var emailField: EditText
    private lateinit var passwordField: EditText
    private lateinit var employeeIdField: EditText
    private lateinit var qualificationField: EditText
    private lateinit var dateOfJoiningField: EditText
    private lateinit var addressField: EditText
    private lateinit var phoneField: EditText
    private lateinit var classIdField: EditText
    private lateinit var classTeacherCheckbox: CheckBox
    private lateinit var teachingAssignmentsField: EditText
    private lateinit var createButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_teacher)

        nameField = findViewById(R.id.nameField)
        emailField = findViewById(R.id.emailField)
        passwordField = findViewById(R.id.passwordField)
        employeeIdField = findViewById(R.id.employeeIdField)
        qualificationField = findViewById(R.id.qualificationField)
        dateOfJoiningField = findViewById(R.id.dateOfJoiningField)
        addressField = findViewById(R.id.addressField)
        phoneField = findViewById(R.id.phoneField)
        classIdField = findViewById(R.id.classIdField)
        classTeacherCheckbox = findViewById(R.id.classTeacherCheckbox)
        teachingAssignmentsField = findViewById(R.id.teachingAssignmentsField)
        createButton = findViewById(R.id.createButton)

        createButton.setOnClickListener { createTeacher() }
    }

    private fun createTeacher() {
        val name = nameField.text.toString().trim()
        val email = emailField.text.toString().trim()
        val password = passwordField.text.toString().trim()
        val classId = classIdField.text.toString().trim()

        if (name.isEmpty() || email.isEmpty() || password.length < 6) {
            Toast.makeText(this, "Fill name, email, and password (6+ chars)", Toast.LENGTH_LONG).show()
            return
        }

        val isClassTeacher = classTeacherCheckbox.isChecked

        val assignmentsText = teachingAssignmentsField.text.toString().trim()
        val teachingAssignments: List<Map<String, String>> = if (assignmentsText.isEmpty()) {
            emptyList()
        } else {
            assignmentsText.split(",").mapNotNull { pair ->
                val parts = pair.trim().split(":")
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    mapOf("classId" to parts[0].trim(), "subject" to parts[1].trim())
                } else null
            }
        }

        createButton.isEnabled = false

        FirebaseHelper.secondaryAuth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val newUid = result.user?.uid ?: return@addOnSuccessListener

                val newUser = User(
                    uid = newUid,
                    name = name,
                    email = email,
                    role = "teacher",
                    classId = classId,
                    classTeacher = isClassTeacher,
                    teachingAssignments = teachingAssignments,
                    employeeId = employeeIdField.text.toString().trim(),
                    qualification = qualificationField.text.toString().trim(),
                    dateOfJoining = dateOfJoiningField.text.toString().trim(),
                    address = addressField.text.toString().trim(),
                    phone = phoneField.text.toString().trim()
                )

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
                    .document(newUid)
                    .set(newUser)
                    .addOnSuccessListener {
                        FirebaseHelper.secondaryAuth.signOut()
                        createButton.isEnabled = true
                        Toast.makeText(this, "Teacher account created", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        createButton.isEnabled = true
                        Toast.makeText(this, "Saved auth but failed to save profile: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                createButton.isEnabled = true
                Toast.makeText(this, "Failed to create account: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}