package com.example.schoolmgmt.common

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.ChatSummary
import com.example.schoolmgmt.util.ActiveStudent
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MessagesActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout
    private lateinit var subtitleText: TextView

    private var myUid = ""
    private var ready = false
    private var isTeacher = false

    // Teacher mode
    private var teacherName = ""
    private var teacherClassIds: List<String> = emptyList()

    // Student / parent mode (the student is the child being viewed)
    private var studentUid = ""
    private var studentName = ""
    private var studentClass = ""

    private var chats: List<ChatSummary> = emptyList()
    private var listener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_messages)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        container = findViewById(R.id.chatsContainer)
        subtitleText = findViewById(R.id.subtitleText)

        findViewById<View>(R.id.classUpdatesButton).setOnClickListener {
            startActivity(Intent(this, ClassUpdatesActivity::class.java))
        }
        findViewById<View>(R.id.newMessageButton).setOnClickListener {
            if (ready) startNewChat()
        }

        loadContext()
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
    }

    // ---------------- Who is using this screen ----------------

    private fun loadContext() {
        myUid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(myUid).get()
            .addOnSuccessListener { doc ->
                if (doc.getString("role") == "teacher") {
                    isTeacher = true
                    teacherName = doc.getString("name") ?: "Teacher"
                    val own = doc.getString("classId") ?: ""
                    val classTeacher = doc.getBoolean("classTeacher") ?: false

                    @Suppress("UNCHECKED_CAST")
                    val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                    teacherClassIds = (
                            listOfNotNull(if (classTeacher && own.isNotEmpty()) own else null) +
                                    assignments.mapNotNull { it["classId"] }
                            ).distinct().sortedWith(compareBy({ classSortKey(it) }, { it }))

                    subtitleText.text = "Parents and students"
                    ready = true
                    startListening()
                } else {
                    ActiveStudent.ensureLoaded {
                        val sUid = FirebaseHelper.studentUid ?: return@ensureLoaded
                        studentUid = sUid
                        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(sUid).get()
                            .addOnSuccessListener { s ->
                                studentName = s.getString("name") ?: "Student"
                                studentClass = s.getString("classId") ?: ""
                                subtitleText.text = "Teachers of $studentName"
                                ready = true
                                startListening()
                            }
                    }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun startListening() {
        val field = if (isTeacher) "teacherUid" else "studentUid"
        val value = if (isTeacher) myUid else studentUid
        listener?.remove()
        listener = FirebaseHelper.firestore.collection(FirebaseHelper.COL_CHATS)
            .whereEqualTo(field, value)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "Could not load chats: ${error.message}", Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                chats = snapshot.documents.mapNotNull { it.toObject(ChatSummary::class.java) }
                    .sortedByDescending { it.lastTimestamp }
                render()
            }
    }

    // ---------------- Conversation list ----------------

    private fun render() {
        container.removeAllViews()

        if (chats.isEmpty()) {
            val tv = TextView(this)
            tv.text = if (isTeacher) "No conversations yet.\nTap \"New Message\" to write to a student's family."
            else "No conversations yet.\nTap \"New Message\" to write to a teacher."
            tv.gravity = Gravity.CENTER
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            tv.setPadding(0, dp(40), 0, 0)
            container.addView(tv)
            return
        }

        for (c in chats) container.addView(makeRow(c))
    }

    private fun makeRow(c: ChatSummary): View {
        val title = if (isTeacher) c.studentName else c.teacherName
        val unread = if (isTeacher) c.teacherUnread else c.studentUnread
        val mine = if (isTeacher) c.lastSenderRole == "teacher" else c.lastSenderRole != "teacher"

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setBackgroundResource(R.drawable.admin_card_bg)
        row.elevation = dp(1).toFloat()
        row.setPadding(dp(12), dp(12), dp(12), dp(12))
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 0, 0, dp(8))
        row.layoutParams = params

        val avatar = TextView(this)
        avatar.text = title.firstOrNull()?.uppercase() ?: "?"
        avatar.textSize = 18f
        avatar.setTypeface(null, Typeface.BOLD)
        avatar.setTextColor(Color.parseColor("#1565C0"))
        avatar.gravity = Gravity.CENTER
        val circle = GradientDrawable()
        circle.shape = GradientDrawable.OVAL
        circle.setColor(Color.parseColor("#E3F2FD"))
        avatar.background = circle
        avatar.layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val textsParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        textsParams.setMargins(dp(12), 0, dp(8), 0)
        texts.layoutParams = textsParams

        val name = TextView(this)
        name.text = if (isTeacher && c.classId.isNotEmpty()) "$title  ·  ${c.classId}" else title
        name.textSize = 15f
        name.setTypeface(null, if (unread > 0) Typeface.BOLD else Typeface.NORMAL)
        name.setTextColor(Color.parseColor("#0D47A1"))

        val preview = TextView(this)
        preview.text = (if (mine) "You: " else "") + c.lastMessage
        preview.textSize = 13f
        preview.maxLines = 1
        preview.ellipsize = android.text.TextUtils.TruncateAt.END
        preview.setTextColor(Color.parseColor(if (unread > 0) "#37474F" else "#78909C"))

        texts.addView(name)
        texts.addView(preview)

        val side = LinearLayout(this)
        side.orientation = LinearLayout.VERTICAL
        side.gravity = Gravity.END

        val time = TextView(this)
        time.text = formatTime(c.lastTimestamp)
        time.textSize = 11f
        time.setTextColor(Color.parseColor("#90A4AE"))
        side.addView(time)

        if (unread > 0) {
            val badge = TextView(this)
            badge.text = if (unread > 99) "99+" else unread.toString()
            badge.setBackgroundResource(R.drawable.badge_count_bg)
            badge.setTextColor(Color.WHITE)
            badge.textSize = 11f
            badge.setTypeface(null, Typeface.BOLD)
            badge.gravity = Gravity.CENTER
            badge.minWidth = dp(20)
            badge.setPadding(dp(5), dp(1), dp(5), dp(1))
            val badgeParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            badgeParams.setMargins(0, dp(6), 0, 0)
            side.addView(badge, badgeParams)
        }

        row.addView(avatar)
        row.addView(texts)
        row.addView(side)
        row.setOnClickListener {
            startActivity(
                ChatActivity.intent(this, c.teacherUid, c.teacherName, c.studentUid, c.studentName, c.classId)
            )
        }
        return row
    }

    private fun formatTime(ts: Long): String {
        if (ts == 0L) return ""
        val then = Calendar.getInstance().apply { timeInMillis = ts }
        val now = Calendar.getInstance()
        val sameDay = then.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                then.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        return SimpleDateFormat(if (sameDay) "hh:mm a" else "dd MMM", Locale.getDefault()).format(Date(ts))
    }

    // ---------------- Starting a new chat ----------------

    private fun startNewChat() {
        if (isTeacher) pickClass() else pickTeacher()
    }

    private fun pickClass() {
        if (teacherClassIds.isEmpty()) {
            Toast.makeText(this, "You have no class assigned yet", Toast.LENGTH_LONG).show()
            return
        }
        if (teacherClassIds.size == 1) {
            pickStudent(teacherClassIds[0])
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Choose a class")
            .setItems(teacherClassIds.toTypedArray()) { _, i -> pickStudent(teacherClassIds[i]) }
            .show()
    }

    private fun pickStudent(classId: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .whereEqualTo("role", "student")
            .whereEqualTo("classId", classId)
            .get()
            .addOnSuccessListener { snapshot ->
                val students = snapshot.documents.map { d ->
                    val roll = d.getString("rollNo") ?: ""
                    Triple(d.id, d.getString("name") ?: "Student", if (roll.isNotEmpty()) "Roll $roll" else "")
                }.sortedBy { it.second }

                if (students.isEmpty()) {
                    Toast.makeText(this, "No students in class $classId yet", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val labels = students.map { if (it.third.isEmpty()) it.second else "${it.second}  (${it.third})" }
                AlertDialog.Builder(this)
                    .setTitle("Class $classId: message the family of…")
                    .setItems(labels.toTypedArray()) { _, i ->
                        val s = students[i]
                        startActivity(ChatActivity.intent(this, myUid, teacherName, s.first, s.second, classId))
                    }
                    .show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun pickTeacher() {
        if (studentClass.isEmpty()) {
            Toast.makeText(this, "No class is assigned to this student yet", Toast.LENGTH_LONG).show()
            return
        }

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_TEACHER_DIRECTORY)
            .whereArrayContains("classIds", studentClass)
            .get()
            .addOnSuccessListener { snapshot ->
                val teachers = snapshot.documents.map { d ->
                    val subjects = (d.get("subjects") as? List<*>)?.filterIsInstance<String>().orEmpty()
                        .filter { it.startsWith("$studentClass:") }
                        .map { it.substringAfter(":") }
                    val labelParts = mutableListOf<String>()
                    if (d.getString("classTeacherOf") == studentClass) labelParts.add("Class Teacher")
                    labelParts.addAll(subjects)
                    Triple(d.id, d.getString("name") ?: "Teacher", labelParts.joinToString(", "))
                }.sortedBy { it.second }

                if (teachers.isEmpty()) {
                    Toast.makeText(
                        this,
                        "No teachers are available yet. Teachers appear here after they open the app.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addOnSuccessListener
                }

                val labels = teachers.map { if (it.third.isEmpty()) it.second else "${it.second}  —  ${it.third}" }
                AlertDialog.Builder(this)
                    .setTitle("Message a teacher")
                    .setItems(labels.toTypedArray()) { _, i ->
                        val t = teachers[i]
                        startActivity(ChatActivity.intent(this, t.first, t.second, studentUid, studentName, studentClass))
                    }
                    .show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun classSortKey(classId: String): Int =
        Regex("\\d+").find(classId)?.value?.toIntOrNull() ?: Int.MAX_VALUE

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}