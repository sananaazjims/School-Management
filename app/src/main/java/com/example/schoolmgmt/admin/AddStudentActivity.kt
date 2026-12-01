package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.User
import com.example.schoolmgmt.util.FirebaseHelper

class AddStudentActivity : AppCompatActivity() {

    private lateinit var nameField: EditText
    private lateinit var emailField: EditText
    private lateinit var passwordField: EditText
    private lateinit var classIdField: EditText
    private lateinit var rollNoField: EditText
    private lateinit var admissionNoField: EditText
    private lateinit var dobField: EditText
    private lateinit var genderGroup: RadioGroup
    private lateinit var addressField: EditText
    private lateinit var phoneField: EditText
    private lateinit var guardianNameField: EditText
    private lateinit var guardianPhoneField: EditText
    private lateinit var createButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_student)

        nameField = findViewById(R.id.nameField)
        emailField = findViewById(R.id.emailField)
        passwordField = findViewById(R.id.passwordField)
        classIdField = findViewById(R.id.classIdField)
        rollNoField = findViewById(R.id.rollNoField)
        admissionNoField = findViewById(R.id.admissionNoField)
        dobField = findViewById(R.id.dobField)
        genderGroup = findViewById(R.id.genderGroup)
        addressField = findViewById(R.id.addressField)
        phoneField = findViewById(R.id.phoneField)
        guardianNameField = findViewById(R.id.guardianNameField)
        guardianPhoneField = findViewById(R.id.guardianPhoneField)
        createButton = findViewById(R.id.createButton)

        createButton.setOnClickListener { createStudent() }
    }

    private fun createStudent() {
        val name = nameField.text.toString().trim()
        val email = emailField.text.toString().trim()
        val password = passwordField.text.toString().trim()
        val classId = classIdField.text.toString().trim()

        if (name.isEmpty() || email.isEmpty() || password.length < 6 || classId.isEmpty()) {
            Toast.makeText(this, "Fill name, email, password (6+ chars), and Class ID", Toast.LENGTH_LONG).show()
            return
        }

        val gender = when (genderGroup.checkedRadioButtonId) {
            R.id.genderMale -> "Male"
            R.id.genderFemale -> "Female"
            R.id.genderOther -> "Other"
            else -> ""
        }

        createButton.isEnabled = false

        FirebaseHelper.secondaryAuth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val newUid = result.user?.uid ?: return@addOnSuccessListener

                val newUser = User(
                    uid = newUid,
                    name = name,
                    email = email,
                    role = "student",
                    classId = classId,
                    rollNo = rollNoField.text.toString().trim(),
                    admissionNo = admissionNoField.text.toString().trim(),
                    dob = dobField.text.toString().trim(),
                    gender = gender,
                    address = addressField.text.toString().trim(),
                    phone = phoneField.text.toString().trim(),
                    guardianName = guardianNameField.text.toString().trim(),
                    guardianPhone = guardianPhoneField.text.toString().trim()
                )

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
                    .document(newUid)
                    .set(newUser)
                    .addOnSuccessListener {
                        FirebaseHelper.secondaryAuth.signOut()
                        createButton.isEnabled = true
                        Toast.makeText(this, "Student account created", Toast.LENGTH_SHORT).show()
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