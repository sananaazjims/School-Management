package com.example.schoolmgmt.util

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.schoolmgmt.model.LeaveRequest
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

object NotificationHelper {

    private const val CHANNEL_ID = "leave_request_channel"

    fun requestPermissionIfNeeded(activity: Activity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Leave Requests", NotificationManager.IMPORTANCE_HIGH)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun showSystemNotification(context: Context, title: String, message: String, id: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /**
     * Live count of leave requests still waiting for a decision.
     * classId == null  -> admin (all pending requests)
     * classId = "5A"   -> class teacher (pending student requests of that class)
     * Also shows an Android pop-up when a new request arrives while the app is open.
     * Call .remove() on the result in onDestroy.
     */
    fun listenForPendingLeaveRequests(
        context: Context,
        classId: String?,
        onCount: (Int) -> Unit
    ): ListenerRegistration {
        var query: Query = FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
            .whereEqualTo("status", "pending")
        if (classId != null) {
            query = query.whereEqualTo("requesterRole", "student").whereEqualTo("classId", classId)
        }

        var firstSnapshot = true
        return query.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) return@addSnapshotListener

            val count = snapshot.size()
            onCount(count)

            if (firstSnapshot) {
                firstSnapshot = false
                if (count > 0) {
                    showSystemNotification(context, "Leave Requests", "You have $count pending leave request(s)", 1)
                }
            } else {
                for (change in snapshot.documentChanges) {
                    if (change.type == DocumentChange.Type.ADDED) {
                        val r = change.document.toObject(LeaveRequest::class.java)
                        val who = if (r.requesterRole == "student" && r.classId.isNotEmpty())
                            "${r.requesterName} (Class ${r.classId})" else r.requesterName
                        showSystemNotification(
                            context,
                            "Leave Request",
                            "$who sent a leave request (${r.startDate} to ${r.endDate})",
                            change.document.id.hashCode()
                        )
                    }
                }
            }
        }
    }
}