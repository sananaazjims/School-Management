package com.example.schoolmgmt.student

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.SupportTicket
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SupportActivity : AppCompatActivity() {

    private lateinit var subjectField: EditText
    private lateinit var messageField: EditText
    private lateinit var sendButton: Button
    private lateinit var container: LinearLayout

    private var studentName = "Student"
    private var classId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_support)

        subjectField = findViewById(R.id.subjectField)
        messageField = findViewById(R.id.messageField)
        sendButton = findViewById(R.id.sendButton)
        container = findViewById(R.id.ticketsContainer)

        sendButton.setOnClickListener { sendTicket() }
        loadProfileThenTickets()
    }

    override fun onResume() {
        super.onResume()
        LastSeenStore.markSeen(this, "support") // clears the red badge on the dashboard
    }

    private fun loadProfileThenTickets() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                studentName = doc.getString("name") ?: "Student"
                classId = doc.getString("classId") ?: ""
                loadTickets()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun sendTicket() {
        val uid = FirebaseHelper.studentUid ?: return
        val subject = subjectField.text.toString().trim()
        val message = messageField.text.toString().trim()

        if (subject.isEmpty() || message.isEmpty()) {
            Toast.makeText(this, "Enter a subject and a message", Toast.LENGTH_SHORT).show()
            return
        }

        sendButton.isEnabled = false
        val ref = FirebaseHelper.firestore.collection(FirebaseHelper.COL_SUPPORT_TICKETS).document()
        val ticket = SupportTicket(
            ticketId = ref.id,
            studentId = uid,
            studentName = studentName,
            classId = classId,
            subject = subject,
            message = message
        )

        ref.set(ticket)
            .addOnSuccessListener {
                sendButton.isEnabled = true
                subjectField.text.clear()
                messageField.text.clear()
                Toast.makeText(this, "Sent to admin", Toast.LENGTH_SHORT).show()
                loadTickets()
            }
            .addOnFailureListener { e ->
                sendButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadTickets() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SUPPORT_TICKETS)
            .whereEqualTo("studentId", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val tickets = snapshot.documents.mapNotNull { it.toObject(SupportTicket::class.java) }
                    .sortedByDescending { it.timestamp }
                render(tickets)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load tickets: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render(tickets: List<SupportTicket>) {
        container.removeAllViews()
        if (tickets.isEmpty()) {
            val tv = TextView(this)
            tv.text = "You haven't sent any messages yet"
            container.addView(tv)
            return
        }

        val timeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        for (t in tickets) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.tile_bg)
            card.elevation = dp(3).toFloat()
            card.setPadding(dp(14), dp(14), dp(14), dp(14))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, dp(12))
            card.layoutParams = params

            val subject = TextView(this)
            subject.text = t.subject
            subject.textSize = 15f
            subject.setTypeface(null, Typeface.BOLD)

            val message = TextView(this)
            message.text = t.message
            message.textSize = 14f
            message.setPadding(0, dp(4), 0, 0)

            val date = TextView(this)
            date.text = timeFormat.format(Date(t.timestamp))
            date.textSize = 11f
            date.setTextColor(Color.GRAY)
            date.setPadding(0, dp(6), 0, 0)

            val status = TextView(this)
            val resolved = t.status == "resolved"
            status.text = if (resolved) "Status: Resolved" else "Status: Open (waiting for reply)"
            status.textSize = 13f
            status.setTypeface(null, Typeface.BOLD)
            status.setTextColor(Color.parseColor(if (resolved) "#2E7D32" else "#EF6C00"))
            status.setPadding(0, dp(8), 0, 0)

            card.addView(subject)
            card.addView(message)
            card.addView(date)
            card.addView(status)

            if (t.reply.isNotEmpty()) {
                val reply = TextView(this)
                reply.text = "Reply from admin:\n${t.reply}"
                reply.textSize = 14f
                reply.setBackgroundColor(Color.parseColor("#E8F5E9"))
                reply.setPadding(dp(10), dp(8), dp(10), dp(8))
                val replyParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
                replyParams.setMargins(0, dp(8), 0, 0)
                reply.layoutParams = replyParams
                card.addView(reply)
            }

            container.addView(card)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}