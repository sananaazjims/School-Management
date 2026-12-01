package com.example.schoolmgmt.admin

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.SupportTicket
import com.example.schoolmgmt.util.FirebaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SupportTicketsActivity : AppCompatActivity() {

    private lateinit var tabGroup: RadioGroup
    private lateinit var container: LinearLayout
    private val allTickets = mutableListOf<SupportTicket>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_support_tickets)

        tabGroup = findViewById(R.id.tabGroup)
        container = findViewById(R.id.ticketsContainer)
        tabGroup.setOnCheckedChangeListener { _, _ -> render() }

        loadTickets()
    }

    private fun loadTickets() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SUPPORT_TICKETS)
            .get()
            .addOnSuccessListener { snapshot ->
                allTickets.clear()
                allTickets.addAll(snapshot.documents.mapNotNull { it.toObject(SupportTicket::class.java) })
                render()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render() {
        container.removeAllViews()
        val showingOpen = tabGroup.checkedRadioButtonId == R.id.openTab
        val filtered = allTickets
            .filter { (it.status == "open") == showingOpen }
            .sortedByDescending { it.timestamp }

        if (filtered.isEmpty()) {
            val tv = TextView(this)
            tv.text = if (showingOpen) "No open requests" else "No resolved requests"
            container.addView(tv)
            return
        }

        val timeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        for (t in filtered) {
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

            val who = TextView(this)
            val classPart = if (t.classId.isNotEmpty()) " (Class ${t.classId})" else ""
            who.text = "${t.studentName}$classPart"
            who.textSize = 13f
            who.setTextColor(Color.GRAY)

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

            card.addView(who)
            card.addView(subject)
            card.addView(message)
            card.addView(date)

            if (t.status == "open") {
                val replyField = EditText(this)
                replyField.hint = "Type your reply"
                replyField.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                replyField.minLines = 2
                replyField.gravity = android.view.Gravity.TOP

                val sendButton = Button(this)
                sendButton.text = "Send Reply & Mark Resolved"
                sendButton.setOnClickListener {
                    val reply = replyField.text.toString().trim()
                    if (reply.isEmpty()) {
                        Toast.makeText(this, "Type a reply first", Toast.LENGTH_SHORT).show()
                    } else {
                        sendReply(t, reply)
                    }
                }

                card.addView(replyField)
                card.addView(sendButton)
            } else {
                val reply = TextView(this)
                reply.text = "Your reply:\n${t.reply}"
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

    private fun sendReply(ticket: SupportTicket, reply: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SUPPORT_TICKETS)
            .document(ticket.ticketId)
            .update(
                mapOf(
                    "reply" to reply,
                    "status" to "resolved",
                    "repliedAt" to System.currentTimeMillis()
                )
            )
            .addOnSuccessListener {
                Toast.makeText(this, "Reply sent", Toast.LENGTH_SHORT).show()
                loadTickets()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}