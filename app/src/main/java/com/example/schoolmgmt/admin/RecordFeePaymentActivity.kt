package com.example.schoolmgmt.admin

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.FeePayment
import com.example.schoolmgmt.util.DateUtil
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.PdfBuilders
import com.example.schoolmgmt.util.ReceiptHelper

private data class StudentEntry(
    val uid: String,
    val name: String,
    val classId: String,
    val rollNo: String,
    val admissionNo: String
)

class RecordFeePaymentActivity : AppCompatActivity() {

    private lateinit var classSpinner: Spinner
    private lateinit var studentSpinner: Spinner
    private lateinit var summaryText: TextView
    private lateinit var amountField: EditText
    private lateinit var dateField: EditText
    private lateinit var noteField: EditText
    private lateinit var saveButton: Button
    private lateinit var historyContainer: LinearLayout

    private val allStudents = mutableListOf<StudentEntry>()
    private val classIds = mutableListOf<String>()
    private val visibleStudents = mutableListOf<StudentEntry>()

    private var currentTotal = 0.0
    private var currentPayments: List<FeePayment> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_record_fee_payment)

        classSpinner = findViewById(R.id.classSpinner)
        studentSpinner = findViewById(R.id.studentSpinner)
        summaryText = findViewById(R.id.summaryText)
        amountField = findViewById(R.id.amountField)
        dateField = findViewById(R.id.dateField)
        noteField = findViewById(R.id.noteField)
        saveButton = findViewById(R.id.saveButton)
        historyContainer = findViewById(R.id.historyContainer)

        dateField.setText(DateUtil.today())

        classSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                showStudentsOfClass(classIds[position])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        studentSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val student = visibleStudents.getOrNull(position) ?: return
                loadSummaryAndHistory(student)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        saveButton.setOnClickListener { recordPayment() }
        loadStudents()
    }

    private fun loadStudents() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .whereEqualTo("role", "student")
            .get()
            .addOnSuccessListener { snapshot ->
                allStudents.clear()
                for (doc in snapshot.documents) {
                    val classId = doc.getString("classId") ?: ""
                    if (classId.isEmpty()) continue
                    allStudents.add(
                        StudentEntry(
                            doc.id, doc.getString("name") ?: "Unknown", classId,
                            doc.getString("rollNo") ?: "", doc.getString("admissionNo") ?: ""
                        )
                    )
                }

                classIds.clear()
                classIds.addAll(allStudents.map { it.classId }.distinct().sortedBy { classSortKey(it) })

                if (classIds.isEmpty()) {
                    Toast.makeText(this, "No students found", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, classIds)
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                classSpinner.adapter = adapter
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load students: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun showStudentsOfClass(classId: String) {
        visibleStudents.clear()
        visibleStudents.addAll(allStudents.filter { it.classId == classId }.sortedBy { it.name })

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, visibleStudents.map { it.name })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        studentSpinner.adapter = adapter

        summaryText.text = "Select a student to see their fee summary"
        historyContainer.removeAllViews()
    }

    private fun classSortKey(classId: String): Int =
        Regex("\\d+").find(classId)?.value?.toIntOrNull() ?: Int.MAX_VALUE

    private fun loadSummaryAndHistory(student: StudentEntry) {
        val db = FirebaseHelper.firestore
        db.collection(FirebaseHelper.COL_FEE_STRUCTURES).document(student.classId).get()
            .addOnSuccessListener { structureDoc ->
                currentTotal = structureDoc.getDouble("totalFee") ?: 0.0
                val dueDate = structureDoc.getString("dueDate") ?: ""

                db.collection(FirebaseHelper.COL_FEE_PAYMENTS).document(student.uid).collection("records").get()
                    .addOnSuccessListener { snapshot ->
                        val payments = snapshot.documents.mapNotNull { it.toObject(FeePayment::class.java) }
                            .sortedByDescending { it.timestamp }
                        currentPayments = payments

                        val paid = payments.sumOf { it.amount }
                        val due = currentTotal - paid
                        summaryText.text = buildString {
                            append("Total Fee: ${PdfBuilders.money(currentTotal)}   Paid: ${PdfBuilders.money(paid)}   Due: ${PdfBuilders.money(due)}")
                            if (dueDate.isNotEmpty()) append("\nLast date: ${DateUtil.pretty(dueDate)}")
                        }

                        // Keep the total on the student's profile so the Reports screen stays fast
                        db.collection(FirebaseHelper.COL_USERS).document(student.uid).update("feePaid", paid)

                        renderHistory(student, payments)
                    }
            }
    }

    private fun renderHistory(student: StudentEntry, payments: List<FeePayment>) {
        historyContainer.removeAllViews()
        if (payments.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No payments recorded yet"
            historyContainer.addView(tv)
            return
        }

        for (p in payments) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(0, 8, 0, 8)

            val info = TextView(this)
            info.text = "${p.date} — ${PdfBuilders.money(p.amount)}\n${ReceiptHelper.receiptNo(p)}" +
                    if (p.note.isNotEmpty()) "  ·  ${p.note}" else ""
            info.textSize = 13f
            info.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val receipt = Button(this)
            receipt.text = "Receipt"
            receipt.setOnClickListener {
                ReceiptHelper.share(
                    this, student.name, student.classId, student.rollNo, student.admissionNo,
                    p, currentPayments, currentTotal
                )
            }

            row.addView(info)
            row.addView(receipt)
            historyContainer.addView(row)
        }
    }

    private fun recordPayment() {
        val student = visibleStudents.getOrNull(studentSpinner.selectedItemPosition)
        if (student == null) {
            Toast.makeText(this, "Select a class and student first", Toast.LENGTH_SHORT).show()
            return
        }

        val amount = amountField.text.toString().trim().toDoubleOrNull()
        val date = dateField.text.toString().trim()
        val note = noteField.text.toString().trim()

        if (amount == null || amount <= 0 || DateUtil.daysUntil(date) == null) {
            Toast.makeText(this, "Enter a valid amount and a date like 2026-12-05", Toast.LENGTH_LONG).show()
            return
        }

        saveButton.isEnabled = false
        val paymentRef = FirebaseHelper.firestore.collection(FirebaseHelper.COL_FEE_PAYMENTS)
            .document(student.uid).collection("records").document()

        val payment = FeePayment(
            paymentId = paymentRef.id,
            studentId = student.uid,
            amount = amount,
            date = date,
            note = note,
            recordedBy = FirebaseHelper.auth.currentUser?.email ?: "admin"
        )

        paymentRef.set(payment)
            .addOnSuccessListener {
                saveButton.isEnabled = true
                amountField.text.clear()
                noteField.text.clear()
                dateField.setText(DateUtil.today())

                val updated = currentPayments + payment
                AlertDialog.Builder(this)
                    .setTitle("Payment recorded")
                    .setMessage("${PdfBuilders.money(amount)} received from ${student.name}. Share the receipt now?")
                    .setPositiveButton("Share receipt") { _, _ ->
                        ReceiptHelper.share(
                            this, student.name, student.classId, student.rollNo, student.admissionNo,
                            payment, updated, currentTotal
                        )
                    }
                    .setNegativeButton("Not now", null)
                    .show()

                loadSummaryAndHistory(student)
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}