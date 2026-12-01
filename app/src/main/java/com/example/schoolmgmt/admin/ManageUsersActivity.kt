package com.example.schoolmgmt.admin

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.DocumentSnapshot
import android.text.InputType
import com.google.firebase.firestore.FieldValue

private data class ManagedUser(
    val uid: String,
    val role: String,
    val name: String,
    val email: String,
    val classId: String,
    val phone: String,
    val address: String,
    val rollNo: String,
    val admissionNo: String,
    val dob: String,
    val gender: String,
    val guardianName: String,
    val guardianPhone: String,
    val employeeId: String,
    val qualification: String,
    val dateOfJoining: String,
    val classTeacher: Boolean,
    val assignmentsText: String
)

class ManageUsersActivity : AppCompatActivity() {

    private lateinit var searchField: EditText
    private lateinit var studentsTab: TextView
    private lateinit var teachersTab: TextView
    private lateinit var addButton: TextView
    private lateinit var summaryText: TextView
    private lateinit var chipsContainer: LinearLayout
    private lateinit var listContainer: LinearLayout

    private val allUsers = mutableListOf<ManagedUser>()
    private var showingStudents = true
    private var classFilter = "All"      // students tab: "All" or a class id
    private var teacherFilter = "All"    // teachers tab: "All" | "Class" | "Subject"
    private var query = ""

    private val blue = Color.parseColor("#1565C0")
    private val navy = Color.parseColor("#0D47A1")
    private val softBlue = Color.parseColor("#BBDEFB")
    private val greyBlue = Color.parseColor("#5C7AA8")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_users)

        searchField = findViewById(R.id.searchField)
        studentsTab = findViewById(R.id.studentsTab)
        teachersTab = findViewById(R.id.teachersTab)
        addButton = findViewById(R.id.addButton)
        summaryText = findViewById(R.id.summaryText)
        chipsContainer = findViewById(R.id.chipsContainer)
        listContainer = findViewById(R.id.listContainer)

        // Keep the header below the status bar on edge-to-edge phones
        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        studentsTab.setOnClickListener { showingStudents = true; render() }
        teachersTab.setOnClickListener { showingStudents = false; render() }

        addButton.setOnClickListener {
            val target = if (showingStudents) AddStudentActivity::class.java else AddTeacherActivity::class.java
            startActivity(Intent(this, target))
        }

        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString() ?: ""
                render()
            }
        })
    }

    // Reload when coming back from Add / Edit so changes show immediately
    override fun onResume() {
        super.onResume()
        loadUsers()
    }
    private fun showLinkParentDialog(student: ManagedUser) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)

        fun field(hint: String, type: Int): EditText {
            val e = EditText(this)
            e.hint = hint
            e.inputType = type
            box.addView(e)
            return e
        }

        val nameField = field("Parent name", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val emailField = field("Parent email", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val phoneField = field("Phone (optional)", InputType.TYPE_CLASS_PHONE)
        val passwordField = field("Password (only for a new parent)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)

        AlertDialog.Builder(this)
            .setTitle("Link parent to ${student.name}")
            .setMessage("Use the same email for each child so one parent has one login for all of them.")
            .setView(box)
            .setPositiveButton("Link") { _, _ ->
                linkParent(
                    student,
                    nameField.text.toString().trim(),
                    emailField.text.toString().trim().lowercase(),
                    phoneField.text.toString().trim(),
                    passwordField.text.toString().trim()
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun linkParent(student: ManagedUser, name: String, email: String, phone: String, password: String) {
        if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(email)) {
            Toast.makeText(this, "Enter a valid email", Toast.LENGTH_SHORT).show()
            return
        }

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .whereEqualTo("role", "parent")
            .whereEqualTo("email", email)
            .get()
            .addOnSuccessListener { snapshot ->
                val existing = snapshot.documents.firstOrNull()
                if (existing != null) {
                    existing.reference.update("childUids", FieldValue.arrayUnion(student.uid))
                        .addOnSuccessListener {
                            Toast.makeText(this, "Linked to ${existing.getString("name") ?: "the parent"}", Toast.LENGTH_LONG).show()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                } else {
                    createParent(student, name, email, phone, password)
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun createParent(student: ManagedUser, name: String, email: String, phone: String, password: String) {
        if (name.isEmpty() || password.length < 6) {
            Toast.makeText(this, "New parent: enter a name and a password of at least 6 characters", Toast.LENGTH_LONG).show()
            return
        }

        FirebaseHelper.secondaryAuth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid ?: return@addOnSuccessListener
                val data = mapOf(
                    "uid" to uid, "name" to name, "email" to email, "role" to "parent",
                    "phone" to phone, "childUids" to listOf(student.uid)
                )
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).set(data)
                    .addOnSuccessListener {
                        FirebaseHelper.secondaryAuth.signOut()
                        Toast.makeText(this, "Parent account created for ${student.name}", Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener { e ->
                        FirebaseHelper.secondaryAuth.signOut()
                        Toast.makeText(this, "Login created but profile failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Could not create the account: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadUsers() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .get()
            .addOnSuccessListener { snapshot ->
                allUsers.clear()
                for (doc in snapshot.documents) {
                    val role = doc.getString("role") ?: continue
                    if (role == "student" || role == "teacher") allUsers.add(toUser(doc, role))
                }
                render()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load users: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun toUser(doc: DocumentSnapshot, role: String): ManagedUser {
        @Suppress("UNCHECKED_CAST")
        val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
        return ManagedUser(
            uid = doc.id,
            role = role,
            name = doc.getString("name") ?: "Unknown",
            email = doc.getString("email") ?: "",
            classId = doc.getString("classId") ?: "",
            phone = doc.getString("phone") ?: "",
            address = doc.getString("address") ?: "",
            rollNo = doc.getString("rollNo") ?: "",
            admissionNo = doc.getString("admissionNo") ?: "",
            dob = doc.getString("dob") ?: "",
            gender = doc.getString("gender") ?: "",
            guardianName = doc.getString("guardianName") ?: "",
            guardianPhone = doc.getString("guardianPhone") ?: "",
            employeeId = doc.getString("employeeId") ?: "",
            qualification = doc.getString("qualification") ?: "",
            dateOfJoining = doc.getString("dateOfJoining") ?: "",
            classTeacher = doc.getBoolean("classTeacher") ?: false,
            assignmentsText = assignments.joinToString(", ") { "${it["classId"]}:${it["subject"]}" }
        )
    }

    // ---------------- Rendering ----------------

    private fun render() {
        styleTab(studentsTab, showingStudents)
        styleTab(teachersTab, !showingStudents)

        val ofRole = allUsers.filter { it.role == if (showingStudents) "student" else "teacher" }
        renderChips(ofRole)

        var list = ofRole
        if (showingStudents) {
            if (classFilter != "All") list = list.filter { it.classId == classFilter }
        } else {
            list = when (teacherFilter) {
                "Class" -> list.filter { it.classTeacher }
                "Subject" -> list.filter { !it.classTeacher }
                else -> list
            }
        }

        val q = query.trim().lowercase()
        if (q.isNotEmpty()) {
            list = list.filter {
                listOf(it.name, it.rollNo, it.admissionNo, it.email, it.classId).any { f -> f.lowercase().contains(q) }
            }
        }

        list = if (showingStudents) {
            list.sortedWith(compareBy({ classSortKey(it.classId) }, { it.classId }, { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name }))
        } else {
            list.sortedBy { it.name }
        }

        summaryText.text = if (showingStudents) {
            "${list.size} of ${ofRole.size} students"
        } else {
            "${list.size} of ${ofRole.size} teachers"
        }

        listContainer.removeAllViews()
        if (list.isEmpty()) {
            listContainer.addView(emptyState())
            return
        }
        for (u in list) listContainer.addView(makeCard(u))
    }

    private fun renderChips(ofRole: List<ManagedUser>) {
        chipsContainer.removeAllViews()

        if (showingStudents) {
            val counts = ofRole.groupingBy { it.classId }.eachCount()
            val classes = counts.keys.filter { it.isNotEmpty() }.sortedWith(compareBy({ classSortKey(it) }, { it }))
            if (classFilter != "All" && classFilter !in classes) classFilter = "All"

            addChip("All (${ofRole.size})", classFilter == "All") { classFilter = "All"; render() }
            for (c in classes) {
                addChip("$c (${counts[c]})", classFilter == c) { classFilter = c; render() }
            }
        } else {
            val classCount = ofRole.count { it.classTeacher }
            addChip("All (${ofRole.size})", teacherFilter == "All") { teacherFilter = "All"; render() }
            addChip("Class Teachers ($classCount)", teacherFilter == "Class") { teacherFilter = "Class"; render() }
            addChip("Subject Teachers (${ofRole.size - classCount})", teacherFilter == "Subject") { teacherFilter = "Subject"; render() }
        }
    }

    private fun addChip(label: String, selected: Boolean, onClick: () -> Unit) {
        val chip = TextView(this)
        chip.text = label
        chip.textSize = 13f
        chip.setTypeface(null, Typeface.BOLD)
        chip.setPadding(dp(14), dp(7), dp(14), dp(7))
        chip.background = roundBg(if (selected) blue else Color.WHITE, 18, softBlue)
        chip.setTextColor(if (selected) Color.WHITE else blue)
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.setMargins(0, 0, dp(8), 0)
        chip.layoutParams = params
        chip.setOnClickListener { onClick() }
        chipsContainer.addView(chip)
    }

    private fun styleTab(tab: TextView, selected: Boolean) {
        tab.background = roundBg(if (selected) blue else Color.WHITE, 22, softBlue)
        tab.setTextColor(if (selected) Color.WHITE else blue)
    }

    private fun emptyState(): View {
        val tv = TextView(this)
        tv.text = if (query.isNotBlank()) "No matches for \"$query\"" else "Nothing here yet"
        tv.textSize = 14f
        tv.setTextColor(greyBlue)
        tv.gravity = Gravity.CENTER
        tv.setPadding(0, dp(48), 0, 0)
        return tv
    }

    private fun makeCard(u: ManagedUser): View {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundBg(Color.WHITE, 16, Color.parseColor("#E3EDF9"))
        card.elevation = dp(2).toFloat()
        card.setPadding(dp(14), dp(14), dp(14), dp(14))
        val cardParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        cardParams.setMargins(0, 0, 0, dp(10))
        card.layoutParams = cardParams

        // Top row: avatar, name + subtitle, "more" menu
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL

        val avatar = TextView(this)
        avatar.text = u.name.firstOrNull()?.uppercase() ?: "?"
        avatar.textSize = 18f
        avatar.setTypeface(null, Typeface.BOLD)
        avatar.setTextColor(blue)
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
        name.text = u.name
        name.textSize = 15f
        name.setTypeface(null, Typeface.BOLD)
        name.setTextColor(navy)

        val subtitle = TextView(this)
        subtitle.textSize = 12f
        subtitle.setTextColor(greyBlue)
        subtitle.text = if (u.role == "student") {
            buildString {
                append("Class ${u.classId}")
                if (u.rollNo.isNotEmpty()) append("  •  Roll ${u.rollNo}")
                if (u.admissionNo.isNotEmpty()) append("  •  Adm ${u.admissionNo}")
            }
        } else {
            if (u.classTeacher) "Class Teacher of ${u.classId}" else "Subject Teacher"
        }

        texts.addView(name)
        texts.addView(subtitle)

        val more = TextView(this)
        more.text = "⋮"
        more.textSize = 22f
        more.setTextColor(greyBlue)
        more.setPadding(dp(10), 0, dp(4), 0)
        more.setOnClickListener { showMoreMenu(more, u) }

        top.addView(avatar)
        top.addView(texts)
        top.addView(more)
        card.addView(top)

        // Extra lines
        val extra = StringBuilder()
        if (u.role == "teacher" && u.assignmentsText.isNotEmpty()) extra.append("📘 Teaches: ${u.assignmentsText}\n")
        if (u.phone.isNotEmpty()) extra.append("📞 ${u.phone}\n")
        if (u.email.isNotEmpty()) extra.append("✉️ ${u.email}")
        if (extra.isNotEmpty()) {
            val info = TextView(this)
            info.text = extra.toString().trimEnd()
            info.textSize = 12f
            info.setTextColor(Color.parseColor("#546E7A"))
            info.setPadding(0, dp(10), 0, 0)
            card.addView(info)
        }

        // Action buttons
        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        actions.addView(makeButton("Details", false) { showDetails(u) })
        actions.addView(makeButton("Edit", true) { openEdit(u) })
        card.addView(actions)

        card.setOnClickListener { showDetails(u) }
        return card
    }

    private fun makeButton(text: String, filled: Boolean, onClick: () -> Unit): TextView {
        val b = TextView(this)
        b.text = text
        b.textSize = 13f
        b.setTypeface(null, Typeface.BOLD)
        b.gravity = Gravity.CENTER
        b.setPadding(0, dp(9), 0, dp(9))
        b.background = roundBg(if (filled) blue else Color.WHITE, 10, blue)
        b.setTextColor(if (filled) Color.WHITE else blue)
        val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        params.setMargins(dp(4), dp(12), dp(4), 0)
        b.layoutParams = params
        b.setOnClickListener { onClick() }
        return b
    }

    // ---------------- Actions ----------------

    private fun showMoreMenu(anchor: View, u: ManagedUser) {
        val popup = PopupMenu(this, anchor)
        if (u.phone.isNotEmpty()) popup.menu.add(0, 1, 0, "Call")
        popup.menu.add(0, 2, 1, "Send password reset email")
        popup.menu.add(0, 3, 2, "Remove ${if (u.role == "student") "student" else "teacher"}")
        if (u.role == "student") popup.menu.add(0, 4, 3, "Link parent account")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${u.phone}")))
                2 -> sendPasswordReset(u)
                3 -> confirmRemove(u)
                4 -> showLinkParentDialog(u)
            }
            true
        }
        popup.show()
    }

    private fun openEdit(u: ManagedUser) {
        val intent = Intent(this, EditUserActivity::class.java)
        intent.putExtra(EditUserActivity.EXTRA_UID, u.uid)
        startActivity(intent)
    }

    private fun showDetails(u: ManagedUser) {
        val lines = mutableListOf<String>()
        lines.add("Email: ${orDash(u.email)}")
        lines.add("Phone: ${orDash(u.phone)}")
        lines.add("Address: ${orDash(u.address)}")

        if (u.role == "student") {
            lines.add("Class: ${orDash(u.classId)}")
            lines.add("Roll No: ${orDash(u.rollNo)}")
            lines.add("Admission No: ${orDash(u.admissionNo)}")
            lines.add("Date of Birth: ${orDash(u.dob)}")
            lines.add("Gender: ${orDash(u.gender)}")
            lines.add("Guardian: ${orDash(u.guardianName)}")
            lines.add("Guardian Phone: ${orDash(u.guardianPhone)}")
        } else {
            lines.add("Employee ID: ${orDash(u.employeeId)}")
            lines.add("Qualification: ${orDash(u.qualification)}")
            lines.add("Date of Joining: ${orDash(u.dateOfJoining)}")
            lines.add(if (u.classTeacher) "Class Teacher of: ${u.classId}" else "Not a class teacher")
            lines.add("Teaches: ${orDash(u.assignmentsText)}")
        }

        AlertDialog.Builder(this)
            .setTitle(u.name)
            .setMessage(lines.joinToString("\n\n"))
            .setPositiveButton("Close", null)
            .setNeutralButton("Edit") { _, _ -> openEdit(u) }
            .show()
    }

    private fun sendPasswordReset(u: ManagedUser) {
        if (u.email.isBlank()) {
            Toast.makeText(this, "This user has no email saved", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Send reset email?")
            .setMessage("A password reset link will be emailed to ${u.email}.")
            .setPositiveButton("Send") { _, _ ->
                FirebaseHelper.auth.sendPasswordResetEmail(u.email)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Reset email sent to ${u.email}", Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmRemove(u: ManagedUser) {
        AlertDialog.Builder(this)
            .setTitle("Remove ${u.name}?")
            .setMessage(
                "This deletes ${u.name}'s profile, so they can no longer use the app. " +
                        "Their login account stays in Firebase Authentication (delete it in the Firebase console if you want it gone), " +
                        "and their old marks, attendance and fee records are kept."
            )
            .setPositiveButton("Remove") { _, _ -> removeUser(u) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun removeUser(u: ManagedUser) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(u.uid)
            .delete()
            .addOnSuccessListener {
                allUsers.removeAll { it.uid == u.uid }
                Toast.makeText(this, "${u.name} removed", Toast.LENGTH_SHORT).show()
                render()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to remove: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // ---------------- Helpers ----------------

    private fun orDash(value: String) = if (value.isBlank()) "—" else value

    // Sorts "1A" before "2A" before "10A"
    private fun classSortKey(classId: String): Int {
        val match = Regex("\\d+").find(classId)
        return match?.value?.toIntOrNull() ?: Int.MAX_VALUE
    }

    private fun roundBg(fill: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(radiusDp).toFloat()
        if (strokeColor != null) d.setStroke(dp(1), strokeColor)
        return d
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}