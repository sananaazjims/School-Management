package com.example.schoolmgmt.admin

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.SupportTicket
import com.example.schoolmgmt.student.StudentDashboardActivity
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.NotificationHelper
import com.example.schoolmgmt.util.SessionHelper
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.schoolmgmt.common.AboutSchoolActivity
class AdminDashboardActivity : AppCompatActivity() {

    private data class Tile(
        val key: String,
        val icon: String,
        val label: String,
        val target: Class<*>?   // null = logout
    )

    private val badgeViews = mutableMapOf<String, TextView>()
    private var leaveListener: ListenerRegistration? = null
    private var supportListener: ListenerRegistration? = null
    private var supportFirstSnapshot = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_dashboard)

        NotificationHelper.requestPermissionIfNeeded(this)
        setupHeader()
        buildSections()
        startListeners()
        loadAdminName()
    }

    override fun onResume() {
        super.onResume()
        loadCounts()
    }

    override fun onDestroy() {
        super.onDestroy()
        leaveListener?.remove()
        supportListener?.remove()
    }

    // ---------------- Header ----------------

    private fun setupHeader() {
        // Keep the header clear of the status bar on edge-to-edge phones
        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        findViewById<TextView>(R.id.greetingText).text = when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
        findViewById<TextView>(R.id.schoolText).text = StudentDashboardActivity.SCHOOL_NAME
        findViewById<TextView>(R.id.dateText).text =
            SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH).format(Date())

        findViewById<View>(R.id.headerAvatar).setOnClickListener {
            startActivity(Intent(this, AdminProfileActivity::class.java))
        }
        findViewById<View>(R.id.logoutButton).setOnClickListener { confirmLogout() }
    }

    private fun loadAdminName() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name")?.ifBlank { null } ?: "Admin"
                findViewById<TextView>(R.id.adminNameText).text = name
                findViewById<TextView>(R.id.headerAvatar).text = name.first().uppercase()
            }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Do you want to log out?")
            .setPositiveButton("Logout") { _, _ -> SessionHelper.logout(this) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------------- Sections and tiles ----------------

    private fun buildSections() {
        val sections = listOf(
            "PEOPLE" to listOf(
                Tile("addStudent", "🎓", "Add Student", AddStudentActivity::class.java),
                Tile("addTeacher", "👩‍🏫", "Add Teacher", AddTeacherActivity::class.java),
                Tile("manage", "👥", "Manage Users", ManageUsersActivity::class.java),
                Tile("bulk", "📥", "Bulk Import", BulkImportActivity::class.java),
                Tile("promote", "🚀", "Promote Students", PromoteStudentsActivity::class.java),
                Tile("parents", "👪", "Parents", ParentsActivity::class.java),
                Tile("staffAttendance", "🗒️", "Staff Attendance", StaffAttendanceActivity::class.java)
            ),
            "COMMUNICATION" to listOf(
                Tile("notice", "📢", "Post Notice", PostNoticeActivity::class.java),
                Tile("leave", "✉️", "Leave Requests", LeaveRequestsActivity::class.java),
                Tile("support", "🎧", "Support", SupportTicketsActivity::class.java)
            ),
            "FINANCE" to listOf(
                Tile("feeStructure", "🏷️", "Fee Structure", FeeStructureActivity::class.java),
                Tile("payment", "💳", "Record Payment", RecordFeePaymentActivity::class.java),
                Tile("reports", "📊", "Reports", ReportsActivity::class.java)
            ),
            "ACCOUNT" to listOf(
                Tile("about", "🏫", "About School", AboutSchoolActivity::class.java),
                Tile("profile", "👤", "My Profile", AdminProfileActivity::class.java),
                Tile("logout", "🚪", "Logout", null)
            )
        )

        val container = findViewById<LinearLayout>(R.id.sectionsContainer)
        for ((title, tiles) in sections) {
            val header = TextView(this)
            header.text = title
            header.textSize = 12f
            header.letterSpacing = 0.1f
            header.setTypeface(null, Typeface.BOLD)
            header.setTextColor(Color.parseColor("#1565C0"))
            header.setPadding(dp(8), dp(18), 0, dp(4))
            container.addView(header)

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
    }

    private fun makeTile(tile: Tile): View {
        val frame = FrameLayout(this)
        val params = LinearLayout.LayoutParams(0, dp(112), 1f)
        params.setMargins(dp(6), dp(6), dp(6), dp(6))
        frame.layoutParams = params
        frame.setBackgroundResource(R.drawable.admin_card_bg)
        frame.elevation = dp(2).toFloat()

        val inner = LinearLayout(this)
        inner.orientation = LinearLayout.VERTICAL
        inner.gravity = Gravity.CENTER
        inner.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        )

        val iconBox = TextView(this)
        iconBox.text = tile.icon
        iconBox.textSize = 24f
        iconBox.gravity = Gravity.CENTER
        iconBox.setBackgroundResource(R.drawable.icon_bg)
        iconBox.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))

        val label = TextView(this)
        label.text = tile.label
        label.textSize = 12f
        label.maxLines = 2
        label.gravity = Gravity.CENTER
        label.setTypeface(null, Typeface.BOLD)
        label.setTextColor(Color.parseColor("#0D47A1"))
        label.setPadding(dp(4), dp(8), dp(4), 0)

        inner.addView(iconBox)
        inner.addView(label)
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

    private fun setBadge(key: String, count: Int) {
        val badge = badgeViews[key] ?: return
        badge.text = if (count > 99) "99+" else count.toString()
        badge.visibility = if (count > 0) View.VISIBLE else View.GONE
    }

    // ---------------- Live data ----------------

    private fun startListeners() {
        // Pending leave requests (also shows an Android pop-up for new ones)
        leaveListener = NotificationHelper.listenForPendingLeaveRequests(applicationContext, null) { count ->
            setBadge("leave", count)
            findViewById<TextView>(R.id.statLeaves).text = count.toString()
        }

        // Open support tickets
        supportListener = FirebaseHelper.firestore.collection(FirebaseHelper.COL_SUPPORT_TICKETS)
            .whereEqualTo("status", "open")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                setBadge("support", snapshot.size())
                findViewById<TextView>(R.id.statSupport).text = snapshot.size().toString()

                if (supportFirstSnapshot) {
                    supportFirstSnapshot = false
                } else {
                    for (change in snapshot.documentChanges) {
                        if (change.type == DocumentChange.Type.ADDED) {
                            val t = change.document.toObject(SupportTicket::class.java)
                            NotificationHelper.showSystemNotification(
                                applicationContext,
                                "Support Request",
                                "${t.studentName}: ${t.subject}",
                                change.document.id.hashCode()
                            )
                        }
                    }
                }
            }
    }

    private fun loadCounts() {
        val users = FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)

        users.whereEqualTo("role", "student").count().get(AggregateSource.SERVER)
            .addOnSuccessListener { findViewById<TextView>(R.id.statStudents).text = it.count.toString() }

        users.whereEqualTo("role", "teacher").count().get(AggregateSource.SERVER)
            .addOnSuccessListener { findViewById<TextView>(R.id.statTeachers).text = it.count.toString() }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}