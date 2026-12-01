package com.example.schoolmgmt.admin

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.DocumentSnapshot

class ParentsActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout
    private lateinit var summaryText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parents)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        container = findViewById(R.id.listContainer)
        summaryText = findViewById(R.id.summaryText)
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        val db = FirebaseHelper.firestore
        db.collection(FirebaseHelper.COL_USERS).whereEqualTo("role", "student").get()
            .addOnSuccessListener { studentSnap ->
                val kids = studentSnap.documents.associate {
                    it.id to "${it.getString("name") ?: "Unknown"} (${it.getString("classId") ?: "-"})"
                }
                db.collection(FirebaseHelper.COL_USERS).whereEqualTo("role", "parent").get()
                    .addOnSuccessListener { parentSnap -> render(parentSnap.documents, kids) }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render(parents: List<DocumentSnapshot>, kids: Map<String, String>) {
        container.removeAllViews()
        summaryText.text = "${parents.size} parent account(s)"

        if (parents.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No parents yet. Open Manage Users, tap ⋮ on a student, and choose \"Link parent account\"."
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            container.addView(tv)
            return
        }

        for (p in parents.sortedBy { it.getString("name") ?: "" }) {
            val name = p.getString("name") ?: "Parent"
            val email = p.getString("email") ?: ""
            val phone = p.getString("phone") ?: ""
            val childIds = (p.get("childUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val childText = if (childIds.isEmpty()) "No children linked"
            else childIds.joinToString("\n") { "• " + (kids[it] ?: "(removed student)") }

            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.admin_card_bg)
            card.elevation = dp(2).toFloat()
            card.setPadding(dp(14), dp(14), dp(14), dp(14))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(12))
            card.layoutParams = params

            val title = TextView(this)
            title.text = name
            title.textSize = 16f
            title.setTypeface(null, Typeface.BOLD)
            title.setTextColor(Color.parseColor("#0D47A1"))

            val contact = TextView(this)
            contact.text = "✉️ $email" + if (phone.isNotEmpty()) "\n📞 $phone" else ""
            contact.textSize = 12f
            contact.setTextColor(Color.parseColor("#546E7A"))
            contact.setPadding(0, dp(4), 0, 0)

            val children = TextView(this)
            children.text = "Children:\n$childText"
            children.textSize = 13f
            children.setTextColor(Color.parseColor("#37474F"))
            children.setPadding(0, dp(8), 0, 0)

            card.addView(title)
            card.addView(contact)
            card.addView(children)

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val reset = Button(this)
            reset.text = "Reset password"
            reset.setOnClickListener { sendReset(email) }
            val remove = Button(this)
            remove.text = "Remove"
            remove.setOnClickListener { confirmRemove(p.id, name) }
            row.addView(reset)
            row.addView(remove)
            card.addView(row)

            container.addView(card)
        }
    }

    private fun sendReset(email: String) {
        if (email.isBlank()) {
            Toast.makeText(this, "No email saved", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Send reset email?")
            .setMessage("A password reset link will be sent to $email.")
            .setPositiveButton("Send") { _, _ ->
                FirebaseHelper.auth.sendPasswordResetEmail(email)
                    .addOnSuccessListener { Toast.makeText(this, "Reset email sent", Toast.LENGTH_LONG).show() }
                    .addOnFailureListener { e -> Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show() }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmRemove(uid: String, name: String) {
        AlertDialog.Builder(this)
            .setTitle("Remove $name?")
            .setMessage("They can no longer use the app, and their children are unlinked. Their login stays in Firebase Authentication until you delete it in the console. You can link them again from Manage Users.")
            .setPositiveButton("Remove") { _, _ ->
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "$name removed", Toast.LENGTH_SHORT).show()
                        load()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}