package com.example.schoolmgmt.student

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Homework
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore

class ViewHomeworkActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_homework)
        LastSeenStore.markSeen(this, "homework")

        recyclerView = findViewById(R.id.homeworkRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        loadHomework()
    }

    private fun loadHomework() {
        val studentUid = FirebaseHelper.studentUid ?: return

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(studentUid)
            .get()
            .addOnSuccessListener { doc ->
                val classId = doc.getString("classId") ?: ""
                if (classId.isEmpty()) {
                    Toast.makeText(this, "No class assigned to your account", Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_HOMEWORK)
                    .whereEqualTo("classId", classId)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val items = snapshot.documents.mapNotNull { it.toObject(Homework::class.java) }
                            .sortedByDescending { it.timestamp }

                        if (items.isEmpty()) {
                            Toast.makeText(this, "No homework yet", Toast.LENGTH_SHORT).show()
                        }

                        recyclerView.adapter = HomeworkAdapter(items)
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}