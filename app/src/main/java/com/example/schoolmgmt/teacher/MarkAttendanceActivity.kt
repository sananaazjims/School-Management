package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.AttendanceRecord
import com.example.schoolmgmt.util.FirebaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MarkAttendanceActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var saveButton: Button
    private lateinit var adapter: StudentAttendanceAdapter
    private val students = mutableListOf<AttendanceRecord>()
    private var teacherClassId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mark_attendance)

        recyclerView = findViewById(R.id.studentsRecyclerView)
        saveButton = findViewById(R.id.saveAttendanceButton)

        adapter = StudentAttendanceAdapter(students)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        loadTeacherClassAndStudents()

        saveButton.setOnClickListener { saveAttendance() }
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
                    Toast.makeText(this, "Only the class teacher can mark attendance", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }

                teacherClassId = classId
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
                students.clear()
                for (doc in snapshot.documents) {
                    val uid = doc.id
                    val name = doc.getString("name") ?: "Unknown"
                    students.add(AttendanceRecord(studentId = uid, studentName = name, status = "present"))
                }
                adapter.notifyDataSetChanged()

                if (students.isEmpty()) {
                    Toast.makeText(this, "No students found in class $classId", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load students: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun saveAttendance() {
        if (students.isEmpty() || teacherClassId.isEmpty()) {
            Toast.makeText(this, "No students to save", Toast.LENGTH_SHORT).show()
            return
        }

        saveButton.isEnabled = false
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val batch = FirebaseHelper.firestore.batch()
        val recordsRef = FirebaseHelper.firestore
            .collection(FirebaseHelper.COL_ATTENDANCE)
            .document(teacherClassId)
            .collection("records")
            .document(today)

        val statusMap = students.associate { it.studentId to it.status }
        batch.set(recordsRef, statusMap)

        batch.commit()
            .addOnSuccessListener {
                saveButton.isEnabled = true
                Toast.makeText(this, "Attendance saved for $today", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}