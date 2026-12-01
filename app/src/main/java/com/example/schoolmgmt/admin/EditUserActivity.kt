package com.example.schoolmgmt.admin

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper

class EditUserActivity : AppCompatActivity() {

    private var uid = ""
    private var role = ""

    private lateinit var nameField: EditText
    private lateinit var phoneField: EditText
    private lateinit var addressField: EditText
    private lateinit var classIdField: EditText

    private lateinit var rollNoField: EditText
    private lateinit var admissionNoField: EditText
    private lateinit var dobField: EditText
    private lateinit var genderGroup: RadioGroup
    private lateinit var guardianNameField: EditText
    private lateinit var guardianPhoneField: EditText

    private lateinit var employeeIdField: EditText
    private lateinit var qualificationField: EditText
    private lateinit var dateOfJoiningField: EditText
    private lateinit var classTeacherCheckbox: CheckBox
    private lateinit var teachingAssignmentsField: EditText

    private lateinit var saveButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_user)

        uid = intent.getStringExtra(EXTRA_UID) ?: ""
        if (uid.isEmpty()) {
            finish()
            return
        }

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, (20 * resources.displayMetrics.density).toInt() + top, v.paddingRight, v.paddingBottom)
            insets
        }

        nameField = findViewById(R.id.nameField)
        phoneField = findViewById(R.id.phoneField)
        addressField = findViewById(R.id.addressField)
        classIdField = findViewById(R.id.classIdField)
        rollNoField = findViewById(R.id.rollNoField)
        admissionNoField = findViewById(R.id.admissionNoField)
        dobField = findViewById(R.id.dobField)
        genderGroup = findViewById(R.id.genderGroup)
        guardianNameField = findViewById(R.id.guardianNameField)
        guardianPhoneField = findViewById(R.id.guardianPhoneField)
        employeeIdField = findViewById(R.id.employeeIdField)
        qualificationField = findViewById(R.id.qualificationField)
        dateOfJoiningField = findViewById(R.id.dateOfJoiningField)
        classTeacherCheckbox = findViewById(R.id.classTeacherCheckbox)
        teachingAssignmentsField = findViewById(R.id.teachingAssignmentsField)
        saveButton = findViewById(R.id.saveButton)

        saveButton.setOnClickListener { save() }
        findViewById<Button>(R.id.cancelButton).setOnClickListener { finish() }

        load()
    }

    private fun load() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "This user no longer exists", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }

                role = doc.getString("role") ?: ""
                findViewById<TextView>(R.id.titleText).text =
                    if (role == "student") "Edit Student" else "Edit Teacher"
                findViewById<TextView>(R.id.emailText).text = doc.getString("email") ?: ""

                nameField.setText(doc.getString("name") ?: "")
                phoneField.setText(doc.getString("phone") ?: "")
                addressField.setText(doc.getString("address") ?: "")
                classIdField.setText(doc.getString("classId") ?: "")

                if (role == "student") {
                    findViewById<View>(R.id.studentSection).visibility = View.VISIBLE
                    rollNoField.setText(doc.getString("rollNo") ?: "")
                    admissionNoField.setText(doc.getString("admissionNo") ?: "")
                    dobField.setText(doc.getString("dob") ?: "")
                    guardianNameField.setText(doc.getString("guardianName") ?: "")
                    guardianPhoneField.setText(doc.getString("guardianPhone") ?: "")
                    when (doc.getString("gender")) {
                        "Male" -> genderGroup.check(R.id.genderMale)
                        "Female" -> genderGroup.check(R.id.genderFemale)
                        "Other" -> genderGroup.check(R.id.genderOther)
                    }
                } else {
                    findViewById<View>(R.id.teacherSection).visibility = View.VISIBLE
                    employeeIdField.setText(doc.getString("employeeId") ?: "")
                    qualificationField.setText(doc.getString("qualification") ?: "")
                    dateOfJoiningField.setText(doc.getString("dateOfJoining") ?: "")
                    classTeacherCheckbox.isChecked = doc.getBoolean("classTeacher") ?: false

                    @Suppress("UNCHECKED_CAST")
                    val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                    teachingAssignmentsField.setText(assignments.joinToString(",") { "${it["classId"]}:${it["subject"]}" })
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            }
    }

    private fun save() {
        val name = nameField.text.toString().trim()
        val classId = classIdField.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "Name can't be empty", Toast.LENGTH_SHORT).show()
            return
        }

        val updates = mutableMapOf<String, Any>(
            "name" to name,
            "phone" to phoneField.text.toString().trim(),
            "address" to addressField.text.toString().trim(),
            "classId" to classId
        )

        if (role == "student") {
            if (classId.isEmpty()) {
                Toast.makeText(this, "A student needs a Class ID", Toast.LENGTH_SHORT).show()
                return
            }
            updates["rollNo"] = rollNoField.text.toString().trim()
            updates["admissionNo"] = admissionNoField.text.toString().trim()
            updates["dob"] = dobField.text.toString().trim()
            updates["gender"] = when (genderGroup.checkedRadioButtonId) {
                R.id.genderMale -> "Male"
                R.id.genderFemale -> "Female"
                R.id.genderOther -> "Other"
                else -> ""
            }
            updates["guardianName"] = guardianNameField.text.toString().trim()
            updates["guardianPhone"] = guardianPhoneField.text.toString().trim()
        } else {
            val isClassTeacher = classTeacherCheckbox.isChecked
            if (isClassTeacher && classId.isEmpty()) {
                Toast.makeText(this, "Enter the Class ID this teacher is in charge of", Toast.LENGTH_LONG).show()
                return
            }

            val assignmentsText = teachingAssignmentsField.text.toString().trim()
            val assignments: List<Map<String, String>> = if (assignmentsText.isEmpty()) {
                emptyList()
            } else {
                assignmentsText.split(",").mapNotNull { pair ->
                    val parts = pair.trim().split(":")
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        mapOf("classId" to parts[0].trim(), "subject" to parts[1].trim())
                    } else null
                }
            }

            updates["employeeId"] = employeeIdField.text.toString().trim()
            updates["qualification"] = qualificationField.text.toString().trim()
            updates["dateOfJoining"] = dateOfJoiningField.text.toString().trim()
            updates["classTeacher"] = isClassTeacher
            updates["teachingAssignments"] = assignments
        }

        saveButton.isEnabled = false
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Changes saved", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    companion object {
        const val EXTRA_UID = "extra_uid"
    }
}