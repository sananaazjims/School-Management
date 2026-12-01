package com.example.schoolmgmt.admin

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PromoteStudentsActivity : AppCompatActivity() {

    private data class Student(val uid: String, val classId: String)

    private val students = mutableListOf<Student>()
    private val targetFields = linkedMapOf<String, EditText>()

    private lateinit var rowsContainer: LinearLayout
    private lateinit var progressText: TextView
    private lateinit var promoteButton: Button
    private lateinit var undoButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_promote_students)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        rowsContainer = findViewById(R.id.classRowsContainer)
        progressText = findViewById(R.id.progressText)
        promoteButton = findViewById(R.id.promoteButton)
        undoButton = findViewById(R.id.undoButton)

        promoteButton.setOnClickListener { confirmPromote() }
        undoButton.setOnClickListener { confirmUndo() }

        loadStudents()
    }

    private fun loadStudents() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .whereEqualTo("role", "student")
            .get()
            .addOnSuccessListener { snapshot ->
                students.clear()
                for (doc in snapshot.documents) {
                    val classId = doc.getString("classId") ?: ""
                    if (classId.isNotEmpty()) students.add(Student(doc.id, classId))
                }
                buildRows()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load students: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun buildRows() {
        rowsContainer.removeAllViews()
        targetFields.clear()

        val counts = students.groupingBy { it.classId }.eachCount()
        if (counts.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No students found"
            rowsContainer.addView(tv)
            promoteButton.isEnabled = false
            return
        }
        promoteButton.isEnabled = true

        val classes = counts.keys.sortedWith(compareBy({ classSortKey(it) }, { it }))
        for (cls in classes) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setBackgroundColor(Color.WHITE)
            row.setPadding(dp(14), dp(10), dp(14), dp(10))
            val rowParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            rowParams.setMargins(0, 0, 0, dp(8))
            row.layoutParams = rowParams

            val label = TextView(this)
            label.text = "$cls  (${counts[cls]} students)"
            label.textSize = 15f
            label.setTypeface(null, Typeface.BOLD)
            label.setTextColor(Color.parseColor("#0D47A1"))
            label.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val arrow = TextView(this)
            arrow.text = "→"
            arrow.textSize = 18f
            arrow.setPadding(dp(8), 0, dp(8), 0)

            val field = EditText(this)
            field.hint = "stay"
            field.setText(suggestNext(cls))
            field.inputType = InputType.TYPE_CLASS_TEXT
            field.layoutParams = LinearLayout.LayoutParams(dp(90), LinearLayout.LayoutParams.WRAP_CONTENT)

            row.addView(label)
            row.addView(arrow)
            row.addView(field)
            rowsContainer.addView(row)
            targetFields[cls] = field
        }
    }

    // "5A" -> "6A", "10B" -> "11B". Anything without a leading number gets no suggestion.
    private fun suggestNext(classId: String): String {
        val match = Regex("^(\\d+)(.*)$").find(classId) ?: return ""
        val number = match.groupValues[1].toIntOrNull() ?: return ""
        return "${number + 1}${match.groupValues[2]}"
    }

    // ---------------- Promote ----------------

    private fun confirmPromote() {
        val mapping = mutableMapOf<String, String>()
        for ((old, field) in targetFields) {
            val target = field.text.toString().trim()
            if (target.isNotEmpty() && target != old) mapping[old] = target
        }
        if (mapping.isEmpty()) {
            Toast.makeText(this, "Nothing to change. Fill in at least one new class.", Toast.LENGTH_SHORT).show()
            return
        }

        val changes = students.filter { mapping.containsKey(it.classId) }
        val summary = mapping.entries
            .sortedBy { classSortKey(it.key) }
            .joinToString("\n") { (old, new) -> "$old → $new  (${students.count { it.classId == old }})" }

        AlertDialog.Builder(this)
            .setTitle("Promote ${changes.size} students?")
            .setMessage(summary + "\n\nYou can undo this from the Undo button.")
            .setPositiveButton("Promote") { _, _ -> runPromotion(changes, mapping) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun runPromotion(changes: List<Student>, mapping: Map<String, String>) {
        setBusy(true)

        val log = changes.map { mapOf("uid" to it.uid, "from" to it.classId, "to" to mapping[it.classId]!!) }
        val canUndo = log.size <= 5000   // keeps the undo record under Firestore's 1 MB document limit

        val start = {
            applyUpdates(changes.map { it.uid to mapping[it.classId]!! }) { ok, error ->
                setBusy(false)
                if (ok) {
                    Toast.makeText(this, "${changes.size} students promoted", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Stopped: $error. Some students may already be moved.", Toast.LENGTH_LONG).show()
                }
                loadStudents()
            }
        }

        if (!canUndo) {
            start()
            return
        }

        // Save the undo record first, then change the classes
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_PROMOTION_LOG)
            .document("last")
            .set(mapOf("timestamp" to System.currentTimeMillis(), "count" to log.size, "changes" to log))
            .addOnSuccessListener { start() }
            .addOnFailureListener { e ->
                setBusy(false)
                Toast.makeText(this, "Could not save the undo record: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // ---------------- Undo ----------------

    private fun confirmUndo() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_PROMOTION_LOG)
            .document("last")
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "No promotion to undo", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                val whenText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                    .format(Date(doc.getLong("timestamp") ?: 0L))
                val count = (doc.getLong("count") ?: 0L).toInt()

                AlertDialog.Builder(this)
                    .setTitle("Undo last promotion?")
                    .setMessage("This moves the $count students promoted on $whenText back to their old classes. Students whose class was changed by hand since then are left alone.")
                    .setPositiveButton("Undo") { _, _ -> runUndo(doc.get("changes")) }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun runUndo(rawChanges: Any?) {
        @Suppress("UNCHECKED_CAST")
        val changes = rawChanges as? List<Map<String, String>> ?: emptyList()
        val currentClass = students.associate { it.uid to it.classId }

        // Only revert students who are still in the class they were promoted to
        val updates = changes.filter { currentClass[it["uid"]] == it["to"] }
            .mapNotNull { c -> val uid = c["uid"]; val from = c["from"]; if (uid != null && from != null) uid to from else null }

        setBusy(true)
        applyUpdates(updates) { ok, error ->
            setBusy(false)
            if (ok) {
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_PROMOTION_LOG).document("last").delete()
                Toast.makeText(this, "${updates.size} students moved back", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Stopped: $error", Toast.LENGTH_LONG).show()
            }
            loadStudents()
        }
    }

    // ---------------- Helpers ----------------

    // updates = (student uid, new classId). Written in batches of 400 (Firestore allows 500).
    private fun applyUpdates(updates: List<Pair<String, String>>, onDone: (Boolean, String?) -> Unit) {
        val chunks = updates.chunked(400)
        fun commit(i: Int) {
            if (i >= chunks.size) {
                onDone(true, null)
                return
            }
            val batch = FirebaseHelper.firestore.batch()
            for ((uid, newClass) in chunks[i]) {
                batch.update(FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid), "classId", newClass)
            }
            batch.commit()
                .addOnSuccessListener {
                    progressText.text = "Updated ${minOf((i + 1) * 400, updates.size)} of ${updates.size}…"
                    commit(i + 1)
                }
                .addOnFailureListener { e -> onDone(false, e.message) }
        }
        commit(0)
    }

    private fun setBusy(busy: Boolean) {
        promoteButton.isEnabled = !busy
        undoButton.isEnabled = !busy
        if (!busy) progressText.text = ""
    }

    private fun classSortKey(classId: String): Int =
        Regex("\\d+").find(classId)?.value?.toIntOrNull() ?: Int.MAX_VALUE

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}