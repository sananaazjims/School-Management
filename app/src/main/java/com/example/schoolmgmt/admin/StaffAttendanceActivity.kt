package com.example.schoolmgmt.admin

import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.FieldPath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class StaffAttendanceActivity : AppCompatActivity() {

    private data class Staff(val uid: String, val name: String, val role: String)

    private val staff = mutableListOf<Staff>()
    private val status = mutableMapOf<String, String>()       // uid -> present | absent | leave
    private val chips = mutableMapOf<String, TextView>()
    private val cal = Calendar.getInstance()

    private lateinit var dateText: TextView
    private lateinit var summaryText: TextView
    private lateinit var noteText: TextView
    private lateinit var listContainer: LinearLayout
    private lateinit var saveButton: Button

    private val order = listOf("present", "absent", "leave")
    private val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val showFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_staff_attendance)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        dateText = findViewById(R.id.dateText)
        summaryText = findViewById(R.id.summaryText)
        noteText = findViewById(R.id.noteText)
        listContainer = findViewById(R.id.listContainer)
        saveButton = findViewById(R.id.saveButton)

        findViewById<View>(R.id.prevButton).setOnClickListener { moveDay(-1) }
        findViewById<View>(R.id.nextButton).setOnClickListener { moveDay(1) }
        dateText.setOnClickListener { pickDate() }
        saveButton.setOnClickListener { save() }
        findViewById<Button>(R.id.monthButton).setOnClickListener { showMonthSummary() }

        loadStaff()
    }

    private fun moveDay(delta: Int) {
        cal.add(Calendar.DAY_OF_MONTH, delta)
        loadDay()
    }

    private fun pickDate() {
        DatePickerDialog(
            this,
            { _, y, m, d -> cal.set(y, m, d); loadDay() },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun loadStaff() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .whereEqualTo("role", "teacher")
            .get()
            .addOnSuccessListener { snapshot ->
                staff.clear()
                for (doc in snapshot.documents) {
                    val classTeacher = doc.getBoolean("classTeacher") ?: false
                    val classId = doc.getString("classId") ?: ""
                    val role = if (classTeacher && classId.isNotEmpty()) "Class Teacher · $classId" else "Subject Teacher"
                    staff.add(Staff(doc.id, doc.getString("name") ?: "Unknown", role))
                }
                staff.sortBy { it.name }
                loadDay()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load teachers: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadDay() {
        dateText.text = showFormat.format(cal.time)
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_STAFF_ATTENDANCE)
            .document(keyFormat.format(cal.time))
            .get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val records = doc.get("records") as? Map<String, String>
                status.clear()
                for (s in staff) status[s.uid] = records?.get(s.uid) ?: "present"
                noteText.visibility = if (doc.exists()) View.GONE else View.VISIBLE
                render()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render() {
        listContainer.removeAllViews()
        chips.clear()

        if (staff.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No teachers added yet"
            listContainer.addView(tv)
            updateSummary()
            return
        }

        for (s in staff) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setBackgroundColor(Color.WHITE)
            row.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(8))
            row.layoutParams = params

            val texts = LinearLayout(this)
            texts.orientation = LinearLayout.VERTICAL
            texts.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val name = TextView(this)
            name.text = s.name
            name.textSize = 15f
            name.setTypeface(null, Typeface.BOLD)
            name.setTextColor(Color.parseColor("#0D47A1"))

            val role = TextView(this)
            role.text = s.role
            role.textSize = 12f
            role.setTextColor(Color.parseColor("#5C7AA8"))

            texts.addView(name)
            texts.addView(role)

            val chip = TextView(this)
            chip.textSize = 13f
            chip.setTypeface(null, Typeface.BOLD)
            chip.gravity = Gravity.CENTER
            chip.minWidth = dp(92)
            chip.setPadding(dp(14), dp(8), dp(14), dp(8))
            chips[s.uid] = chip
            styleChip(chip, status[s.uid] ?: "present")
            chip.setOnClickListener {
                val next = order[(order.indexOf(status[s.uid] ?: "present") + 1) % order.size]
                status[s.uid] = next
                styleChip(chip, next)
                updateSummary()
            }

            row.addView(texts)
            row.addView(chip)
            listContainer.addView(row)
        }
        updateSummary()
    }

    private fun styleChip(chip: TextView, value: String) {
        val (label, textColor, bg) = when (value) {
            "absent" -> Triple("Absent", "#C62828", "#FFEBEE")
            "leave" -> Triple("On Leave", "#EF6C00", "#FFF3E0")
            else -> Triple("Present", "#2E7D32", "#E8F5E9")
        }
        chip.text = label
        chip.setTextColor(Color.parseColor(textColor))
        val shape = GradientDrawable()
        shape.setColor(Color.parseColor(bg))
        shape.cornerRadius = dp(18).toFloat()
        chip.background = shape
    }

    private fun updateSummary() {
        val present = status.values.count { it == "present" }
        val absent = status.values.count { it == "absent" }
        val leave = status.values.count { it == "leave" }
        summaryText.text = "Present $present  •  Absent $absent  •  On Leave $leave"
    }

    private fun save() {
        if (staff.isEmpty()) return
        saveButton.isEnabled = false
        val data = mapOf(
            "records" to staff.associate { it.uid to (status[it.uid] ?: "present") },
            "updatedBy" to (FirebaseHelper.auth.currentUser?.email ?: "admin"),
            "timestamp" to System.currentTimeMillis()
        )
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_STAFF_ATTENDANCE)
            .document(keyFormat.format(cal.time))
            .set(data)
            .addOnSuccessListener {
                saveButton.isEnabled = true
                noteText.visibility = View.GONE
                Toast.makeText(this, "Attendance saved", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun showMonthSummary() {
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
        val next = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        val endKey = SimpleDateFormat("yyyy-MM", Locale.US).format(next.time) + "-01"
        val monthName = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_STAFF_ATTENDANCE)
            .whereGreaterThanOrEqualTo(FieldPath.documentId(), "$monthKey-01")
            .whereLessThan(FieldPath.documentId(), endKey)
            .get()
            .addOnSuccessListener { snapshot ->
                val present = mutableMapOf<String, Int>()
                val absent = mutableMapOf<String, Int>()
                val leave = mutableMapOf<String, Int>()

                for (doc in snapshot.documents) {
                    @Suppress("UNCHECKED_CAST")
                    val records = doc.get("records") as? Map<String, String> ?: continue
                    for ((uid, value) in records) {
                        val target = when (value) { "absent" -> absent; "leave" -> leave; else -> present }
                        target[uid] = (target[uid] ?: 0) + 1
                    }
                }

                val message = if (snapshot.isEmpty) {
                    "No attendance saved for this month yet."
                } else {
                    "${snapshot.size()} days recorded\n\n" + staff.joinToString("\n\n") { s ->
                        "${s.name}\nPresent ${present[s.uid] ?: 0}   Absent ${absent[s.uid] ?: 0}   Leave ${leave[s.uid] ?: 0}"
                    }
                }

                AlertDialog.Builder(this)
                    .setTitle(monthName)
                    .setMessage(message)
                    .setPositiveButton("Close", null)
                    .show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}