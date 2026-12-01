package com.example.schoolmgmt.common

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.ChatMessage
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendButton: Button

    private var teacherUid = ""
    private var teacherName = ""
    private var studentUid = ""
    private var studentName = ""
    private var classId = ""
    private var chatId = ""

    private var myUid = ""
    private var myName = "User"
    private var myRole = "student"
    private var teacherSide = false
    private var listener: ListenerRegistration? = null

    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    private val dayFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        myUid = FirebaseHelper.auth.currentUser?.uid ?: run { finish(); return }
        teacherUid = intent.getStringExtra(EXTRA_TEACHER_UID) ?: ""
        teacherName = intent.getStringExtra(EXTRA_TEACHER_NAME) ?: "Teacher"
        studentUid = intent.getStringExtra(EXTRA_STUDENT_UID) ?: ""
        studentName = intent.getStringExtra(EXTRA_STUDENT_NAME) ?: "Student"
        classId = intent.getStringExtra(EXTRA_CLASS_ID) ?: ""
        if (teacherUid.isEmpty() || studentUid.isEmpty()) {
            finish()
            return
        }

        chatId = "${teacherUid}_$studentUid"
        teacherSide = myUid == teacherUid

        container = findViewById(R.id.messagesContainer)
        scroll = findViewById(R.id.messageScroll)
        input = findViewById(R.id.messageInput)
        sendButton = findViewById(R.id.sendButton)

        findViewById<TextView>(R.id.titleText).text = if (teacherSide) studentName else teacherName
        findViewById<TextView>(R.id.subtitleText).text =
            if (teacherSide) "Class $classId  ·  chat with the student's family" else "Teacher"

        // Keep the header below the status bar and the input above the keyboard
        val root = findViewById<View>(R.id.rootLayout)
        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            header.setPadding(header.paddingLeft, dp(20) + bars.top, header.paddingRight, header.paddingBottom)
            v.setPadding(0, 0, 0, maxOf(bars.bottom, ime.bottom))
            insets
        }

        sendButton.setOnClickListener { send() }
        loadMyProfileThenListen()
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
    }

    private fun loadMyProfileThenListen() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(myUid).get()
            .addOnSuccessListener { doc ->
                myName = doc.getString("name") ?: "User"
                myRole = when {
                    teacherSide -> "teacher"
                    doc.getString("role") == "parent" -> "parent"
                    else -> "student"
                }
                startListening()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun startListening() {
        listener = FirebaseHelper.firestore.collection(FirebaseHelper.COL_CHATS)
            .document(chatId).collection("messages")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "Could not load messages: ${error.message}", Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val messages = snapshot.documents.mapNotNull { it.toObject(ChatMessage::class.java) }.reversed()
                render(messages)
                markRead(messages)
            }
    }

    // Clear my unread counter when the newest message is from the other side
    private fun markRead(messages: List<ChatMessage>) {
        val last = messages.lastOrNull() ?: return
        if (last.senderUid == myUid) return
        val field = if (teacherSide) "teacherUnread" else "studentUnread"
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_CHATS).document(chatId).update(field, 0)
    }

    private fun render(messages: List<ChatMessage>) {
        container.removeAllViews()

        if (messages.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No messages yet. Say hello 👋"
            tv.gravity = Gravity.CENTER
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            tv.setPadding(0, dp(40), 0, 0)
            container.addView(tv)
            return
        }

        var lastDay = ""
        for (m in messages) {
            val day = dayFormat.format(Date(m.timestamp))
            if (day != lastDay) {
                container.addView(dayHeader(day))
                lastDay = day
            }
            container.addView(bubble(m))
        }
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun dayHeader(text: String): View {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 11f
        tv.gravity = Gravity.CENTER
        tv.setTextColor(Color.parseColor("#78909C"))
        tv.setPadding(0, dp(10), 0, dp(6))
        return tv
    }

    private fun bubble(m: ChatMessage): View {
        val mine = m.senderUid == myUid

        val wrapper = LinearLayout(this)
        wrapper.orientation = LinearLayout.VERTICAL
        wrapper.gravity = if (mine) Gravity.END else Gravity.START
        val wrapperParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        wrapperParams.setMargins(0, dp(3), 0, dp(3))
        wrapper.layoutParams = wrapperParams

        if (!mine) {
            val name = TextView(this)
            name.text = m.senderName + if (m.senderRole == "parent") " (Parent)" else ""
            name.textSize = 11f
            name.setTextColor(Color.parseColor("#5C7AA8"))
            name.setPadding(dp(6), 0, 0, dp(2))
            wrapper.addView(name)
        }

        val text = TextView(this)
        text.text = m.text
        text.textSize = 15f
        text.maxWidth = (resources.displayMetrics.widthPixels * 0.78).toInt()
        text.setPadding(dp(14), dp(9), dp(14), dp(9))
        val bg = GradientDrawable()
        bg.cornerRadius = dp(16).toFloat()
        if (mine) {
            bg.setColor(Color.parseColor("#1565C0"))
            text.setTextColor(Color.WHITE)
        } else {
            bg.setColor(Color.WHITE)
            bg.setStroke(dp(1), Color.parseColor("#D6E4F5"))
            text.setTextColor(Color.parseColor("#0D2B4E"))
        }
        text.background = bg
        wrapper.addView(text)

        val time = TextView(this)
        time.text = timeFormat.format(Date(m.timestamp))
        time.textSize = 10f
        time.setTextColor(Color.parseColor("#90A4AE"))
        time.setPadding(dp(6), dp(2), dp(6), 0)
        wrapper.addView(time)

        return wrapper
    }

    private fun send() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        if (text.length > 1000) {
            Toast.makeText(this, "Message is too long (max 1000 characters)", Toast.LENGTH_SHORT).show()
            return
        }

        sendButton.isEnabled = false
        val now = System.currentTimeMillis()
        val db = FirebaseHelper.firestore
        val chatRef = db.collection(FirebaseHelper.COL_CHATS).document(chatId)
        val messageRef = chatRef.collection("messages").document()

        val chatData = hashMapOf<String, Any>(
            "chatId" to chatId,
            "teacherUid" to teacherUid,
            "teacherName" to teacherName,
            "studentUid" to studentUid,
            "studentName" to studentName,
            "classId" to classId,
            "lastMessage" to text.take(120),
            "lastSenderRole" to myRole,
            "lastTimestamp" to now,
            (if (teacherSide) "studentUnread" else "teacherUnread") to FieldValue.increment(1)
        )

        val batch = db.batch()
        batch.set(
            messageRef,
            mapOf(
                "senderUid" to myUid, "senderName" to myName, "senderRole" to myRole,
                "text" to text, "timestamp" to now
            )
        )
        batch.set(chatRef, chatData, SetOptions.merge())

        batch.commit()
            .addOnSuccessListener {
                input.text.clear()
                sendButton.isEnabled = true
            }
            .addOnFailureListener { e ->
                sendButton.isEnabled = true
                Toast.makeText(this, "Could not send: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_TEACHER_UID = "teacherUid"
        private const val EXTRA_TEACHER_NAME = "teacherName"
        private const val EXTRA_STUDENT_UID = "studentUid"
        private const val EXTRA_STUDENT_NAME = "studentName"
        private const val EXTRA_CLASS_ID = "classId"

        fun intent(
            context: Context, teacherUid: String, teacherName: String,
            studentUid: String, studentName: String, classId: String
        ): Intent = Intent(context, ChatActivity::class.java)
            .putExtra(EXTRA_TEACHER_UID, teacherUid)
            .putExtra(EXTRA_TEACHER_NAME, teacherName)
            .putExtra(EXTRA_STUDENT_UID, studentUid)
            .putExtra(EXTRA_STUDENT_NAME, studentName)
            .putExtra(EXTRA_CLASS_ID, classId)
    }
}