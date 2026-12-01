package com.example.schoolmgmt.common

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.admin.EditSchoolInfoActivity
import com.example.schoolmgmt.student.StudentDashboardActivity
import com.example.schoolmgmt.util.FirebaseHelper

class AboutSchoolActivity : AppCompatActivity() {

    private lateinit var linksContainer: LinearLayout
    private lateinit var editButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about_school)

        linksContainer = findViewById(R.id.linksContainer)
        editButton = findViewById(R.id.editButton)

        // Keep the header below the status bar on edge-to-edge phones
        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(28) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        editButton.setOnClickListener {
            startActivity(Intent(this, EditSchoolInfoActivity::class.java))
        }
    }

    // Reload each time, so edits made by the admin show straight away
    override fun onResume() {
        super.onResume()
        showEditButtonForAdmin()
        loadSchoolInfo()
    }

    private fun showEditButtonForAdmin() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                editButton.visibility = if (doc.getString("role") == "admin") View.VISIBLE else View.GONE
            }
    }

    private fun loadSchoolInfo() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SCHOOL)
            .document("info")
            .get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name")?.ifBlank { null } ?: StudentDashboardActivity.SCHOOL_NAME
                val tagline = doc.getString("tagline") ?: ""
                val about = doc.getString("about") ?: ""

                findViewById<TextView>(R.id.schoolNameText).text = name
                findViewById<TextView>(R.id.taglineText).text = tagline
                findViewById<View>(R.id.taglineText).visibility = if (tagline.isBlank()) View.GONE else View.VISIBLE
                findViewById<TextView>(R.id.aboutText).text =
                    about.ifBlank { "The school hasn't added its description yet." }

                linksContainer.removeAllViews()
                val links = listOf(
                    Triple("🌐", "Website", doc.getString("website") ?: ""),
                    Triple("📘", "Facebook", doc.getString("facebook") ?: ""),
                    Triple("📸", "Instagram", doc.getString("instagram") ?: ""),
                    Triple("▶️", "YouTube", doc.getString("youtube") ?: "")
                ).filter { it.third.isNotBlank() }

                if (links.isEmpty()) {
                    val tv = TextView(this)
                    tv.text = "No links added yet."
                    tv.setTextColor(Color.GRAY)
                    tv.setPadding(0, dp(10), 0, dp(4))
                    linksContainer.addView(tv)
                } else {
                    for ((icon, label, url) in links) linksContainer.addView(makeLinkRow(icon, label, url))
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun makeLinkRow(icon: String, label: String, url: String): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(12), 0, dp(12))

        val iconView = TextView(this)
        iconView.text = icon
        iconView.textSize = 22f
        iconView.gravity = Gravity.CENTER
        iconView.setBackgroundResource(R.drawable.icon_bg)
        iconView.layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))

        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val textsParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        textsParams.setMargins(dp(12), 0, dp(8), 0)
        texts.layoutParams = textsParams

        val title = TextView(this)
        title.text = label
        title.textSize = 15f
        title.setTextColor(Color.parseColor("#0D47A1"))
        title.setTypeface(null, android.graphics.Typeface.BOLD)

        val sub = TextView(this)
        sub.text = url
        sub.textSize = 12f
        sub.maxLines = 1
        sub.ellipsize = android.text.TextUtils.TruncateAt.END
        sub.setTextColor(Color.parseColor("#5C7AA8"))

        texts.addView(title)
        texts.addView(sub)

        val chevron = TextView(this)
        chevron.text = "›"
        chevron.textSize = 24f
        chevron.setTextColor(Color.parseColor("#90A4AE"))

        row.addView(iconView)
        row.addView(texts)
        row.addView(chevron)
        row.setOnClickListener { openLink(url) }
        return row
    }

    private fun openLink(url: String) {
        val fixed = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fixed)))
        } catch (e: Exception) {
            Toast.makeText(this, "Can't open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}