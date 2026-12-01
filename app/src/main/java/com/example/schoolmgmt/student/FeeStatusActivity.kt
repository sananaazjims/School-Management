package com.example.schoolmgmt.student

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.FeePayment
import com.example.schoolmgmt.util.DateUtil
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.PdfBuilders
import com.example.schoolmgmt.util.ReceiptHelper

class FeeStatusActivity : AppCompatActivity() {

    private var studentName = ""
    private var classId = ""
    private var rollNo = ""
    private var admissionNo = ""
    private var totalFee = 0.0
    private var payments: List<FeePayment> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fee_status)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        load()
    }

    private fun load() {
        val uid = FirebaseHelper.studentUid ?: return
        val db = FirebaseHelper.firestore

        db.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                studentName = doc.getString("name") ?: "Student"
                classId = doc.getString("classId") ?: ""
                rollNo = doc.getString("rollNo") ?: ""
                admissionNo = doc.getString("admissionNo") ?: ""
                findViewById<TextView>(R.id.subtitleText).text = "$studentName  ·  Class $classId"

                if (classId.isEmpty()) {
                    findViewById<TextView>(R.id.dueDateText).text = "No class assigned to your account"
                    return@addOnSuccessListener
                }

                db.collection(FirebaseHelper.COL_FEE_STRUCTURES).document(classId).get()
                    .addOnSuccessListener { structureDoc ->
                        totalFee = structureDoc.getDouble("totalFee") ?: 0.0
                        val dueDate = structureDoc.getString("dueDate") ?: ""

                        db.collection(FirebaseHelper.COL_FEE_PAYMENTS).document(uid).collection("records").get()
                            .addOnSuccessListener { snapshot ->
                                payments = snapshot.documents.mapNotNull { it.toObject(FeePayment::class.java) }
                                    .sortedByDescending { it.timestamp }
                                showSummary(dueDate)
                                renderHistory()
                            }
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun showSummary(dueDate: String) {
        val paid = payments.sumOf { it.amount }
        val due = totalFee - paid

        findViewById<TextView>(R.id.totalValue).text = PdfBuilders.money(totalFee)
        findViewById<TextView>(R.id.paidValue).text = PdfBuilders.money(paid)
        findViewById<TextView>(R.id.dueValue).text = PdfBuilders.money(maxOf(0.0, due))

        val note = findViewById<TextView>(R.id.dueDateText)
        val days = DateUtil.daysUntil(dueDate)
        val green = Color.parseColor("#2E7D32")
        val red = Color.parseColor("#C62828")
        val grey = Color.parseColor("#607D8B")

        when {
            totalFee <= 0 -> { note.text = "The fee for your class hasn't been set yet."; note.setTextColor(grey) }
            due <= 0 -> { note.text = "✓ Fully paid. Thank you!"; note.setTextColor(green) }
            days == null -> { note.text = "Please pay the balance at the school office."; note.setTextColor(grey) }
            days < 0 -> {
                note.text = "⚠ Overdue by ${-days} day(s). The last date was ${DateUtil.pretty(dueDate)}."
                note.setTextColor(red)
            }
            days == 0 -> { note.text = "⚠ The last date to pay is today."; note.setTextColor(red) }
            else -> {
                note.text = "Last date to pay: ${DateUtil.pretty(dueDate)} (in $days days)"
                note.setTextColor(if (days <= 3) red else grey)
            }
        }
    }

    private fun renderHistory() {
        val container = findViewById<LinearLayout>(R.id.historyContainer)
        container.removeAllViews()

        if (payments.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No payments recorded yet"
            container.addView(tv)
            return
        }

        for (p in payments) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.admin_card_bg)
            card.elevation = dp(2).toFloat()
            card.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, dp(10))
            card.layoutParams = params

            val amount = TextView(this)
            amount.text = PdfBuilders.money(p.amount)
            amount.textSize = 18f
            amount.setTypeface(null, Typeface.BOLD)
            amount.setTextColor(Color.parseColor("#2E7D32"))

            val details = TextView(this)
            details.text = "${DateUtil.pretty(p.date)}  ·  ${ReceiptHelper.receiptNo(p)}" +
                    if (p.note.isNotEmpty()) "\n${p.note}" else ""
            details.textSize = 12f
            details.setTextColor(Color.parseColor("#546E7A"))

            val share = Button(this)
            share.text = "Share receipt (PDF)"
            share.setOnClickListener {
                ReceiptHelper.share(this, studentName, classId, rollNo, admissionNo, p, payments, totalFee)
            }

            card.addView(amount)
            card.addView(details)
            card.addView(share)
            container.addView(card)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}