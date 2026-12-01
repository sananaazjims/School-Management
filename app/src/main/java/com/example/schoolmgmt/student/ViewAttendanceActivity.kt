package com.example.schoolmgmt.student

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.FieldPath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ViewAttendanceActivity : AppCompatActivity() {

    private lateinit var monthYearText: TextView
    private lateinit var calendarContainer: LinearLayout
    private var studentClassId: String = ""
    private val calendar = Calendar.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_attendance)

        monthYearText = findViewById(R.id.monthYearText)
        calendarContainer = findViewById(R.id.calendarContainer)

        findViewById<Button>(R.id.prevMonthButton).setOnClickListener {
            calendar.add(Calendar.MONTH, -1)
            loadMonthAttendance()
        }
        findViewById<Button>(R.id.nextMonthButton).setOnClickListener {
            calendar.add(Calendar.MONTH, 1)
            loadMonthAttendance()
        }

        loadStudentClassThenAttendance()
    }

    private fun loadStudentClassThenAttendance() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                studentClassId = doc.getString("classId") ?: ""
                if (studentClassId.isEmpty()) {
                    Toast.makeText(this, "No class assigned to your account", Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }
                loadMonthAttendance()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadMonthAttendance() {
        val uid = FirebaseHelper.studentUid ?: return
        if (studentClassId.isEmpty()) return

        val monthKeyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthDisplayFormat = SimpleDateFormat("MMMM yyyy", Locale.US)
        monthYearText.text = monthDisplayFormat.format(calendar.time)

        val startKey = monthKeyFormat.format(calendar.time) + "-01"
        val endCal = calendar.clone() as Calendar
        endCal.add(Calendar.MONTH, 1)
        val endKey = monthKeyFormat.format(endCal.time) + "-01"

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_ATTENDANCE)
            .document(studentClassId)
            .collection("records")
            .whereGreaterThanOrEqualTo(FieldPath.documentId(), startKey)
            .whereLessThan(FieldPath.documentId(), endKey)
            .get()
            .addOnSuccessListener { snapshot ->
                val statusByDay = mutableMapOf<Int, String>()
                for (doc in snapshot.documents) {
                    val status = doc.getString(uid) ?: continue
                    val day = doc.id.substringAfterLast("-").toIntOrNull() ?: continue
                    statusByDay[day] = status
                }
                renderCalendar(statusByDay)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load attendance: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun renderCalendar(statusByDay: Map<Int, String>) {
        calendarContainer.removeAllViews()

        val cal = calendar.clone() as Calendar
        cal.set(Calendar.DAY_OF_MONTH, 1)

        // Calendar.DAY_OF_WEEK: Sunday=1 ... Saturday=7. Convert so Monday=0 ... Sunday=6.
        val firstDayOfWeek = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        var dayCounter = 1
        var firstRow = true

        while (dayCounter <= daysInMonth) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )

            for (col in 0 until 7) {
                val cell = TextView(this)
                cell.layoutParams = LinearLayout.LayoutParams(0, 130, 1f)
                cell.gravity = Gravity.CENTER

                if (firstRow && col < firstDayOfWeek) {
                    cell.text = ""
                } else if (dayCounter <= daysInMonth) {
                    cell.text = dayCounter.toString()
                    when (statusByDay[dayCounter]) {
                        "present" -> {
                            cell.setBackgroundColor(Color.parseColor("#4CAF50"))
                            cell.setTextColor(Color.WHITE)
                        }
                        "absent" -> {
                            cell.setBackgroundColor(Color.parseColor("#E53935"))
                            cell.setTextColor(Color.WHITE)
                        }
                        else -> {
                            cell.setBackgroundColor(Color.TRANSPARENT)
                            cell.setTextColor(Color.BLACK)
                        }
                    }
                    dayCounter++
                } else {
                    cell.text = ""
                }
                row.addView(cell)
            }

            calendarContainer.addView(row)
            firstRow = false
        }
    }
}