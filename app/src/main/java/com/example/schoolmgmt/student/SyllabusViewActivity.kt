package com.example.schoolmgmt.student

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.ActiveStudent
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SyllabusViewActivity : AppCompatActivity() {

    private class SubjectProgress(
        val subject: String,
        val chapters: List<Pair<String, Boolean>>,
        val teacher: String,
        val updatedAt: Long
    )

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_syllabus_view)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }
        container = findViewById(R.id.listContainer)
        ActiveStudent.ensureLoaded { load() }
    }

    private fun load() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                val classId = doc.getString("classId") ?: ""
                findViewById<TextView>(R.id.subtitleText).text = if (classId.isNotEmpty()) "Class $classId" else ""
                if (classId.isEmpty()) return@addOnSuccessListener

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_SYLLABUS)
                    .whereEqualTo("classId", classId)
                    .get()
                    .addOnSuccessListener { snapshot -> render(snapshot.documents) }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
    }

    private fun parse(d: DocumentSnapshot): SubjectProgress? {
        val subject = d.getString("subject") ?: return null
        val raw = d.get("chapters") as? List<*> ?: return null
        val chapters = raw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val title = m["title"] as? String ?: return@mapNotNull null
            Pair(title, m["done"] as? Boolean ?: false)
        }
        if (chapters.isEmpty()) return null
        return SubjectProgress(subject, chapters, d.getString("teacherName") ?: "", d.getLong("updatedAt") ?: 0L)
    }

    private fun render(docs: List<DocumentSnapshot>) {
        container.removeAllViews()
        val items = docs.mapNotNull { parse(it) }.sortedBy { it.subject }

        if (items.isEmpty()) {
            val tv = TextView(this)
            tv.text = "The teachers haven't added their syllabus yet"
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            container.addView(tv)
            return
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

        for (s in items) {
            val done = s.chapters.count { it.second }
            val pct = done * 100 / s.chapters.size

            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.admin_card_bg)
            card.elevation = dp(2).toFloat()
            card.setPadding(dp(14), dp(14), dp(14), dp(14))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(12))
            card.layoutParams = params

            val top = LinearLayout(this)
            top.orientation = LinearLayout.HORIZONTAL
            top.gravity = Gravity.CENTER_VERTICAL

            val title = TextView(this)
            title.text = s.subject
            title.textSize = 16f
            title.setTypeface(null, Typeface.BOLD)
            title.setTextColor(Color.parseColor("#0D47A1"))
            title.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val percent = TextView(this)
            percent.text = "$pct%"
            percent.textSize = 16f
            percent.setTypeface(null, Typeface.BOLD)
            percent.setTextColor(Color.parseColor(if (pct == 100) "#2E7D32" else "#1565C0"))

            top.addView(title)
            top.addView(percent)

            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
            bar.max = 100
            bar.progress = pct
            bar.progressTintList = ColorStateList.valueOf(Color.parseColor(if (pct == 100) "#2E7D32" else "#1565C0"))
            val barParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(10))
            barParams.setMargins(0, dp(8), 0, dp(6))
            bar.layoutParams = barParams

            val meta = TextView(this)
            meta.text = "$done of ${s.chapters.size} chapters done" +
                    (if (s.teacher.isNotEmpty()) "  ·  ${s.teacher}" else "") +
                    (if (s.updatedAt > 0) "  ·  updated ${dateFormat.format(Date(s.updatedAt))}" else "")
            meta.textSize = 12f
            meta.setTextColor(Color.parseColor("#5C7AA8"))

            val list = LinearLayout(this)
            list.orientation = LinearLayout.VERTICAL
            list.setPadding(0, dp(8), 0, 0)
            for ((chapterTitle, isDone) in s.chapters) {
                val line = TextView(this)
                line.text = (if (isDone) "✓  " else "○  ") + chapterTitle
                line.textSize = 13f
                line.setTextColor(Color.parseColor(if (isDone) "#2E7D32" else "#546E7A"))
                line.setPadding(0, dp(3), 0, dp(3))
                list.addView(line)
            }
            // Long syllabi start collapsed. Tap the card to open or close the chapter list.
            list.visibility = if (s.chapters.size > 8) View.GONE else View.VISIBLE
            card.setOnClickListener { list.visibility = if (list.visibility == View.VISIBLE) View.GONE else View.VISIBLE }

            card.addView(top)
            card.addView(bar)
            card.addView(meta)
            card.addView(list)
            container.addView(card)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}