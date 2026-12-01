package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Mark
import com.example.schoolmgmt.util.FirebaseHelper

class UploadMarksActivity : AppCompatActivity() {

    private lateinit var studentSpinner: Spinner
    private lateinit var subjectField: EditText
    private lateinit var examTypeField: EditText
    private lateinit var scoreField: EditText
    private lateinit var saveMarkButton: Button
    private lateinit var maxScoreField: EditText

    private val studentNames = mutableListOf<String>()
    private val studentUids = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_upload_marks)

        studentSpinner = findViewById(R.id.studentSpinner)
        subjectField = findViewById(R.id.subjectField)
        examTypeField = findViewById(R.id.examTypeField)
        scoreField = findViewById(R.id.scoreField)
        saveMarkButton = findViewById(R.id.saveMarkButton)
        maxScoreField = findViewById(R.id.maxScoreField)

        loadTeacherClassAndStudents()

        saveMarkButton.setOnClickListener { saveMark() }
    }

    private fun loadTeacherClassAndStudents() {
        val teacherUid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(teacherUid)
            .get()
            .addOnSuccessListener { doc ->
                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val classId = doc.getString("classId") ?: ""

                if (!isClassTeacher || classId.isEmpty()) {
                    Toast.makeText(this, "Only the class teacher can upload marks", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }

                loadStudents(classId)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            }
    }

    private fun loadStudents(classId: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .whereEqualTo("role", "student")
            .whereEqualTo("classId", classId)
            .get()
            .addOnSuccessListener { snapshot ->
                studentNames.clear()
                studentUids.clear()

                for (doc in snapshot.documents) {
                    studentNames.add(doc.getString("name") ?: "Unknown")
                    studentUids.add(doc.id)
                }

                if (studentNames.isEmpty()) {
                    Toast.makeText(this, "No students found in class $classId", Toast.LENGTH_SHORT).show()
                }

                val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, studentNames)
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                studentSpinner.adapter = adapter
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load students: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun saveMark() {
        if (studentUids.isEmpty()) {
            Toast.makeText(this, "No student selected", Toast.LENGTH_SHORT).show()
            return
        }

        val selectedPosition = studentSpinner.selectedItemPosition
        if (selectedPosition < 0 || selectedPosition >= studentUids.size) {
            Toast.makeText(this, "Select a student first", Toast.LENGTH_SHORT).show()
            return
        }

        val studentId = studentUids[selectedPosition]
        val subject = subjectField.text.toString().trim()
        val examType = examTypeField.text.toString().trim()
        val scoreText = scoreField.text.toString().trim()
        val score = scoreText.toDoubleOrNull()
        val maxScore = maxScoreField.text.toString().trim().toDoubleOrNull() ?: 100.0

        if (subject.isEmpty() || examType.isEmpty() || score == null) {
            Toast.makeText(this, "Fill subject, exam type, and a valid numeric score", Toast.LENGTH_LONG).show()
            return
        }
        if (score > maxScore) {
            Toast.makeText(this, "Score can't be more than the maximum marks", Toast.LENGTH_LONG).show()
            return
        }

        saveMarkButton.isEnabled = false

        val mark = Mark(
            studentId = studentId,
            subject = subject,
            examType = examType,
            score = score,
            maxScore = maxScore
        )

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_MARKS)
            .document(studentId)
            .collection("subjects")
            .document()
            .set(mark)
            .addOnSuccessListener {
                saveMarkButton.isEnabled = true
                Toast.makeText(this, "Mark saved", Toast.LENGTH_SHORT).show()
                subjectField.text.clear()
                examTypeField.text.clear()
                scoreField.text.clear()
            }
            .addOnFailureListener { e ->
                saveMarkButton.isEnabled = true
                Toast.makeText(this, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}