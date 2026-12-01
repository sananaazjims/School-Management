package com.example.schoolmgmt.student

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Mark
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore

class ViewMarksActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_marks)
        LastSeenStore.markSeen(this, "marks")
        recyclerView = findViewById(R.id.marksRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        loadMarks()
    }

    private fun loadMarks() {
        val studentId = FirebaseHelper.studentUid ?: return

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_MARKS)
            .document(studentId)
            .collection("subjects")
            .get()
            .addOnSuccessListener { snapshot ->
                val marks = snapshot.documents.mapNotNull { it.toObject(Mark::class.java) }

                if (marks.isEmpty()) {
                    Toast.makeText(this, "No marks uploaded yet", Toast.LENGTH_SHORT).show()
                }

                recyclerView.adapter = MarksAdapter(marks)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load marks: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}