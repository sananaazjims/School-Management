package com.example.schoolmgmt.teacher

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Homework
import com.example.schoolmgmt.util.FirebaseHelper

class MyAssignmentsActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_assignments)

        container = findViewById(R.id.assignmentsContainer)
    }

    override fun onResume() {
        super.onResume()
        loadAssignments() // refresh after returning from Edit
    }

    private fun loadAssignments() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_HOMEWORK)
            .whereEqualTo("teacherUid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val items = snapshot.documents.mapNotNull { it.toObject(Homework::class.java) }
                    .sortedByDescending { it.timestamp }
                render(items)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render(items: List<Homework>) {
        container.removeAllViews()
        if (items.isEmpty()) {
            val tv = TextView(this)
            tv.text = "You haven't posted any assignments yet"
            container.addView(tv)
            return
        }

        for (hw in items) {
            val wrapper = LinearLayout(this)
            wrapper.orientation = LinearLayout.VERTICAL
            wrapper.setPadding(0, 16, 0, 16)

            val infoText = TextView(this)
            infoText.text = "${hw.title}\nClass ${hw.classId} — ${hw.subject}\n${hw.description}"
            infoText.textSize = 14f
            wrapper.addView(infoText)

            val buttonsRow = LinearLayout(this)
            buttonsRow.orientation = LinearLayout.HORIZONTAL

            val editButton = Button(this)
            editButton.text = "Edit"
            editButton.setOnClickListener {
                val intent = Intent(this, UploadHomeworkActivity::class.java)
                intent.putExtra(UploadHomeworkActivity.EXTRA_HOMEWORK_ID, hw.homeworkId)
                startActivity(intent)
            }

            val deleteButton = Button(this)
            deleteButton.text = "Delete"
            deleteButton.setOnClickListener { confirmDelete(hw.homeworkId) }

            buttonsRow.addView(editButton)
            buttonsRow.addView(deleteButton)
            wrapper.addView(buttonsRow)

            container.addView(wrapper)
        }
    }

    private fun confirmDelete(homeworkId: String) {
        AlertDialog.Builder(this)
            .setTitle("Delete assignment?")
            .setMessage("Students will no longer see this assignment.")
            .setPositiveButton("Delete") { _, _ ->
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_HOMEWORK)
                    .document(homeworkId)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show()
                        loadAssignments()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}