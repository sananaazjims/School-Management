package com.example.schoolmgmt.teacher

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.common.AboutSchoolActivity
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore
import com.example.schoolmgmt.util.NotificationHelper
import com.example.schoolmgmt.util.SessionHelper
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.schoolmgmt.common.MessagesActivity

class TeacherDashboardActivity : AppCompatActivity() {

    private data class Item(
        val key: String,
        val icon: String,
        val title: String,
        val subtitle: String,
        val target: Class<*>?   // null = logout
    )

    // A badge can appear in two places (quick action + menu row), so keep a list per key
    private val badgeViews = mutableMapOf<String, MutableList<TextView>>()
    private var leaveListener: ListenerRegistration? = null

    private var profileLoaded = false
    private var isClassTeacher = false
    private var myClassId = ""
    private var taughtClassIds: List<String> = emptyList()

    private val teal = Color.parseColor("#00796B")
    private val dark = Color.parseColor("#004D40")
    private val grey = Color.parseColor("#6B7F7A")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_dashboard)

        NotificationHelper.requestPermissionIfNeeded(this)
        setupHeader()
        loadProfile()
    }

    override fun onResume() {
        super.onResume()
        if (profileLoaded) refreshCounts()
    }

    override fun onDestroy() {
        super.onDestroy()
        leaveListener?.remove()
    }

    // ---------------- Header ----------------

    private fun setupHeader() {
        // Keep content clear of the status bar on edge-to-edge phones
        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(16) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        findViewById<TextView>(R.id.greetingText).text = when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
        findViewById<TextView>(R.id.todayDate).text =
            SimpleDateFormat("EEEE, dd MMMM", Locale.ENGLISH).format(Date())

        findViewById<View>(R.id.avatarText).setOnClickListener {
            startActivity(Intent(this, TeacherProfileActivity::class.java))
        }
        findViewById<View>(R.id.logoutText).setOnClickListener { confirmLogout() }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Do you want to log out?")
            .setPositiveButton("Logout") { _, _ -> SessionHelper.logout(this) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------------- Profile ----------------

    private fun loadProfile() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name")?.ifBlank { null } ?: "Teacher"
                myClassId = doc.getString("classId") ?: ""
                isClassTeacher = (doc.getBoolean("classTeacher") ?: false) && myClassId.isNotEmpty()

                @Suppress("UNCHECKED_CAST")
                val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                taughtClassIds = assignments.mapNotNull { it["classId"] }.distinct()

                val directoryClasses = (listOfNotNull(if (isClassTeacher) myClassId else null) + taughtClassIds).distinct()
                val directorySubjects = assignments.mapNotNull { a ->
                    val c = a["classId"]
                    val s = a["subject"]
                    if (c != null && s != null) "$c:$s" else null
                }
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_TEACHER_DIRECTORY).document(uid).set(
                    mapOf(
                        "uid" to uid,
                        "name" to name,
                        "classTeacherOf" to (if (isClassTeacher) myClassId else ""),
                        "classIds" to directoryClasses,
                        "subjects" to directorySubjects
                    )
                )
                findViewById<TextView>(R.id.teacherNameText).text = name
                findViewById<TextView>(R.id.avatarText).text = name.first().uppercase()
                findViewById<TextView>(R.id.roleChip).text =
                    if (isClassTeacher) "Class Teacher · $myClassId" else "Subject Teacher"

                finishSetup()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Could not load your profile: ${e.message}", Toast.LENGTH_LONG).show()
                findViewById<TextView>(R.id.roleChip).text = "Teacher"
                finishSetup() // still build the menu so Logout stays available
            }
    }

    private fun finishSetup() {
        profileLoaded = true
        buildMenus()
        if (isClassTeacher) startLeaveListener()
        refreshCounts()
    }

    // ---------------- Menus ----------------

    private fun buildMenus() {
        val all = listOf(
            Item("homework", "📚", "Upload Homework", "Post homework to your classes", UploadHomeworkActivity::class.java),
            Item("assignments", "📋", "My Assignments", "Edit or delete what you posted", MyAssignmentsActivity::class.java),
            Item("attendance", "✅", "Mark Attendance", "Daily attendance for class $myClassId", MarkAttendanceActivity::class.java),
            Item("marks", "📝", "Upload Marks", "Enter exam marks for your class", UploadMarksActivity::class.java),
            Item("timetable", "⏰", "Timetable", "Set the weekly class timetable", TimetableActivity::class.java),
            Item("exams", "🎓", "Exam Schedule", "Publish exams and hall tickets", ExamScheduleEditActivity::class.java),
            Item("classLeave", "📥", "Class Leaves", "Student leave requests", ClassLeaveRequestsActivity::class.java),
            Item("notices", "📢", "Notices", "School announcements", ViewNoticesActivity::class.java),
            Item("leave", "✉️", "My Leave", "Apply for your own leave", MyLeaveRequestsActivity::class.java),
            Item("about", "🏫", "About School", "Bio, website and social links", AboutSchoolActivity::class.java),
            Item("messages", "💬", "Messages", "Chat with parents and students", MessagesActivity::class.java),
            Item("syllabus", "🗂️", "Syllabus Tracker", "Tick off chapters as you teach", SyllabusActivity::class.java),
            Item("quizzes", "🧠", "Quizzes", "Short quizzes that mark themselves", TeacherQuizzesActivity::class.java),
            Item("material", "📖", "Study Material", "Share links with your classes", StudyMaterialActivity::class.java),
            Item("profile", "👤", "My Profile", "Your personal details", TeacherProfileActivity::class.java),
            Item("logout", "🚪", "Logout", "Sign out of the app", null)
        ).associateBy { it.key }

        badgeViews.clear()

        // Quick action circles
        val quickKeys = if (isClassTeacher) listOf("attendance", "marks", "homework", "classLeave")
        else listOf("homework", "assignments", "notices", "leave")
        val quickLabels = mapOf(
            "attendance" to "Attendance", "marks" to "Marks", "homework" to "Homework",
            "classLeave" to "Leaves", "assignments" to "Assignments", "notices" to "Notices", "leave" to "My Leave"
        )

        val quick = findViewById<LinearLayout>(R.id.quickContainer)
        quick.removeAllViews()
        for (key in quickKeys) {
            val item = all[key] ?: continue
            quick.addView(makeQuick(item, quickLabels[key] ?: item.title))
        }

        // Menu rows, grouped
        val groups = mutableListOf<Pair<String, List<String>>>()
        groups.add("TEACHING" to listOf("homework", "assignments", "material", "syllabus", "quizzes"))
        if (isClassTeacher) groups.add("MY CLASS · $myClassId" to listOf("attendance", "marks", "timetable", "exams"))
        groups.add("MESSAGES" to (if (isClassTeacher) listOf("messages", "notices", "leave", "classLeave") else listOf("messages", "notices", "leave")))
        groups.add("SCHOOL & ACCOUNT" to listOf("about", "profile", "logout"))

        val menu = findViewById<LinearLayout>(R.id.menuContainer)
        menu.removeAllViews()
        for ((title, keys) in groups) {
            val header = TextView(this)
            header.text = title
            header.textSize = 12f
            header.letterSpacing = 0.1f
            header.setTypeface(null, Typeface.BOLD)
            header.setTextColor(teal)
            header.setPadding(dp(4), dp(22), 0, dp(8))
            menu.addView(header)

            for (key in keys) {
                val item = all[key] ?: continue
                menu.addView(makeRow(item))
            }
        }
    }

    private fun registerBadge(key: String, badge: TextView) {
        badgeViews.getOrPut(key) { mutableListOf() }.add(badge)
    }

    private fun newBadge(): TextView {
        val badge = TextView(this)
        badge.setBackgroundResource(R.drawable.badge_count_bg)
        badge.setTextColor(Color.WHITE)
        badge.textSize = 11f
        badge.setTypeface(null, Typeface.BOLD)
        badge.gravity = Gravity.CENTER
        badge.minWidth = dp(20)
        badge.setPadding(dp(5), dp(1), dp(5), dp(1))
        badge.visibility = View.GONE
        return badge
    }

    private fun makeQuick(item: Item, label: String): View {
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.gravity = Gravity.CENTER_HORIZONTAL
        column.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val frame = FrameLayout(this)
        frame.layoutParams = LinearLayout.LayoutParams(dp(66), dp(62))

        val circle = TextView(this)
        circle.text = item.icon
        circle.textSize = 24f
        circle.gravity = Gravity.CENTER
        circle.setBackgroundResource(R.drawable.t_circle_bg)
        frame.addView(circle, FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER))

        val badge = newBadge()
        val badgeParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        )
        frame.addView(badge, badgeParams)
        registerBadge(item.key, badge)

        val text = TextView(this)
        text.text = label
        text.textSize = 11f
        text.setTypeface(null, Typeface.BOLD)
        text.setTextColor(dark)
        text.gravity = Gravity.CENTER
        text.setPadding(0, dp(4), 0, 0)

        column.addView(frame)
        column.addView(text)
        column.setOnClickListener { open(item) }
        return column
    }

    private fun makeRow(item: Item): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setBackgroundResource(R.drawable.t_card_bg)
        row.elevation = dp(1).toFloat()
        row.setPadding(dp(12), dp(12), dp(12), dp(12))
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.setMargins(0, 0, 0, dp(8))
        row.layoutParams = params

        val icon = TextView(this)
        icon.text = item.icon
        icon.textSize = 22f
        icon.gravity = Gravity.CENTER
        icon.setBackgroundResource(R.drawable.t_circle_bg)
        icon.layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val textsParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        textsParams.setMargins(dp(12), 0, dp(8), 0)
        texts.layoutParams = textsParams

        val title = TextView(this)
        title.text = item.title
        title.textSize = 15f
        title.setTypeface(null, Typeface.BOLD)
        title.setTextColor(dark)

        val sub = TextView(this)
        sub.text = item.subtitle
        sub.textSize = 12f
        sub.setTextColor(grey)

        texts.addView(title)
        texts.addView(sub)

        val badge = newBadge()
        registerBadge(item.key, badge)

        val chevron = TextView(this)
        chevron.text = "›"
        chevron.textSize = 24f
        chevron.setTextColor(Color.parseColor("#90A4AE"))
        chevron.setPadding(dp(8), 0, 0, 0)

        row.addView(icon)
        row.addView(texts)
        row.addView(badge)
        row.addView(chevron)
        row.setOnClickListener { open(item) }
        return row
    }

    private fun open(item: Item) {
        if (item.target == null) confirmLogout()
        else startActivity(Intent(this, item.target))
    }

    private fun setBadge(key: String, count: Int) {
        for (badge in badgeViews[key].orEmpty()) {
            badge.text = if (count > 99) "99+" else count.toString()
            badge.visibility = if (count > 0) View.VISIBLE else View.GONE
        }
    }

    // ---------------- Live data ----------------

    // Pending leave requests from the class teacher's own class (also shows an Android pop-up)
    private fun startLeaveListener() {
        leaveListener?.remove()
        leaveListener = NotificationHelper.listenForPendingLeaveRequests(applicationContext, myClassId) { count ->
            setBadge("classLeave", count)
            findViewById<TextView>(R.id.todayExtra).text =
                if (count > 0) "$count leave request(s) waiting for you" else "No pending leave requests"
        }
    }

    private fun refreshCounts() {
        val db = FirebaseHelper.firestore

        // Students in my class (class teacher) or in all the classes I teach (subject teacher)
        val classes = if (isClassTeacher) listOf(myClassId) else taughtClassIds.take(30)
        val todayLine = findViewById<TextView>(R.id.todayLine)
        val prefix = if (isClassTeacher) "Class $myClassId" else "Teaching ${taughtClassIds.size} class(es)"

        if (classes.isEmpty()) {
            todayLine.text = if (isClassTeacher) prefix else "No classes assigned yet"
        } else {
            db.collection(FirebaseHelper.COL_USERS)
                .whereEqualTo("role", "student")
                .whereIn("classId", classes)
                .count()
                .get(AggregateSource.SERVER)
                .addOnSuccessListener { todayLine.text = "$prefix · ${it.count} students" }
                .addOnFailureListener { todayLine.text = prefix }
        }

        // New notices since the teacher last opened the Notices screen
        val noticesSeen = LastSeenStore.get(this, "notices")
        db.collection(FirebaseHelper.COL_NOTICES)
            .whereIn("audience", listOf("teacher", "all"))
            .get()
            .addOnSuccessListener { snapshot ->
                val count = snapshot.documents.count { (it.getLong("timestamp") ?: 0L) > noticesSeen }
                setBadge("notices", count)
                if (!isClassTeacher) {
                    findViewById<TextView>(R.id.todayExtra).text =
                        if (count > 0) "$count new notice(s)" else "No new notices"
                }
            }
        val myUid = FirebaseHelper.auth.currentUser?.uid ?: return
        db.collection(FirebaseHelper.COL_CHATS).whereEqualTo("teacherUid", myUid).get()
            .addOnSuccessListener { snapshot ->
                setBadge("messages", snapshot.documents.sumOf { it.getLong("teacherUnread") ?: 0L }.toInt())
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}