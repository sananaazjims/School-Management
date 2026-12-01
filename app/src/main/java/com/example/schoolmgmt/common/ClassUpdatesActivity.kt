package com.example.schoolmgmt.common

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.ClassPost
import com.example.schoolmgmt.util.ActiveStudent
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClassUpdatesActivity : AppCompatActivity() {

    private lateinit var chipsScroll: View
    private lateinit var chipsContainer: LinearLayout
    private lateinit var composeBar: View
    private lateinit var postInput: EditText
    private lateinit var postButton: Button
    private lateinit var container: LinearLayout
    private lateinit var subtitleText: TextView

    private var isTeacher = false
    private var myUid = ""
    private var myName = "Teacher"
    private var classIds: List<String> = emptyList()
    private var selectedClass = ""
    private var listener: ListenerRegistration? = null

    private val timeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_class_updates)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        chipsScroll = findViewById(R.id.chipsScroll)
        chipsContainer = findViewById(R.id.chipsContainer)
        composeBar = findViewById(R.id.composeBar)
        postInput = findViewById(R.id.postInput)
        postButton = findViewById(R.id.postButton)
        container = findViewById(R.id.postsContainer)
        subtitleText = findViewById(R.id.subtitleText)

        postButton.setOnClickListener { post() }
        loadContext()
    }

    override fun onResume() {
        super.onResume()
        if (!isTeacher) LastSeenStore.markSeen(this, "classupdates")   // clears the badge on the dashboard
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
    }

    private fun loadContext() {
        myUid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(myUid).get()
            .addOnSuccessListener { doc ->
                if (doc.getString("role") == "teacher") {
                    isTeacher = true
                    myName = doc.getString("name") ?: "Teacher"
                    val own = doc.getString("classId") ?: ""
                    val classTeacher = doc.getBoolean("classTeacher") ?: false

                    @Suppress("UNCHECKED_CAST")
                    val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                    classIds = (
                            listOfNotNull(if (classTeacher && own.isNotEmpty()) own else null) +
                                    assignments.mapNotNull { it["classId"] }
                            ).distinct().sortedWith(compareBy({ classSortKey(it) }, { it }))

                    subtitleText.text = "Post a message to a whole class"
                    composeBar.visibility = View.VISIBLE
                    chipsScroll.visibility = View.VISIBLE
                    selectClass(classIds.firstOrNull() ?: "")
                } else {
                    ActiveStudent.ensureLoaded {
                        val sUid = FirebaseHelper.studentUid ?: return@ensureLoaded
                        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(sUid).get()
                            .addOnSuccessListener { s ->
                                val classId = s.getString("classId") ?: ""
                                subtitleText.text = if (classId.isNotEmpty()) "Updates from the teachers of class $classId" else ""
                                selectClass(classId)
                            }
                    }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun selectClass(classId: String) {
        selectedClass = classId
        if (isTeacher) buildChips()
        listen()
    }

    private fun buildChips() {
        chipsContainer.removeAllViews()
        if (classIds.isEmpty()) {
            val tv = TextView(this)
            tv.text = "You have no class assigned yet"
            chipsContainer.addView(tv)
            return
        }
        for (c in classIds) {
            val selected = c == selectedClass
            val chip = TextView(this)
            chip.text = "Class $c"
            chip.textSize = 13f
            chip.setTypeface(null, Typeface.BOLD)
            chip.setTextColor(if (selected) Color.WHITE else Color.parseColor("#1565C0"))
            chip.setPadding(dp(16), dp(7), dp(16), dp(7))
            val bg = GradientDrawable()
            bg.cornerRadius = dp(18).toFloat()
            bg.setColor(if (selected) Color.parseColor("#1565C0") else Color.WHITE)
            bg.setStroke(dp(1), Color.parseColor("#BBDEFB"))
            chip.background = bg
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, dp(8), 0)
            chip.layoutParams = params
            chip.setOnClickListener { if (c != selectedClass) selectClass(c) }
            chipsContainer.addView(chip)
        }
    }

    private fun listen() {
        listener?.remove()
        container.removeAllViews()

        if (selectedClass.isEmpty()) {
            val tv = TextView(this)
            tv.text = if (isTeacher) "Choose a class to post to" else "No class is assigned yet"
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            container.addView(tv)
            return
        }

        listener = FirebaseHelper.firestore.collection(FirebaseHelper.COL_CLASS_CHANNEL)
            .document(selectedClass).collection("posts")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "Could not load updates: ${error.message}", Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                render(snapshot.documents.mapNotNull { it.toObject(ClassPost::class.java) })
            }
    }

    private fun render(posts: List<ClassPost>) {
        container.removeAllViews()
        if (posts.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No updates for this class yet"
            tv.gravity = Gravity.CENTER
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            tv.setPadding(0, dp(30), 0, 0)
            container.addView(tv)
            return
        }

        for (p in posts) {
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

            val who = TextView(this)
            who.text = "${p.senderName}  ·  ${timeFormat.format(Date(p.timestamp))}"
            who.textSize = 12f
            who.setTypeface(null, Typeface.BOLD)
            who.setTextColor(Color.parseColor("#1565C0"))

            val body = TextView(this)
            body.text = p.text
            body.textSize = 15f
            body.setTextColor(Color.parseColor("#263238"))
            body.setPadding(0, dp(6), 0, 0)

            card.addView(who)
            card.addView(body)

            if (isTeacher && p.senderUid == myUid) {
                val hint = TextView(this)
                hint.text = "Long-press to delete"
                hint.textSize = 10f
                hint.setTextColor(Color.parseColor("#90A4AE"))
                hint.setPadding(0, dp(6), 0, 0)
                card.addView(hint)
                card.setOnLongClickListener { confirmDelete(p); true }
            }
            container.addView(card)
        }
    }

    private fun post() {
        val text = postInput.text.toString().trim()
        if (text.isEmpty() || selectedClass.isEmpty()) return
        if (text.length > 1000) {
            Toast.makeText(this, "Update is too long (max 1000 characters)", Toast.LENGTH_SHORT).show()
            return
        }

        postButton.isEnabled = false
        val ref = FirebaseHelper.firestore.collection(FirebaseHelper.COL_CLASS_CHANNEL)
            .document(selectedClass).collection("posts").document()

        ref.set(
            ClassPost(
                postId = ref.id, classId = selectedClass, senderUid = myUid,
                senderName = myName, text = text, timestamp = System.currentTimeMillis()
            )
        )
            .addOnSuccessListener {
                postButton.isEnabled = true
                postInput.text.clear()
            }
            .addOnFailureListener { e ->
                postButton.isEnabled = true
                Toast.makeText(this, "Could not post: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun confirmDelete(p: ClassPost) {
        AlertDialog.Builder(this)
            .setTitle("Delete this update?")
            .setMessage("Students and parents will no longer see it.")
            .setPositiveButton("Delete") { _, _ ->
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_CLASS_CHANNEL)
                    .document(p.classId).collection("posts").document(p.postId).delete()
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun classSortKey(classId: String): Int =
        Regex("\\d+").find(classId)?.value?.toIntOrNull() ?: Int.MAX_VALUE

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}