package com.example.schoolmgmt.teacher

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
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
import com.example.schoolmgmt.util.FirebaseHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class QuizResultsActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quiz_results)

        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(16) + top, v.paddingRight, v.paddingBottom)
            insets
        }
        container = findViewById(R.id.listContainer)

        val quizId = intent.getStringExtra(EXTRA_QUIZ_ID)
        if (quizId == null) {
            finish()
            return
        }
        load(quizId)
    }

    private fun load(quizId: String) {
        val db = FirebaseHelper.firestore
        db.collection(FirebaseHelper.COL_QUIZZES).document(quizId).get()
            .addOnSuccessListener { quizDoc ->
                val quiz = QuizParser.quiz(quizDoc)
                if (quiz == null) {
                    Toast.makeText(this, "This quiz no longer exists", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }

                db.collection(FirebaseHelper.COL_QUIZZES).document(quizId).collection("attempts").get()
                    .addOnSuccessListener { attemptSnap ->
                        val attempts = attemptSnap.documents.mapNotNull { QuizParser.attempt(it) }

                        db.collection(FirebaseHelper.COL_USERS)
                            .whereEqualTo("role", "student")
                            .whereEqualTo("classId", quiz.classId)
                            .get()
                            .addOnSuccessListener { studentSnap ->
                                val students = studentSnap.documents.map { it.id to (it.getString("name") ?: "Student") }
                                render(quiz, attempts, students)
                            }
                            .addOnFailureListener { render(quiz, attempts, emptyList()) }
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to load results: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
    }

    private fun render(quiz: Quiz, attempts: List<QuizAttempt>, students: List<Pair<String, String>>) {
        findViewById<TextView>(R.id.titleText).text = quiz.title
        findViewById<TextView>(R.id.metaText).text = "Class ${quiz.classId} — ${quiz.subject}  ·  ${quiz.questions.size} questions"

        val average = if (attempts.isEmpty()) 0.0 else attempts.sumOf { it.score * 100.0 / maxOf(1, it.total) } / attempts.size
        val classSize = if (students.isEmpty()) attempts.size else students.size
        findViewById<TextView>(R.id.summaryText).text =
            "${attempts.size} of $classSize attempted" +
                    if (attempts.isNotEmpty()) "  ·  class average ${"%.0f".format(average)}%" else ""

        container.removeAllViews()
        val timeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

        container.addView(sectionLabel("SUBMITTED  (${attempts.size})"))
        if (attempts.isEmpty()) {
            container.addView(plain("Nobody has attempted this quiz yet"))
        }
        for (a in attempts.sortedWith(compareByDescending<QuizAttempt> { it.score }.thenBy { it.studentName })) {
            val pct = a.score * 100 / maxOf(1, a.total)

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setBackgroundResource(R.drawable.t_card_bg)
            row.setPadding(dp(14), dp(10), dp(14), dp(10))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(8))
            row.layoutParams = params

            val texts = LinearLayout(this)
            texts.orientation = LinearLayout.VERTICAL
            texts.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val name = TextView(this)
            name.text = a.studentName
            name.textSize = 14f
            name.setTypeface(null, Typeface.BOLD)
            name.setTextColor(Color.parseColor("#004D40"))

            val time = TextView(this)
            time.text = timeFormat.format(Date(a.timestamp))
            time.textSize = 11f
            time.setTextColor(Color.parseColor("#6B7F7A"))

            texts.addView(name)
            texts.addView(time)

            val score = TextView(this)
            score.text = "${a.score}/${a.total}  ·  $pct%"
            score.textSize = 14f
            score.setTypeface(null, Typeface.BOLD)
            score.setTextColor(Color.parseColor(if (pct >= 60) "#2E7D32" else "#EF6C00"))

            row.addView(texts)
            row.addView(score)
            container.addView(row)
        }

        val doneIds = attempts.map { it.studentUid }.toSet()
        val pending = students.filter { it.first !in doneIds }.sortedBy { it.second }
        if (pending.isNotEmpty()) {
            container.addView(sectionLabel("NOT ATTEMPTED YET  (${pending.size})"))
            container.addView(plain(pending.joinToString("\n") { "•  ${it.second}" }))
        }
    }

    private fun sectionLabel(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 12f
        tv.letterSpacing = 0.1f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(Color.parseColor("#00796B"))
        tv.setPadding(dp(4), dp(14), 0, dp(8))
        return tv
    }

    private fun plain(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 13f
        tv.setTextColor(Color.parseColor("#455A64"))
        tv.setPadding(dp(4), 0, 0, dp(8))
        return tv
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_QUIZ_ID = "extra_quiz_id"
    }
}