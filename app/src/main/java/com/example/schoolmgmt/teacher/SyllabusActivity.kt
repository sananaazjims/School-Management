package com.example.schoolmgmt.teacher

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SyllabusActivity : AppCompatActivity() {

    private class Chapter(var title: String, var done: Boolean, var doneAt: Long)

    private lateinit var subjectSpinner: Spinner
    private lateinit var progressText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var chaptersContainer: LinearLayout
    private lateinit var addField: EditText
    private lateinit var addButton: Button

    private val options = mutableListOf<Pair<String, String>>()   // (classId, subject)
    private val chapters = mutableListOf<Chapter>()
    private var current: Pair<String, String>? = null
    private var teacherUid = ""
    private var teacherName = "Teacher"

    private val dateFormat = SimpleDateFormat("dd MMM", Locale.ENGLISH)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_syllabus_teacher)

        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(16) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        subjectSpinner = findViewById(R.id.subjectSpinner)
        progressText = findViewById(R.id.progressText)
        progressBar = findViewById(R.id.progressBar)
        chaptersContainer = findViewById(R.id.chaptersContainer)
        addField = findViewById(R.id.addField)
        addButton = findViewById(R.id.addButton)

        progressBar.progressTintList = ColorStateList.valueOf(Color.parseColor("#00796B"))

        subjectSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val pair = options.getOrNull(position) ?: return
                current = pair
                load(pair)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        addButton.setOnClickListener { addChapters() }
        loadProfile()
    }

    private fun loadProfile() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        teacherUid = uid
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                teacherName = doc.getString("name") ?: "Teacher"
                options.clear()

                @Suppress("UNCHECKED_CAST")
                val assignments = doc.get("teachingAssignments") as? List<Map<String, String>> ?: emptyList()
                for (a in assignments) {
                    val c = a["classId"] ?: continue
                    val s = a["subject"] ?: continue
                    if (c to s !in options) options.add(c to s)
                }

                if (options.isEmpty()) {
                    Toast.makeText(this, "You have no subject assigned yet", Toast.LENGTH_LONG).show()
                    addButton.isEnabled = false
                    progressText.text = "No subject assigned"
                    return@addOnSuccessListener
                }

                val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options.map { "${it.first} — ${it.second}" })
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                subjectSpinner.adapter = adapter
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun docId(classId: String, subject: String): String =
        "${classId}_$subject".replace(Regex("[^A-Za-z0-9_]"), "_")

    private fun load(pair: Pair<String, String>) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SYLLABUS)
            .document(docId(pair.first, pair.second)).get()
            .addOnSuccessListener { doc ->
                if (current != pair) return@addOnSuccessListener   // the teacher already picked another subject
                chapters.clear()
                val raw = doc.get("chapters") as? List<*> ?: emptyList<Any>()
                for (item in raw) {
                    val m = item as? Map<*, *> ?: continue
                    val title = m["title"] as? String ?: continue
                    chapters.add(Chapter(title, m["done"] as? Boolean ?: false, (m["doneAt"] as? Number)?.toLong() ?: 0L))
                }
                render()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun save() {
        val (classId, subject) = current ?: return
        val data = mapOf(
            "classId" to classId,
            "subject" to subject,
            "teacherUid" to teacherUid,
            "teacherName" to teacherName,
            "chapters" to chapters.map { mapOf("title" to it.title, "done" to it.done, "doneAt" to it.doneAt) },
            "updatedAt" to System.currentTimeMillis()
        )
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SYLLABUS)
            .document(docId(classId, subject)).set(data)
            .addOnFailureListener { e ->
                Toast.makeText(this, "Could not save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun label(ch: Chapter): String =
        if (ch.done && ch.doneAt > 0) "${ch.title}\nDone on ${dateFormat.format(Date(ch.doneAt))}" else ch.title

    private fun updateProgress() {
        val done = chapters.count { it.done }
        val pct = if (chapters.isEmpty()) 0 else done * 100 / chapters.size
        progressText.text = if (chapters.isEmpty()) "No chapters yet" else "$done of ${chapters.size} chapters  ·  $pct%"
        progressBar.progress = pct
    }

    private fun render() {
        chaptersContainer.removeAllViews()
        updateProgress()

        if (chapters.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No chapters yet. Add them below, one per line."
            tv.setTextColor(Color.parseColor("#6B7F7A"))
            tv.setPadding(dp(4), 0, 0, dp(10))
            chaptersContainer.addView(tv)
            return
        }

        chapters.forEachIndexed { index, ch ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setBackgroundResource(R.drawable.t_card_bg)
            row.setPadding(dp(10), dp(6), dp(6), dp(6))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(8))
            row.layoutParams = params

            val box = CheckBox(this)
            box.text = label(ch)
            box.textSize = 14f
            box.isChecked = ch.done
            box.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            box.setOnCheckedChangeListener { _, checked ->
                ch.done = checked
                ch.doneAt = if (checked) System.currentTimeMillis() else 0L
                box.text = label(ch)
                updateProgress()
                save()
            }

            val delete = TextView(this)
            delete.text = "✕"
            delete.textSize = 16f
            delete.setTextColor(Color.parseColor("#B0BEC5"))
            delete.setPadding(dp(12), dp(8), dp(12), dp(8))
            delete.setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle("Remove this chapter?")
                    .setMessage(ch.title)
                    .setPositiveButton("Remove") { _, _ ->
                        chapters.removeAt(index)
                        save()
                        render()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }

            row.addView(box)
            row.addView(delete)
            chaptersContainer.addView(row)
        }
    }

    private fun addChapters() {
        if (current == null) {
            Toast.makeText(this, "Choose a class and subject first", Toast.LENGTH_SHORT).show()
            return
        }
        val lines = addField.text.toString().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return
        if (chapters.size + lines.size > 80) {
            Toast.makeText(this, "A subject can have up to 80 chapters", Toast.LENGTH_SHORT).show()
            return
        }
        lines.forEach { chapters.add(Chapter(it.take(120), false, 0L)) }
        addField.text.clear()
        save()
        render()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}