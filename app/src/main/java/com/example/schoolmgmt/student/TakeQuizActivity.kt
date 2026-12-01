package com.example.schoolmgmt.student

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Quiz
import com.example.schoolmgmt.model.QuizAttempt
import com.example.schoolmgmt.model.QuizParser
import com.example.schoolmgmt.util.ActiveStudent
import com.example.schoolmgmt.util.FirebaseHelper

class TakeQuizActivity : AppCompatActivity() {

    private lateinit var titleText: TextView
    private lateinit var progressText: TextView
    private lateinit var content: LinearLayout
    private lateinit var bottomBar: View
    private lateinit var backButton: Button
    private lateinit var nextButton: Button

    private var quiz: Quiz? = null
    private var answers = IntArray(0)
    private var index = 0
    private var studentName = "Student"
    private var taking = false

    private val blue = Color.parseColor("#1565C0")
    private val green = Color.parseColor("#2E7D32")
    private val red = Color.parseColor("#C62828")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_take_quiz)

        val root = findViewById<View>(R.id.rootLayout)
        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.setPadding(header.paddingLeft, dp(20) + bars.top, header.paddingRight, header.paddingBottom)
            v.setPadding(0, 0, 0, bars.bottom)
            insets
        }

        titleText = findViewById(R.id.titleText)
        progressText = findViewById(R.id.progressText)
        content = findViewById(R.id.contentContainer)
        bottomBar = findViewById(R.id.bottomBar)
        backButton = findViewById(R.id.backButton)
        nextButton = findViewById(R.id.nextButton)

        backButton.setOnClickListener {
            if (index > 0) { index--; showQuestion() }
        }
        nextButton.setOnClickListener {
            val q = quiz ?: return@setOnClickListener
            if (index < q.questions.size - 1) { index++; showQuestion() } else confirmSubmit()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (taking) {
                    AlertDialog.Builder(this@TakeQuizActivity)
                        .setTitle("Leave the quiz?")
                        .setMessage("Your answers will be lost and you can't start again later.")
                        .setPositiveButton("Leave") { _, _ -> taking = false; finish() }
                        .setNegativeButton("Stay", null)
                        .show()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        ActiveStudent.ensureLoaded { load() }
    }

    private fun load() {
        val quizId = intent.getStringExtra(EXTRA_QUIZ_ID)
        val studentUid = FirebaseHelper.studentUid
        if (quizId == null || studentUid == null) {
            finish()
            return
        }

        val db = FirebaseHelper.firestore
        db.collection(FirebaseHelper.COL_QUIZZES).document(quizId).get()
            .addOnSuccessListener { quizDoc ->
                val q = QuizParser.quiz(quizDoc)
                if (q == null) {
                    Toast.makeText(this, "This quiz is no longer available", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }
                quiz = q
                titleText.text = q.title

                db.collection(FirebaseHelper.COL_QUIZZES).document(quizId).collection("attempts").document(studentUid).get()
                    .addOnSuccessListener { attemptDoc ->
                        val attempt = QuizParser.attempt(attemptDoc)
                        when {
                            attempt != null -> showReview(q, attempt)
                            ActiveStudent.isParent -> {
                                Toast.makeText(this, "Quizzes are taken by the student. You'll see the result here once they finish.", Toast.LENGTH_LONG).show()
                                finish()
                            }
                            else -> {
                                db.collection(FirebaseHelper.COL_USERS).document(studentUid).get()
                                    .addOnSuccessListener { u ->
                                        studentName = u.getString("name") ?: "Student"
                                        startQuiz(q)
                                    }
                            }
                        }
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
                        finish()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            }
    }

    // ---------------- Taking the quiz ----------------

    private fun startQuiz(q: Quiz) {
        answers = IntArray(q.questions.size) { -1 }
        index = 0
        taking = true
        bottomBar.visibility = View.VISIBLE
        showQuestion()
    }

    private fun showQuestion() {
        val q = quiz ?: return
        val question = q.questions[index]

        progressText.text = "Question ${index + 1} of ${q.questions.size}"
        content.removeAllViews()

        val text = TextView(this)
        text.text = question.text
        text.textSize = 18f
        text.setTypeface(null, Typeface.BOLD)
        text.setTextColor(Color.parseColor("#0D2B4E"))
        text.setPadding(dp(2), dp(4), dp(2), dp(14))
        content.addView(text)

        question.options.forEachIndexed { i, option ->
            val selected = answers[index] == i
            val card = TextView(this)
            card.text = "${'A' + i}.   $option"
            card.textSize = 16f
            card.setPadding(dp(16), dp(14), dp(16), dp(14))
            card.setTextColor(Color.parseColor("#0D2B4E"))

            val bg = GradientDrawable()
            bg.cornerRadius = dp(12).toFloat()
            bg.setColor(if (selected) Color.parseColor("#E3F2FD") else Color.WHITE)
            bg.setStroke(dp(if (selected) 2 else 1), if (selected) blue else Color.parseColor("#D6E4F5"))
            card.background = bg

            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(10))
            card.layoutParams = params
            card.setOnClickListener {
                answers[index] = i
                showQuestion()
            }
            content.addView(card)
        }

        backButton.visibility = if (index > 0) View.VISIBLE else View.INVISIBLE
        nextButton.text = if (index == q.questions.size - 1) "Submit" else "Next"
    }

    private fun confirmSubmit() {
        val unanswered = answers.count { it == -1 }
        val message = if (unanswered > 0) "You left $unanswered question(s) unanswered. Submit anyway?"
        else "Submit your answers? You can't change them afterwards."

        AlertDialog.Builder(this)
            .setTitle("Submit quiz?")
            .setMessage(message)
            .setPositiveButton("Submit") { _, _ -> submit() }
            .setNegativeButton("Keep going", null)
            .show()
    }

    private fun submit() {
        val q = quiz ?: return
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return

        val score = q.questions.indices.count { answers[it] == q.questions[it].correct }
        val now = System.currentTimeMillis()
        nextButton.isEnabled = false

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_QUIZZES).document(q.quizId)
            .collection("attempts").document(uid)
            .set(
                mapOf(
                    "studentUid" to uid,
                    "studentName" to studentName,
                    "classId" to q.classId,
                    "score" to score,
                    "total" to q.questions.size,
                    "answers" to answers.toList(),
                    "timestamp" to now
                )
            )
            .addOnSuccessListener {
                taking = false
                showReview(q, QuizAttempt(uid, studentName, score, q.questions.size, answers.toList(), now))
            }
            .addOnFailureListener { e ->
                nextButton.isEnabled = true
                Toast.makeText(this, "Could not submit: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // ---------------- Result and review ----------------

    private fun showReview(q: Quiz, attempt: QuizAttempt) {
        taking = false
        bottomBar.visibility = View.GONE
        progressText.text = "Result"
        content.removeAllViews()

        val pct = attempt.score * 100 / maxOf(1, attempt.total)

        val banner = LinearLayout(this)
        banner.orientation = LinearLayout.VERTICAL
        banner.setPadding(dp(16), dp(16), dp(16), dp(16))
        val bannerBg = GradientDrawable()
        bannerBg.cornerRadius = dp(14).toFloat()
        bannerBg.setColor(Color.parseColor(if (pct >= 60) "#E8F5E9" else "#FFF3E0"))
        banner.background = bannerBg
        val bannerParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        bannerParams.setMargins(0, 0, 0, dp(14))
        banner.layoutParams = bannerParams

        val big = TextView(this)
        big.text = "${attempt.score} / ${attempt.total}   ($pct%)"
        big.textSize = 26f
        big.setTypeface(null, Typeface.BOLD)
        big.setTextColor(if (pct >= 60) green else Color.parseColor("#EF6C00"))

        val message = TextView(this)
        message.text = when {
            pct >= 80 -> "Excellent work! 🎉"
            pct >= 60 -> "Good job! 👍"
            pct >= 40 -> "Good effort. A little more practice will help."
            else -> "Keep practising. You'll get there."
        }
        message.textSize = 14f
        message.setTextColor(Color.parseColor("#37474F"))

        banner.addView(big)
        banner.addView(message)
        content.addView(banner)

        q.questions.forEachIndexed { qi, question ->
            val chosen = attempt.answers.getOrNull(qi) ?: -1

            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.admin_card_bg)
            card.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(10))
            card.layoutParams = params

            val text = TextView(this)
            text.text = "${qi + 1}.  ${question.text}"
            text.textSize = 15f
            text.setTypeface(null, Typeface.BOLD)
            text.setTextColor(Color.parseColor("#0D2B4E"))
            card.addView(text)

            question.options.forEachIndexed { i, option ->
                val line = TextView(this)
                val isCorrect = i == question.correct
                val isChosen = i == chosen
                line.text = when {
                    isCorrect -> "✓  $option"
                    isChosen -> "✗  $option"
                    else -> "○  $option"
                }
                line.textSize = 14f
                line.setPadding(0, dp(5), 0, dp(1))
                line.setTextColor(
                    when {
                        isCorrect -> green
                        isChosen -> red
                        else -> Color.parseColor("#607D8B")
                    }
                )
                if (isCorrect || isChosen) line.setTypeface(null, Typeface.BOLD)
                card.addView(line)
            }

            if (chosen == -1) {
                val skipped = TextView(this)
                skipped.text = "Not answered"
                skipped.textSize = 12f
                skipped.setTextColor(Color.parseColor("#EF6C00"))
                skipped.setPadding(0, dp(6), 0, 0)
                card.addView(skipped)
            }
            content.addView(card)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_QUIZ_ID = "extra_quiz_id"
    }
}