package com.example.schoolmgmt.teacher

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper

class CreateQuizActivity : AppCompatActivity() {

    private class QuestionRow(
        val root: View,
        val label: TextView,
        val question: EditText,
        val options: List<EditText>,
        val radios: List<RadioButton>
    )

    private lateinit var classSpinner: Spinner
    private lateinit var titleField: EditText
    private lateinit var questionsContainer: LinearLayout
    private lateinit var publishButton: Button

    private val rows = mutableListOf<QuestionRow>()
    private val options = mutableListOf<Pair<String, String>>()   // (classId, subject)
    private var teacherName = "Teacher"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_quiz)

        val root = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(16) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        classSpinner = findViewById(R.id.classSpinner)
        titleField = findViewById(R.id.titleField)
        questionsContainer = findViewById(R.id.questionsContainer)
        publishButton = findViewById(R.id.publishButton)

        findViewById<Button>(R.id.addQuestionButton).setOnClickListener { addQuestion() }
        publishButton.setOnClickListener { publish() }

        addQuestion()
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
                    if (c to s !in options) options.add(c to s)
                }

                if (options.isEmpty()) {
                    Toast.makeText(this, "You have no class assigned yet", Toast.LENGTH_LONG).show()
                    publishButton.isEnabled = false
                } else {
                    val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options.map { "${it.first} — ${it.second}" })
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    classSpinner.adapter = adapter
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun addQuestion() {
        if (rows.size >= MAX_QUESTIONS) {
            Toast.makeText(this, "A quiz can have up to $MAX_QUESTIONS questions", Toast.LENGTH_SHORT).show()
            return
        }

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setBackgroundResource(R.drawable.t_card_bg)
        card.elevation = dp(1).toFloat()
        card.setPadding(dp(14), dp(12), dp(14), dp(12))
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.setMargins(0, 0, 0, dp(10))
        card.layoutParams = params

        val headerRow = LinearLayout(this)
        headerRow.orientation = LinearLayout.HORIZONTAL
        headerRow.gravity = Gravity.CENTER_VERTICAL

        val label = TextView(this)
        label.textSize = 14f
        label.setTypeface(null, Typeface.BOLD)
        label.setTextColor(Color.parseColor("#004D40"))
        label.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val remove = TextView(this)
        remove.text = "Remove"
        remove.textSize = 12f
        remove.setTextColor(Color.parseColor("#C62828"))
        remove.setPadding(dp(8), dp(4), dp(4), dp(4))

        headerRow.addView(label)
        headerRow.addView(remove)
        card.addView(headerRow)

        val question = EditText(this)
        question.hint = "Type the question"
        question.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        card.addView(question)

        val optionFields = mutableListOf<EditText>()
        val radios = mutableListOf<RadioButton>()
        for (i in 0 until 4) {
            val line = LinearLayout(this)
            line.orientation = LinearLayout.HORIZONTAL
            line.gravity = Gravity.CENTER_VERTICAL

            val radio = RadioButton(this)
            radio.setOnClickListener { radios.forEachIndexed { j, r -> r.isChecked = (j == i) } }

            val field = EditText(this)
            field.hint = "Option ${'A' + i}"
            field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            field.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            radios.add(radio)
            optionFields.add(field)
            line.addView(radio)
            line.addView(field)
            card.addView(line)
        }

        val row = QuestionRow(card, label, question, optionFields, radios)
        remove.setOnClickListener {
            if (rows.size == 1) {
                Toast.makeText(this, "A quiz needs at least one question", Toast.LENGTH_SHORT).show()
            } else {
                questionsContainer.removeView(card)
                rows.remove(row)
                renumber()
            }
        }

        rows.add(row)
        questionsContainer.addView(card)
        renumber()
    }

    private fun renumber() {
        rows.forEachIndexed { i, r -> r.label.text = "Question ${i + 1}" }
    }

    private fun publish() {
        val position = classSpinner.selectedItemPosition
        if (position < 0 || position >= options.size) return
        val (classId, subject) = options[position]

        val title = titleField.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, "Enter a quiz title", Toast.LENGTH_SHORT).show()
            return
        }

        val questions = mutableListOf<Map<String, Any>>()
        for ((n, row) in rows.withIndex()) {
            val text = row.question.text.toString().trim()
            val raw = row.options.map { it.text.toString().trim() }
            val selected = row.radios.indexOfFirst { it.isChecked }

            if (text.isEmpty()) {
                Toast.makeText(this, "Question ${n + 1}: type the question", Toast.LENGTH_LONG).show()
                return
            }
            val filled = raw.withIndex().filter { it.value.isNotEmpty() }
            if (filled.size < 2) {
                Toast.makeText(this, "Question ${n + 1}: add at least 2 options", Toast.LENGTH_LONG).show()
                return
            }
            if (selected < 0 || raw[selected].isEmpty()) {
                Toast.makeText(this, "Question ${n + 1}: tap the circle next to the correct answer", Toast.LENGTH_LONG).show()
                return
            }

            questions.add(
                mapOf(
                    "text" to text,
                    "options" to filled.map { it.value },
                    "correct" to filled.indexOfFirst { it.index == selected }
                )
            )
        }

        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        publishButton.isEnabled = false

        val ref = FirebaseHelper.firestore.collection(FirebaseHelper.COL_QUIZZES).document()
        ref.set(
            mapOf(
                "quizId" to ref.id,
                "classId" to classId,
                "subject" to subject,
                "title" to title,
                "teacherUid" to uid,
                "teacherName" to teacherName,
                "questions" to questions,
                "timestamp" to System.currentTimeMillis()
            )
        )
            .addOnSuccessListener {
                Toast.makeText(this, "Quiz published to class $classId", Toast.LENGTH_LONG).show()
                finish()
            }
            .addOnFailureListener { e ->
                publishButton.isEnabled = true
                Toast.makeText(this, "Could not publish: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val MAX_QUESTIONS = 20
    }
}