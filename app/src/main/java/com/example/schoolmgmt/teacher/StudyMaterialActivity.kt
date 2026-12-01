package com.example.schoolmgmt.teacher

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.StudyMaterial
import com.example.schoolmgmt.util.FirebaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyMaterialActivity : AppCompatActivity() {

    private lateinit var classSpinner: Spinner
    private lateinit var titleField: EditText
    private lateinit var linkField: EditText
    private lateinit var descField: EditText
    private lateinit var postButton: Button
    private lateinit var postsContainer: LinearLayout

    private val options = mutableListOf<Pair<String, String>>()   // (classId, subject)
    private var teacherName = "Teacher"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_study_material_teacher)

        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(16) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        classSpinner = findViewById(R.id.classSpinner)
        titleField = findViewById(R.id.titleField)
        linkField = findViewById(R.id.linkField)
        descField = findViewById(R.id.descField)
        postButton = findViewById(R.id.postButton)
        postsContainer = findViewById(R.id.postsContainer)

        postButton.setOnClickListener { post() }
        loadProfile()
    }

    private fun loadProfile() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                teacherName = doc.getString("name") ?: "Teacher"
                options.clear()

                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val ownClassId = doc.getString("classId") ?: ""
                if (isClassTeacher && ownClassId.isNotEmpty()) options.add(ownClassId to "General")

                @Suppress("UNCHECKED_CAST")
                val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                for (a in assignments) {
                    val c = a["classId"] ?: continue
                    val s = a["subject"] ?: continue
                    options.add(c to s)
                }

                if (options.isEmpty()) {
                    Toast.makeText(this, "You have no class assigned yet", Toast.LENGTH_LONG).show()
                    postButton.isEnabled = false
                } else {
                    val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options.map { "${it.first} — ${it.second}" })
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    classSpinner.adapter = adapter
                }
                loadMine()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun normalizeUrl(raw: String): String? {
        var u = raw.trim()
        if (u.isEmpty() || u.contains(' ')) return null
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        return if (Patterns.WEB_URL.matcher(u).matches()) u else null
    }

    private fun post() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        val position = classSpinner.selectedItemPosition
        if (position < 0 || position >= options.size) return
        val (classId, subject) = options[position]

        val title = titleField.text.toString().trim()
        val url = normalizeUrl(linkField.text.toString())

        if (title.isEmpty()) {
            Toast.makeText(this, "Enter a title", Toast.LENGTH_SHORT).show()
            return
        }
        if (url == null) {
            Toast.makeText(this, "Enter a valid link, e.g. https://drive.google.com/...", Toast.LENGTH_LONG).show()
            return
        }

        postButton.isEnabled = false
        val ref = FirebaseHelper.firestore.collection(FirebaseHelper.COL_STUDY_MATERIALS).document()
        val material = StudyMaterial(
            materialId = ref.id, classId = classId, subject = subject, title = title,
            description = descField.text.toString().trim(), url = url,
            postedBy = teacherName, teacherUid = uid
        )

        ref.set(material)
            .addOnSuccessListener {
                postButton.isEnabled = true
                titleField.text.clear()
                linkField.text.clear()
                descField.text.clear()
                Toast.makeText(this, "Posted to class $classId", Toast.LENGTH_SHORT).show()
                loadMine()
            }
            .addOnFailureListener { e ->
                postButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadMine() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_STUDY_MATERIALS)
            .whereEqualTo("teacherUid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val items = snapshot.documents.mapNotNull { it.toObject(StudyMaterial::class.java) }
                    .sortedByDescending { it.timestamp }
                render(items)
            }
    }

    private fun render(items: List<StudyMaterial>) {
        postsContainer.removeAllViews()
        if (items.isEmpty()) {
            val tv = TextView(this)
            tv.text = "You haven't posted anything yet"
            tv.setTextColor(Color.parseColor("#6B7F7A"))
            postsContainer.addView(tv)
            return
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        for (m in items) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.t_card_bg)
            card.elevation = dp(1).toFloat()
            card.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(10))
            card.layoutParams = params

            val title = TextView(this)
            title.text = m.title
            title.textSize = 15f
            title.setTypeface(null, Typeface.BOLD)
            title.setTextColor(Color.parseColor("#004D40"))

            val meta = TextView(this)
            meta.text = "Class ${m.classId} — ${m.subject}  ·  ${dateFormat.format(Date(m.timestamp))}"
            meta.textSize = 12f
            meta.setTextColor(Color.parseColor("#6B7F7A"))

            val link = TextView(this)
            link.text = m.url
            link.textSize = 12f
            link.maxLines = 1
            link.ellipsize = android.text.TextUtils.TruncateAt.END
            link.setTextColor(Color.parseColor("#00796B"))

            card.addView(title)
            card.addView(meta)
            card.addView(link)

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val open = Button(this)
            open.text = "Open"
            open.setOnClickListener { openLink(m.url) }
            val delete = Button(this)
            delete.text = "Delete"
            delete.setOnClickListener { confirmDelete(m) }
            row.addView(open)
            row.addView(delete)
            card.addView(row)

            postsContainer.addView(card)
        }
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "Can't open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(m: StudyMaterial) {
        AlertDialog.Builder(this)
            .setTitle("Delete this post?")
            .setMessage("Students will no longer see \"${m.title}\".")
            .setPositiveButton("Delete") { _, _ ->
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_STUDY_MATERIALS)
                    .document(m.materialId).delete()
                    .addOnSuccessListener { loadMine() }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}