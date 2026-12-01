package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.User
import com.example.schoolmgmt.util.FirebaseHelper

class AddUserActivity : AppCompatActivity() {

    private lateinit var nameField: EditText
    private lateinit var emailField: EditText
    private lateinit var passwordField: EditText
    private lateinit var classIdField: EditText
    private lateinit var roleGroup: RadioGroup
    private lateinit var classTeacherCheckbox: CheckBox
    private lateinit var teachingAssignmentsField: EditText
    private lateinit var createButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_user)

        nameField = findViewById(R.id.nameField)
        emailField = findViewById(R.id.emailField)
        passwordField = findViewById(R.id.passwordField)
        classIdField = findViewById(R.id.classIdField)
        roleGroup = findViewById(R.id.roleGroup)
        classTeacherCheckbox = findViewById(R.id.classTeacherCheckbox)
        teachingAssignmentsField = findViewById(R.id.teachingAssignmentsField)
        createButton = findViewById(R.id.createButton)

        createButton.setOnClickListener { createUser() }
    }

    private fun createUser() {
        val name = nameField.text.toString().trim()
        val email = emailField.text.toString().trim()
        val password = passwordField.text.toString().trim()
        val classId = classIdField.text.toString().trim()

        val role = when (roleGroup.checkedRadioButtonId) {
            R.id.roleTeacher -> "teacher"
            R.id.roleStudent -> "student"
            else -> null
        }

        if (name.isEmpty() || email.isEmpty() || password.length < 6 || role == null) {
            Toast.makeText(this, "Fill all fields (password min 6 chars) and pick a role", Toast.LENGTH_LONG).show()
            return
        }

        val isClassTeacher = role == "teacher" && classTeacherCheckbox.isChecked
        // Parse "5A:English,6B:Maths" into [{classId:"5A", subject:"English"}, {classId:"6B", subject:"Maths"}]
        val assignmentsText = teachingAssignmentsField.text.toString().trim()
        val teachingAssignments: List<Map<String, String>> = if (role != "teacher" || assignmentsText.isEmpty()) {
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
                    role = role,
                    classId = classId,
                    classTeacher = isClassTeacher,
                    teachingAssignments = teachingAssignments
                )

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
                    .document(newUid)
                    .set(newUser)
                    .addOnSuccessListener {
                        FirebaseHelper.secondaryAuth.signOut()
                        createButton.isEnabled = true
                        Toast.makeText(this, "$role account created", Toast.LENGTH_SHORT).show()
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