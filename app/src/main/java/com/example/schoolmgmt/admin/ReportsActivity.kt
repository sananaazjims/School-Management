package com.example.schoolmgmt.admin

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.DateUtil
import com.example.schoolmgmt.util.FileShare
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.StackedBarChartView
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FieldPath
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ReportsActivity : AppCompatActivity() {

    private class Stu(val uid: String, val name: String, val classId: String, val rollNo: String, var paid: Double?)
    private class Fee(val total: Double, val dueDate: String)

    private val students = mutableListOf<Stu>()
    private var teacherCount = 0
    private val fees = mutableMapOf<String, Fee>()

    private lateinit var statusText: TextView
    private lateinit var feeChart: StackedBarChartView
    private lateinit var attendanceChart: StackedBarChartView
    private lateinit var strengthChart: StackedBarChartView
    private lateinit var defaultersContainer: LinearLayout

    private val green = Color.parseColor("#2E7D32")
    private val orange = Color.parseColor("#EF6C00")
    private val red = Color.parseColor("#C62828")
    private val blue = Color.parseColor("#1565C0")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reports)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        statusText = findViewById(R.id.statusText)
        feeChart = findViewById(R.id.feeChart)
        attendanceChart = findViewById(R.id.attendanceChart)
        strengthChart = findViewById(R.id.strengthChart)
        defaultersContainer = findViewById(R.id.defaultersContainer)

        findViewById<View>(R.id.exportButton).setOnClickListener { exportCsv() }
        load()
    }

    // ---------------- Loading ----------------

    private fun load() {
        statusText.text = "Loading…"
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).get()
            .addOnSuccessListener { snapshot ->
                students.clear()
                teacherCount = 0
                for (doc in snapshot.documents) {
                    when (doc.getString("role")) {
                        "teacher" -> teacherCount++
                        "student" -> {
                            val classId = doc.getString("classId") ?: ""
                            if (classId.isNotEmpty()) {
                                students.add(
                                    Stu(
                                        doc.id, doc.getString("name") ?: "Unknown", classId,
                                        doc.getString("rollNo") ?: "", doc.getDouble("feePaid")
                                    )
                                )
                            }
                        }
                    }
                }
                backfillThenContinue()
            }
            .addOnFailureListener { e ->
                statusText.text = "Could not load"
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Older students don't have a saved fee total yet. Work it out once from their payments.
    private fun backfillThenContinue() {
        val db = FirebaseHelper.firestore
        val missing = students.filter { it.paid == null }
        if (missing.isEmpty()) {
            loadFees()
            return
        }

        statusText.text = "Preparing fee totals for ${missing.size} students…"
        val tasks = missing.map { s ->
            db.collection(FirebaseHelper.COL_FEE_PAYMENTS).document(s.uid).collection("records").get()
        }
        Tasks.whenAllComplete(tasks).addOnSuccessListener {
            missing.forEachIndexed { i, s ->
                val t = tasks[i]
                if (t.isSuccessful) {
                    val sum = t.result.documents.sumOf { it.getDouble("amount") ?: 0.0 }
                    s.paid = sum
                    db.collection(FirebaseHelper.COL_USERS).document(s.uid).update("feePaid", sum)
                }
            }
            loadFees()
        }
    }

    private fun loadFees() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_FEE_STRUCTURES).get()
            .addOnSuccessListener { snapshot ->
                fees.clear()
                for (doc in snapshot.documents) {
                    fees[doc.id] = Fee(doc.getDouble("totalFee") ?: 0.0, doc.getString("dueDate") ?: "")
                }
                showReports()
            }
            .addOnFailureListener { e ->
                statusText.text = "Could not load"
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // ---------------- Showing ----------------

    private fun showReports() {
        val classes = students.map { it.classId }.distinct()
            .sortedWith(compareBy({ classSortKey(it) }, { it }))

        var collected = 0.0
        var pending = 0.0
        val feeRows = mutableListOf<StackedBarChartView.Row>()
        val strengthRows = mutableListOf<StackedBarChartView.Row>()
        val defaulters = mutableListOf<Triple<Stu, Double, Boolean>>()   // student, amount due, overdue

        for (c in classes) {
            val inClass = students.filter { it.classId == c }
            val fee = fees[c]?.total ?: 0.0
            val overdue = (DateUtil.daysUntil(fees[c]?.dueDate ?: "") ?: 0) < 0

            val paidSum = inClass.sumOf { it.paid ?: 0.0 }
            val dueSum = inClass.sumOf { maxOf(0.0, fee - (it.paid ?: 0.0)) }
            collected += paidSum
            pending += dueSum

            feeRows.add(
                StackedBarChartView.Row(
                    c, listOf(paidSum.toFloat(), dueSum.toFloat()),
                    if (fee > 0) "₹${compact(dueSum)} due" else "no fee set"
                )
            )
            strengthRows.add(StackedBarChartView.Row(c, listOf(inClass.size.toFloat()), "${inClass.size}"))

            if (fee > 0) {
                for (s in inClass) {
                    val due = fee - (s.paid ?: 0.0)
                    if (due > 0) defaulters.add(Triple(s, due, overdue))
                }
            }
        }

        findViewById<TextView>(R.id.statStudents).text = students.size.toString()
        findViewById<TextView>(R.id.statTeachers).text = teacherCount.toString()
        findViewById<TextView>(R.id.statCollected).text = "₹" + compact(collected)
        findViewById<TextView>(R.id.statPending).text = "₹" + compact(pending)

        val rate = if (collected + pending > 0) (collected * 100 / (collected + pending)).toInt() else 0
        findViewById<TextView>(R.id.feeTitle).text = "FEES BY CLASS  ·  $rate% COLLECTED"
        statusText.text = "${classes.size} classes"

        feeChart.setData(feeRows, listOf(green, orange))
        strengthChart.setData(strengthRows, listOf(blue))
        showDefaulters(defaulters)
        loadAttendance(classes)
    }

    private fun showDefaulters(list: List<Triple<Stu, Double, Boolean>>) {
        defaultersContainer.removeAllViews()
        val title = findViewById<TextView>(R.id.defaultersTitle)

        if (list.isEmpty()) {
            title.text = "FEE DEFAULTERS"
            val tv = TextView(this)
            tv.text = "No pending fees 🎉"
            tv.setPadding(0, dp(10), 0, 0)
            defaultersContainer.addView(tv)
            return
        }

        val sorted = list.sortedByDescending { it.second }
        val shown = sorted.take(25)
        title.text = if (sorted.size > shown.size) "FEE DEFAULTERS  ·  TOP 25 OF ${sorted.size}" else "FEE DEFAULTERS  ·  ${sorted.size}"

        for ((s, due, overdue) in shown) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(0, dp(10), 0, dp(10))

            val texts = LinearLayout(this)
            texts.orientation = LinearLayout.VERTICAL
            texts.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val name = TextView(this)
            name.text = s.name
            name.textSize = 14f
            name.setTypeface(null, Typeface.BOLD)
            name.setTextColor(Color.parseColor("#0D47A1"))

            val sub = TextView(this)
            sub.text = "Class ${s.classId}" + (if (s.rollNo.isNotEmpty()) "  ·  Roll ${s.rollNo}" else "") +
                    (if (overdue) "  ·  Overdue" else "")
            sub.textSize = 12f
            sub.setTextColor(if (overdue) red else Color.parseColor("#5C7AA8"))

            texts.addView(name)
            texts.addView(sub)

            val amount = TextView(this)
            amount.text = "₹" + String.format(Locale.US, "%.0f", due)
            amount.textSize = 14f
            amount.setTypeface(null, Typeface.BOLD)
            amount.setTextColor(red)

            row.addView(texts)
            row.addView(amount)
            defaultersContainer.addView(row)
        }
    }

    private fun loadAttendance(classes: List<String>) {
        val now = Calendar.getInstance()
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(now.time)
        val next = (now.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        val endKey = SimpleDateFormat("yyyy-MM", Locale.US).format(next.time) + "-01"
        findViewById<TextView>(R.id.attendanceTitle).text =
            "ATTENDANCE IN " + SimpleDateFormat("MMMM", Locale.ENGLISH).format(now.time).uppercase()

        val db = FirebaseHelper.firestore
        val tasks = classes.map { c ->
            db.collection(FirebaseHelper.COL_ATTENDANCE).document(c).collection("records")
                .whereGreaterThanOrEqualTo(FieldPath.documentId(), "$monthKey-01")
                .whereLessThan(FieldPath.documentId(), endKey)
                .get()
        }

        Tasks.whenAllComplete(tasks).addOnSuccessListener {
            val rows = classes.mapIndexed { i, c ->
                var present = 0
                var absent = 0
                val t = tasks[i]
                if (t.isSuccessful) {
                    for (doc in t.result.documents) {
                        for (v in (doc.data ?: emptyMap()).values) {
                            if (v == "present") present++ else if (v == "absent") absent++
                        }
                    }
                }
                val total = present + absent
                StackedBarChartView.Row(
                    c, listOf(present.toFloat(), absent.toFloat()),
                    if (total == 0) "—" else "${present * 100 / total}%"
                )
            }
            attendanceChart.setData(rows, listOf(green, red))
        }
    }

    // ---------------- Export ----------------

    private fun exportCsv() {
        if (students.isEmpty()) {
            Toast.makeText(this, "Nothing to export yet", Toast.LENGTH_SHORT).show()
            return
        }

        val sb = StringBuilder("Class,Roll No,Student,Total Fee,Paid,Due\n")
        val sorted = students.sortedWith(
            compareBy({ classSortKey(it.classId) }, { it.classId }, { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name })
        )
        for (s in sorted) {
            val fee = fees[s.classId]?.total ?: 0.0
            val paid = s.paid ?: 0.0
            val line = listOf(
                s.classId, s.rollNo, s.name,
                String.format(Locale.US, "%.2f", fee),
                String.format(Locale.US, "%.2f", paid),
                String.format(Locale.US, "%.2f", maxOf(0.0, fee - paid))
            ).joinToString(",") { csv(it) }
            sb.append(line).append('\n')
        }

        try {
            val file = File(FileShare.exportsDir(this), "fee_report_${DateUtil.today()}.csv")
            file.writeText("\uFEFF" + sb.toString())   // BOM so Excel reads names correctly
            FileShare.share(this, file, "text/csv", "Share fee report")
        } catch (e: Exception) {
            Toast.makeText(this, "Could not create the file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // ---------------- Helpers ----------------

    private fun csv(field: String): String =
        if (field.contains(',') || field.contains('"') || field.contains('\n')) "\"" + field.replace("\"", "\"\"") + "\"" else field

    private fun compact(v: Double): String = when {
        v >= 10_000_000 -> String.format(Locale.US, "%.1fCr", v / 10_000_000)
        v >= 100_000 -> String.format(Locale.US, "%.1fL", v / 100_000)
        v >= 1_000 -> String.format(Locale.US, "%.1fK", v / 1_000)
        else -> v.toLong().toString()
    }

    private fun classSortKey(classId: String): Int =
        Regex("\\d+").find(classId)?.value?.toIntOrNull() ?: Int.MAX_VALUE

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}