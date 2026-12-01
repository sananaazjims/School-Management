package com.example.schoolmgmt.student

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.StudyMaterial
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyMaterialActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_study_material_student)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }
        container = findViewById(R.id.listContainer)
    }

    override fun onResume() {
        super.onResume()
        LastSeenStore.markSeen(this, "material")   // clears the red badge on the dashboard
        load()
    }

    private fun load() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                val classId = doc.getString("classId") ?: ""
                findViewById<TextView>(R.id.subtitleText).text = if (classId.isNotEmpty()) "Class $classId" else ""
                if (classId.isEmpty()) return@addOnSuccessListener

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_STUDY_MATERIALS)
                    .whereEqualTo("classId", classId)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        render(snapshot.documents.mapNotNull { it.toObject(StudyMaterial::class.java) })
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
    }

    private fun render(items: List<StudyMaterial>) {
        container.removeAllViews()
        if (items.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No study material has been shared yet"
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            container.addView(tv)
            return
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        val bySubject = items.groupBy { it.subject }.toSortedMap()

        for ((subject, list) in bySubject) {
            val header = TextView(this)
            header.text = subject.uppercase()
            header.textSize = 12f
            header.letterSpacing = 0.1f
            header.setTypeface(null, Typeface.BOLD)
            header.setTextColor(Color.parseColor("#1565C0"))
            header.setPadding(dp(4), dp(10), 0, dp(6))
            container.addView(header)

            for (m in list.sortedByDescending { it.timestamp }) {
                val card = LinearLayout(this)
                card.orientation = LinearLayout.VERTICAL
                card.setBackgroundResource(R.drawable.admin_card_bg)
                card.elevation = dp(2).toFloat()
                card.setPadding(dp(14), dp(12), dp(14), dp(12))
                val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                params.setMargins(0, 0, 0, dp(10))
                card.layoutParams = params

                val title = TextView(this)
                title.text = "📖  ${m.title}"
                title.textSize = 15f
                title.setTypeface(null, Typeface.BOLD)
                title.setTextColor(Color.parseColor("#0D47A1"))
                card.addView(title)

                if (m.description.isNotEmpty()) {
                    val desc = TextView(this)
                    desc.text = m.description
                    desc.textSize = 13f
                    desc.setTextColor(Color.parseColor("#37474F"))
                    desc.setPadding(0, dp(4), 0, 0)
                    card.addView(desc)
                }

                val meta = TextView(this)
                meta.text = "${m.postedBy}  ·  ${dateFormat.format(Date(m.timestamp))}   ·   Tap to open"
                meta.textSize = 11f
                meta.setTextColor(Color.parseColor("#5C7AA8"))
                meta.setPadding(0, dp(6), 0, 0)
                card.addView(meta)

                card.setOnClickListener {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.url)))
                    } catch (e: Exception) {
                        Toast.makeText(this, "Can't open this link", Toast.LENGTH_SHORT).show()
                    }
                }
                container.addView(card)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}