package com.example.schoolmgmt.student

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Quiz
import com.example.schoolmgmt.model.QuizAttempt
import com.example.schoolmgmt.model.QuizParser
import com.example.schoolmgmt.util.ActiveStudent
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.LastSeenStore
import com.google.android.gms.tasks.Tasks
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudentQuizzesActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_quizzes)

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
        LastSeenStore.markSeen(this, "quizzes")   // clears the red badge on the dashboard
        ActiveStudent.ensureLoaded { load() }
    }

    private fun load() {
        val uid = FirebaseHelper.studentUid ?: return
        val db = FirebaseHelper.firestore

        db.collection(FirebaseHelper.COL_USERS).document(uid).get()
            .addOnSuccessListener { userDoc ->
                val classId = userDoc.getString("classId") ?: ""
                findViewById<TextView>(R.id.subtitleText).text = if (classId.isNotEmpty()) "Class $classId" else ""
                if (classId.isEmpty()) return@addOnSuccessListener

                db.collection(FirebaseHelper.COL_QUIZZES).whereEqualTo("classId", classId).get()
                    .addOnSuccessListener { snapshot ->
                        val quizzes = snapshot.documents.mapNotNull { QuizParser.quiz(it) }
                            .sortedByDescending { it.timestamp }
                        if (quizzes.isEmpty()) {
                            render(quizzes, emptyMap())
                            return@addOnSuccessListener
                        }

                        val tasks = quizzes.map {
                            db.collection(FirebaseHelper.COL_QUIZZES).document(it.quizId).collection("attempts").document(uid).get()
                        }
                        Tasks.whenAllComplete(tasks).addOnSuccessListener {
                            val attempts = mutableMapOf<String, QuizAttempt>()
                            quizzes.forEachIndexed { i, q ->
                                if (tasks[i].isSuccessful) QuizParser.attempt(tasks[i].result)?.let { attempts[q.quizId] = it }
                            }
                            render(quizzes, attempts)
                        }
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
    }

    private fun render(quizzes: List<Quiz>, attempts: Map<String, QuizAttempt>) {
        container.removeAllViews()
        if (quizzes.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No quizzes yet. Your teachers will post them here."
            tv.setTextColor(Color.parseColor("#5C7AA8"))
            container.addView(tv)
            return
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

        for (q in quizzes) {
            val attempt = attempts[q.quizId]

            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.admin_card_bg)
            card.elevation = dp(2).toFloat()
            card.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(12))
            card.layoutParams = params

            val title = TextView(this)
            title.text = "🧠  ${q.title}"
            title.textSize = 16f
            title.setTypeface(null, Typeface.BOLD)
            title.setTextColor(Color.parseColor("#0D47A1"))

            val meta = TextView(this)
            meta.text = "${q.subject}  ·  ${q.questions.size} questions  ·  ${q.teacherName}  ·  ${dateFormat.format(Date(q.timestamp))}"
            meta.textSize = 12f
            meta.setTextColor(Color.parseColor("#5C7AA8"))

            card.addView(title)
            card.addView(meta)

            if (attempt != null) {
                val pct = attempt.score * 100 / maxOf(1, attempt.total)
                val score = TextView(this)
                score.text = "Score: ${attempt.score}/${attempt.total}  ($pct%)"
                score.textSize = 15f
                score.setTypeface(null, Typeface.BOLD)
                score.setTextColor(Color.parseColor(if (pct >= 60) "#2E7D32" else "#EF6C00"))
                score.setPadding(0, dp(8), 0, 0)
                card.addView(score)

                val review = Button(this)
                review.text = "Review answers"
                review.setOnClickListener { open(q) }
                card.addView(review)
            } else if (ActiveStudent.isParent) {
                val pending = TextView(this)
                pending.text = "Not attempted yet"
                pending.textSize = 13f
                pending.setTextColor(Color.parseColor("#EF6C00"))
                pending.setPadding(0, dp(8), 0, 0)
                card.addView(pending)
            } else {
                val start = Button(this)
                start.text = "Start quiz"
                start.setOnClickListener { open(q) }
                card.addView(start)
            }

            container.addView(card)
        }
    }

    private fun open(q: Quiz) {
        startActivity(Intent(this, TakeQuizActivity::class.java).putExtra(TakeQuizActivity.EXTRA_QUIZ_ID, q.quizId))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}