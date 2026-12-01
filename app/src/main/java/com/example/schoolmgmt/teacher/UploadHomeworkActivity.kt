package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Homework
import com.example.schoolmgmt.util.FirebaseHelper

class UploadHomeworkActivity : AppCompatActivity() {

    private lateinit var classSpinner: Spinner
    private lateinit var titleField: EditText
    private lateinit var descriptionField: EditText
    private lateinit var saveButton: Button

    private val options = mutableListOf<Pair<String, String>>() // (classId, subject)
    private var editHomeworkId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_upload_homework)

        classSpinner = findViewById(R.id.classSpinner)
        titleField = findViewById(R.id.titleField)
        descriptionField = findViewById(R.id.descriptionField)
        saveButton = findViewById(R.id.saveButton)

        editHomeworkId = intent.getStringExtra(EXTRA_HOMEWORK_ID)
        if (editHomeworkId != null) {
            saveButton.text = "Update Homework"
        }

        loadOptions()
    }

    private fun loadOptions() {
        val teacherUid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(teacherUid)
            .get()
            .addOnSuccessListener { doc ->
                options.clear()

                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val ownClassId = doc.getString("classId") ?: ""
                if (isClassTeacher && ownClassId.isNotEmpty()) {
                    options.add(ownClassId to "General")
                }

                @Suppress("UNCHECKED_CAST")
                val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                for (a in assignments) {
                    val classId = a["classId"] ?: continue
                    val subject = a["subject"] ?: continue
                    options.add(classId to subject)
                }

                if (options.isEmpty()) {
                    Toast.makeText(this, "You have no class assigned to post homework to", Toast.LENGTH_LONG).show()
                    saveButton.isEnabled = false
                    return@addOnSuccessListener
                }

                val display = options.map { "${it.first} — ${it.second}" }
                val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, display)
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                classSpinner.adapter = adapter

                saveButton.setOnClickListener { saveHomework() }

                // If editing, load the existing homework AFTER the spinner is populated
                editHomeworkId?.let { loadExistingHomework(it) }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadExistingHomework(homeworkId: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_HOMEWORK)
            .document(homeworkId)
            .get()
            .addOnSuccessListener { doc ->
                val homework = doc.toObject(Homework::class.java) ?: return@addOnSuccessListener
                titleField.setText(homework.title)
                descriptionField.setText(homework.description)

                val matchIndex = options.indexOfFirst { it.first == homework.classId && it.second == homework.subject }
                if (matchIndex >= 0) classSpinner.setSelection(matchIndex)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load assignment: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun saveHomework() {
        if (options.isEmpty()) {
            Toast.makeText(this, "No class assigned", Toast.LENGTH_SHORT).show()
            return
        }

        val position = classSpinner.selectedItemPosition
        if (position < 0 || position >= options.size) return
        val (classId, subject) = options[position]

        val title = titleField.text.toString().trim()
        val description = descriptionField.text.toString().trim()

        if (title.isEmpty() || description.isEmpty()) {
            Toast.makeText(this, "Fill title and description", Toast.LENGTH_SHORT).show()
            return
        }

        saveButton.isEnabled = false
        val teacherUid = FirebaseHelper.auth.currentUser?.uid ?: ""
        val teacherEmail = FirebaseHelper.auth.currentUser?.email ?: "teacher"

        val docId = editHomeworkId
            ?: FirebaseHelper.firestore.collection(FirebaseHelper.COL_HOMEWORK).document().id

        val homework = Homework(
            homeworkId = docId,
            classId = classId,
            subject = subject,
            title = title,
            description = description,
            postedBy = teacherEmail,
            teacherUid = teacherUid
        )

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_HOMEWORK)
            .document(docId)
            .set(homework)
            .addOnSuccessListener {
                saveButton.isEnabled = true
                val message = if (editHomeworkId != null) "Homework updated" else "Homework posted to $classId"
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    companion object {
        const val EXTRA_HOMEWORK_ID = "extra_homework_id"
    }
}