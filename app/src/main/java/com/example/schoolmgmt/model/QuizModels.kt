package com.example.schoolmgmt.model

import com.google.firebase.firestore.DocumentSnapshot

data class QuizQuestion(val text: String, val options: List<String>, val correct: Int)

data class Quiz(
    val quizId: String,
    val classId: String,
    val subject: String,
    val title: String,
    val teacherName: String,
    val teacherUid: String,
    val timestamp: Long,
    val questions: List<QuizQuestion>
)

data class QuizAttempt(
    val studentUid: String,
    val studentName: String,
    val score: Int,
    val total: Int,
    val answers: List<Int>,
    val timestamp: Long
)

object QuizParser {
    fun quiz(doc: DocumentSnapshot): Quiz? {
        if (!doc.exists()) return null
        val raw = doc.get("questions") as? List<*> ?: return null
        val questions = raw.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val text = map["text"] as? String ?: return@mapNotNull null
            val options = (map["options"] as? List<*>)?.filterIsInstance<String>() ?: return@mapNotNull null
            val correct = (map["correct"] as? Number)?.toInt() ?: return@mapNotNull null
            QuizQuestion(text, options, correct)
        }
        if (questions.isEmpty()) return null
        return Quiz(
            quizId = doc.id,
            classId = doc.getString("classId") ?: "",
            subject = doc.getString("subject") ?: "",
            title = doc.getString("title") ?: "Quiz",
            teacherName = doc.getString("teacherName") ?: "",
            teacherUid = doc.getString("teacherUid") ?: "",
            timestamp = doc.getLong("timestamp") ?: 0L,
            questions = questions
        )
    }

    fun attempt(doc: DocumentSnapshot): QuizAttempt? {
        if (!doc.exists()) return null
        val answers = (doc.get("answers") as? List<*>)?.map { (it as? Number)?.toInt() ?: -1 } ?: emptyList()
        return QuizAttempt(
            studentUid = doc.getString("studentUid") ?: doc.id,
            studentName = doc.getString("studentName") ?: "Student",
            score = (doc.getLong("score") ?: 0L).toInt(),
            total = (doc.getLong("total") ?: 0L).toInt(),
            answers = answers,
            timestamp = doc.getLong("timestamp") ?: 0L
        )
    }
}