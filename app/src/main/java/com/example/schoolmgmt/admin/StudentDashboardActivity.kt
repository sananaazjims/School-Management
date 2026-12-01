package com.example.schoolmgmt.student

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.common.AboutSchoolActivity
import com.example.schoolmgmt.util.ActiveStudent
import com.example.schoolmgmt.util.DateUtil
import com.example.schoolmgmt.util.FeeReminderScheduler
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore
import com.example.schoolmgmt.util.NotificationHelper
import com.example.schoolmgmt.util.SessionHelper
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.schoolmgmt.common.MessagesActivity

class StudentDashboardActivity : AppCompatActivity() {

    private data class Tile(
        val key: String,
        val icon: String,
        val label: String,
        val color: String,
        val target: Class<*>?   // null = logout
    )

    private val badgeViews = mutableMapOf<String, TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_dashboard)

        findViewById<TextView>(R.id.schoolNameText).text = SCHOOL_NAME
        findViewById<View>(R.id.noticeBanner).setOnClickListener {
            startActivity(Intent(this, ViewNoticesActivity::class.java))
        }
        buildTiles()

        NotificationHelper.requestPermissionIfNeeded(this)
        FeeReminderScheduler.schedule(applicationContext)
    }

    override fun onResume() {
        super.onResume()
        ActiveStudent.ensureLoaded {
            if (!isFinishing && !isDestroyed) {
                buildChildSwitcher()
                refresh()
            }
        }
    }

    // ---------------- Parent: child switcher ----------------

    private fun buildChildSwitcher() {
        val scroll = findViewById<View>(R.id.childSwitcher)
        val chips = findViewById<LinearLayout>(R.id.childChips)

        if (!ActiveStudent.isParent || ActiveStudent.childUids.size < 2) {
            scroll.visibility = View.GONE
            return
        }

        scroll.visibility = View.VISIBLE
        chips.removeAllViews()
        for (childUid in ActiveStudent.childUids) {
            val selected = childUid == ActiveStudent.uid
            val chip = TextView(this)
            chip.text = ActiveStudent.childNames[childUid] ?: "Child"
            chip.textSize = 13f
            chip.setTypeface(null, Typeface.BOLD)
            chip.setTextColor(Color.WHITE)
            chip.setPadding(dp(16), dp(7), dp(16), dp(7))

            val bg = GradientDrawable()
            bg.cornerRadius = dp(18).toFloat()
            bg.setColor(Color.parseColor(if (selected) "#4FA3F0" else "#424242"))
            chip.background = bg

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, dp(8), 0)
            chip.layoutParams = params

            chip.setOnClickListener {
                if (ActiveStudent.uid != childUid) {
                    ActiveStudent.uid = childUid
                    buildChildSwitcher()
                    refresh()
                }
            }
            chips.addView(chip)
        }
    }

    // ---------------- Tiles ----------------

    private fun buildTiles() {
        val tiles = listOf(
            Tile("profile", "👤", "Profile", "#2196F3", StudentProfileActivity::class.java),
            Tile("attendance", "🗓️", "Attendance", "#4CAF50", ViewAttendanceActivity::class.java),
            Tile("homework", "📚", "Homework", "#E91E63", ViewHomeworkActivity::class.java),
            Tile("marks", "📝", "Marks", "#FF9800", ViewMarksActivity::class.java),
            Tile("progress", "📈", "Progress", "#00897B", ProgressReportActivity::class.java),
            Tile("timetable", "⏰", "Time Table", "#9C27B0", TimetableActivity::class.java),
            Tile("exams", "🎓", "Exams", "#F57C00", ExamScheduleActivity::class.java),
            Tile("material", "📖", "Study Material", "#5E35B1", StudyMaterialActivity::class.java),
            Tile("syllabus", "📘", "Syllabus", "#00897B", SyllabusViewActivity::class.java),
            Tile("quiz", "🧠", "Quizzes", "#6A1B9A", StudentQuizzesActivity::class.java),
            Tile("messages", "💬", "Messages", "#3949AB", MessagesActivity::class.java),
            Tile("notices", "📢", "Notices", "#3F51B5", ViewNoticesActivity::class.java),
            Tile("fees", "💰", "Fees", "#009688", FeeStatusActivity::class.java),
            Tile("leave", "✉️", "Leave", "#795548", MyLeaveRequestsActivity::class.java),
            Tile("support", "🎧", "Support", "#00ACC1", SupportActivity::class.java),
            Tile("about", "🏫", "About School", "#1565C0", AboutSchoolActivity::class.java),
            Tile("logout", "🚪", "Logout", "#607D8B", null)
        )

        val container = findViewById<LinearLayout>(R.id.tilesContainer)
        for (rowTiles in tiles.chunked(3)) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for (tile in rowTiles) row.addView(makeTile(tile))
            repeat(3 - rowTiles.size) {
                val spacer = View(this)
                spacer.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                row.addView(spacer)
            }
            container.addView(row)
        }
    }

    private fun makeTile(tile: Tile): View {
        val frame = FrameLayout(this)
        val params = LinearLayout.LayoutParams(0, dp(110), 1f)
        params.setMargins(dp(6), dp(6), dp(6), dp(6))
        frame.layoutParams = params
        frame.setBackgroundResource(R.drawable.tile_bg)
        frame.elevation = dp(3).toFloat()

        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.gravity = Gravity.CENTER
        inner.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )

        val iconView = TextView(this)
        iconView.text = tile.icon
        iconView.textSize = 30f
        iconView.gravity = Gravity.CENTER

        val labelView = TextView(this)
        labelView.text = tile.label
        labelView.textSize = 12f
        labelView.setTypeface(null, Typeface.BOLD)
        labelView.setTextColor(Color.parseColor(tile.color))
        labelView.gravity = Gravity.CENTER
        labelView.setPadding(dp(4), dp(6), dp(4), 0)

        inner.addView(iconView)
        inner.addView(labelView)
        frame.addView(inner)

        val badge = TextView(this)
        badge.setBackgroundResource(R.drawable.badge_count_bg)
        badge.setTextColor(Color.WHITE)
        badge.textSize = 11f
        badge.setTypeface(null, Typeface.BOLD)
        badge.gravity = Gravity.CENTER
        badge.minWidth = dp(20)
        badge.setPadding(dp(5), dp(1), dp(5), dp(1))
        badge.visibility = View.GONE
        val badgeParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        )
        badgeParams.setMargins(0, dp(6), dp(6), 0)
        frame.addView(badge, badgeParams)
        badgeViews[tile.key] = badge

        frame.setOnClickListener {
            if (tile.target == null) confirmLogout()
            else startActivity(Intent(this, tile.target))
        }
        return frame
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Do you want to log out?")
            .setPositiveButton("Logout") { _, _ -> SessionHelper.logout(this) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------------- Data ----------------

    private fun refresh() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val classId = doc.getString("classId") ?: ""
                showHeader(doc)
                refreshBadges(uid, classId)
                loadSummary(uid, classId)
            }
    }

    private fun showHeader(doc: DocumentSnapshot) {
        val name = doc.getString("name") ?: "Student"
        val roll = doc.getString("rollNo") ?: ""
        val classId = doc.getString("classId") ?: ""

        findViewById<TextView>(R.id.studentNameText).text =
            if (roll.isNotEmpty()) "$name ($roll)" else name
        findViewById<TextView>(R.id.studentClassText).text =
            (if (classId.isNotEmpty()) "Class : $classId" else "") +
                    (if (ActiveStudent.isParent) "   •   Parent view" else "")
        findViewById<TextView>(R.id.avatarText).text = name.firstOrNull()?.uppercase() ?: "S"
    }

    private fun setBadge(key: String, count: Int) {
        val badge = badgeViews[key] ?: return
        badge.text = if (count > 99) "99+" else count.toString()
        badge.visibility = if (count > 0) View.VISIBLE else View.GONE
    }

    private fun refreshBadges(uid: String, classId: String) {
        val db = FirebaseHelper.firestore
        val noticesSeen = LastSeenStore.get(this, "notices")
        val homeworkSeen = LastSeenStore.get(this, "homework")
        val marksSeen = LastSeenStore.get(this, "marks")
        val examsSeen = LastSeenStore.get(this, "exams")
        val materialSeen = LastSeenStore.get(this, "material")
        val supportSeen = LastSeenStore.get(this, "support")

        db.collection(FirebaseHelper.COL_NOTICES)
            .whereIn("audience", listOf("student", "all"))
            .get()
            .addOnSuccessListener { snapshot ->
                setBadge("notices", snapshot.documents.count { (it.getLong("timestamp") ?: 0L) > noticesSeen })
            }

        db.collection(FirebaseHelper.COL_MARKS).document(uid).collection("subjects")
            .get()
            .addOnSuccessListener { snapshot ->
                setBadge("marks", snapshot.documents.count { (it.getLong("timestamp") ?: 0L) > marksSeen })
            }

        db.collection(FirebaseHelper.COL_SUPPORT_TICKETS)
            .whereEqualTo("studentId", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                setBadge("support", snapshot.documents.count { (it.getLong("repliedAt") ?: 0L) > supportSeen })
            }

        // Unread teacher messages + new class updates
        val classUpdatesSeen = LastSeenStore.get(this, "classupdates")
        db.collection(FirebaseHelper.COL_CHATS).whereEqualTo("studentUid", uid).get()
            .addOnSuccessListener { chatSnap ->
                val unread = chatSnap.documents.sumOf { it.getLong("studentUnread") ?: 0L }.toInt()
                if (classId.isEmpty()) {
                    setBadge("messages", unread)
                    return@addOnSuccessListener
                }
                db.collection(FirebaseHelper.COL_CLASS_CHANNEL).document(classId).collection("posts")
                    .whereGreaterThan("timestamp", classUpdatesSeen)
                    .limit(50)
                    .get()
                    .addOnSuccessListener { posts -> setBadge("messages", unread + posts.size()) }
                    .addOnFailureListener { setBadge("messages", unread) }
            }
        if (classId.isEmpty()) return

        val quizzesSeen = LastSeenStore.get(this, "quizzes")
        db.collection(FirebaseHelper.COL_QUIZZES)
            .whereEqualTo("classId", classId)
            .get()
            .addOnSuccessListener { snapshot ->
                setBadge("quiz", snapshot.documents.count { (it.getLong("timestamp") ?: 0L) > quizzesSeen })
            }

        db.collection(FirebaseHelper.COL_HOMEWORK)
            .whereEqualTo("classId", classId)
            .get()
            .addOnSuccessListener { snapshot ->
                setBadge("homework", snapshot.documents.count { (it.getLong("timestamp") ?: 0L) > homeworkSeen })
            }

        db.collection(FirebaseHelper.COL_STUDY_MATERIALS)
            .whereEqualTo("classId", classId)
            .get()
            .addOnSuccessListener { snapshot ->
                setBadge("material", snapshot.documents.count { (it.getLong("timestamp") ?: 0L) > materialSeen })
            }

        db.collection(FirebaseHelper.COL_EXAM_SCHEDULES).document(classId)
            .get()
            .addOnSuccessListener { doc ->
                val ts = doc.getLong("timestamp") ?: 0L
                setBadge("exams", if (doc.exists() && ts > examsSeen) 1 else 0)
            }
    }

    @Suppress("UNCHECKED_CAST")
    private fun loadSummary(uid: String, classId: String) {
        val db = FirebaseHelper.firestore
        val green = Color.parseColor("#2E7D32")
        val red = Color.parseColor("#C62828")

        // 1. Latest notice banner
        val banner = findViewById<View>(R.id.noticeBanner)
        db.collection(FirebaseHelper.COL_NOTICES)
            .whereIn("audience", listOf("student", "all"))
            .get()
            .addOnSuccessListener { snapshot ->
                val latest = snapshot.documents.maxByOrNull { it.getLong("timestamp") ?: 0L }
                if (latest == null) {
                    banner.visibility = View.GONE
                } else {
                    findViewById<TextView>(R.id.bannerTitle).text = latest.getString("title") ?: ""
                    findViewById<TextView>(R.id.bannerMessage).text = latest.getString("message") ?: ""
                    banner.visibility = View.VISIBLE
                }
            }

        if (classId.isEmpty()) return

        // 2. Attendance this month
        val now = Calendar.getInstance()
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(now.time)
        val nextMonth = (now.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        val endKey = SimpleDateFormat("yyyy-MM", Locale.US).format(nextMonth.time) + "-01"
        val monthName = SimpleDateFormat("MMMM", Locale.ENGLISH).format(now.time)
        findViewById<TextView>(R.id.attendanceTitle).text = "Attendance · $monthName"

        db.collection(FirebaseHelper.COL_ATTENDANCE).document(classId).collection("records")
            .whereGreaterThanOrEqualTo(FieldPath.documentId(), "$monthKey-01")
            .whereLessThan(FieldPath.documentId(), endKey)
            .get()
            .addOnSuccessListener { snapshot ->
                var total = 0
                var present = 0
                for (d in snapshot.documents) {
                    val status = d.getString(uid) ?: continue
                    total++
                    if (status == "present") present++
                }
                val value = findViewById<TextView>(R.id.attendanceValue)
                val sub = findViewById<TextView>(R.id.attendanceSub)
                if (total == 0) {
                    value.text = "—"
                    value.setTextColor(Color.DKGRAY)
                    sub.text = "Not marked yet"
                } else {
                    val pct = present * 100 / total
                    value.text = "$pct%"
                    value.setTextColor(if (pct >= 75) green else red)
                    sub.text = "$present of $total days"
                }
            }

        // 3. Today's timetable
        val today = SimpleDateFormat("EEEE", Locale.ENGLISH).format(Date())
        findViewById<TextView>(R.id.todayTitle).text = "Today · $today"
        db.collection(FirebaseHelper.COL_TIMETABLES).document(classId)
            .get()
            .addOnSuccessListener { doc ->
                val days = doc.get("days") as? Map<String, String> ?: emptyMap()
                val text = days[today]
                findViewById<TextView>(R.id.todayText).text =
                    if (text.isNullOrBlank()) "No timetable set for today" else text
            }

        // 4. Fee due
        db.collection(FirebaseHelper.COL_FEE_STRUCTURES).document(classId)
            .get()
            .addOnSuccessListener { structureDoc ->
                val value = findViewById<TextView>(R.id.feeValue)
                val sub = findViewById<TextView>(R.id.feeSub)
                if (!structureDoc.exists()) {
                    value.text = "—"
                    value.setTextColor(Color.DKGRAY)
                    sub.text = "Fee not set yet"
                    return@addOnSuccessListener
                }
                val total = structureDoc.getDouble("totalFee") ?: 0.0
                db.collection(FirebaseHelper.COL_FEE_PAYMENTS).document(uid).collection("records")
                    .get()
                    .addOnSuccessListener { payments ->
                        val paid = payments.documents.sumOf { it.getDouble("amount") ?: 0.0 }
                        val due = total - paid
                        if (due <= 0) {
                            value.text = "No dues"
                            value.setTextColor(green)
                            sub.text = "Fully paid"
                        } else {
                            value.text = "₹" + "%.0f".format(due)
                            value.setTextColor(red)
                            val days = DateUtil.daysUntil(structureDoc.getString("dueDate") ?: "")
                            sub.text = when {
                                days == null -> "of ₹" + "%.0f".format(total)
                                days < 0 -> "Overdue by ${-days} day(s)"
                                days == 0 -> "Due today"
                                else -> "Due in $days day(s)"
                            }
                        }
                    }
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val SCHOOL_NAME = "My School Name"   // change to your school's name
    }
}