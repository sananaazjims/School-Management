package com.example.schoolmgmt.teacher

import android.content.Intent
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
import com.example.schoolmgmt.model.Quiz
import com.example.schoolmgmt.model.QuizParser
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.android.gms.tasks.Tasks
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TeacherQuizzesActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_quizzes)

        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(16) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        container = findViewById(R.id.quizzesContainer)
        findViewById<Button>(R.id.createButton).setOnClickListener {
            startActivity(Intent(this, CreateQuizActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        val db = FirebaseHelper.firestore
        db.collection(FirebaseHelper.COL_QUIZZES).whereEqualTo("teacherUid", uid).get()
            .addOnSuccessListener { snapshot ->
                val quizzes = snapshot.documents.mapNotNull { QuizParser.quiz(it) }
                    .sortedByDescending { it.timestamp }
                if (quizzes.isEmpty()) {
                    render(quizzes, emptyMap())
                    return@addOnSuccessListener
                }

                val tasks = quizzes.map {
                    db.collection(FirebaseHelper.COL_QUIZZES).document(it.quizId).collection("attempts").get()
                }
                Tasks.whenAllComplete(tasks).addOnSuccessListener {
                    val counts = quizzes.mapIndexed { i, q ->
                        q.quizId to (if (tasks[i].isSuccessful) tasks[i].result.size() else 0)
                    }.toMap()
                    render(quizzes, counts)
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render(quizzes: List<Quiz>, counts: Map<String, Int>) {
        container.removeAllViews()
        if (quizzes.isEmpty()) {
            val tv = TextView(this)
            tv.text = "You haven't created any quizzes yet"
            tv.setTextColor(Color.parseColor("#6B7F7A"))
            container.addView(tv)
            return
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        for (q in quizzes) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundResource(R.drawable.t_card_bg)
            card.elevation = dp(1).toFloat()
            card.setPadding(dp(14), dp(12), dp(14), dp(12))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dp(10))
            card.layoutParams = params

            val title = TextView(this)
            title.text = q.title
            title.textSize = 15f
            title.setTypeface(null, Typeface.BOLD)
            title.setTextColor(Color.parseColor("#004D40"))

            val meta = TextView(this)
            meta.text = "Class ${q.classId} — ${q.subject}  ·  ${q.questions.size} questions  ·  ${dateFormat.format(Date(q.timestamp))}"
            meta.textSize = 12f
            meta.setTextColor(Color.parseColor("#6B7F7A"))

            val attempts = TextView(this)
            attempts.text = "${counts[q.quizId] ?: 0} student(s) attempted"
            attempts.textSize = 12f
            attempts.setTextColor(Color.parseColor("#00796B"))

            card.addView(title)
            card.addView(meta)
            card.addView(attempts)

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val results = Button(this)
            results.text = "Results"
            results.setOnClickListener {
                startActivity(Intent(this, QuizResultsActivity::class.java).putExtra(QuizResultsActivity.EXTRA_QUIZ_ID, q.quizId))
            }
            val delete = Button(this)
            delete.text = "Delete"
            delete.setOnClickListener { confirmDelete(q) }
            row.addView(results)
            row.addView(delete)
            card.addView(row)

            container.addView(card)
        }
    }

    private fun confirmDelete(q: Quiz) {
        AlertDialog.Builder(this)
            .setTitle("Delete \"${q.title}\"?")
            .setMessage("The quiz and all student results will be removed. This can't be undone.")
            .setPositiveButton("Delete") { _, _ -> deleteQuiz(q) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteQuiz(q: Quiz) {
        val db = FirebaseHelper.firestore
        val quizRef = db.collection(FirebaseHelper.COL_QUIZZES).document(q.quizId)
        quizRef.collection("attempts").get()
            .addOnSuccessListener { attempts ->
                val batch = db.batch()
                for (doc in attempts.documents) batch.delete(doc.reference)
                batch.delete(quizRef)
                batch.commit()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Quiz deleted", Toast.LENGTH_SHORT).show()
                        load()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}