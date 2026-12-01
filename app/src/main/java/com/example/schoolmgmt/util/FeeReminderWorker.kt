package com.example.schoolmgmt.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.TimeUnit

class FeeReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        return try {
            val user = FirebaseAuth.getInstance().currentUser ?: return Result.success()
            val db = FirebaseFirestore.getInstance()
            val profile = Tasks.await(db.collection("users").document(user.uid).get())

            val role = profile.getString("role")
            val studentIds: List<String> = when (role) {
                "student" -> listOf(user.uid)
                "parent" -> (profile.get("childUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                else -> emptyList()
            }

            studentIds.forEachIndexed { index, studentId ->
                val message = reminderFor(db, studentId, role == "parent")
                if (message != null) {
                    NotificationHelper.showSystemNotification(applicationContext, "Fee Reminder", message, 7001 + index)
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun reminderFor(db: FirebaseFirestore, studentId: String, forParent: Boolean): String? {
        val student = Tasks.await(db.collection("users").document(studentId).get())
        val classId = student.getString("classId") ?: ""
        if (classId.isEmpty()) return null

        val structure = Tasks.await(db.collection("feeStructures").document(classId).get())
        if (!structure.exists()) return null
        val total = structure.getDouble("totalFee") ?: 0.0
        val dueDate = structure.getString("dueDate") ?: ""
        val days = DateUtil.daysUntil(dueDate) ?: return null
        if (days > 3) return null

        val payments = Tasks.await(db.collection("feePayments").document(studentId).collection("records").get())
        val balance = total - payments.documents.sumOf { it.getDouble("amount") ?: 0.0 }
        if (balance <= 0) return null

        val amount = PdfBuilders.money(balance)
        val who = if (forParent) (student.getString("name") ?: "Your child") + ": " else ""
        return who + when {
            days < 0 -> "$amount is overdue (last date was ${DateUtil.pretty(dueDate)})."
            days == 0 -> "$amount is due today."
            else -> "$amount is due in $days day(s), by ${DateUtil.pretty(dueDate)}."
        }
    }
}

object FeeReminderScheduler {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<FeeReminderWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "fee_reminder", ExistingPeriodicWorkPolicy.KEEP, request
        )
    }
}