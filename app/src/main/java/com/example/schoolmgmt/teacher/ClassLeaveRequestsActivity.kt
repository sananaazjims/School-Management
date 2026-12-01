package com.example.schoolmgmt.teacher

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.LeaveRequest
import com.example.schoolmgmt.util.FirebaseHelper

class ClassLeaveRequestsActivity : AppCompatActivity() {

    private lateinit var requestsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_class_leave_requests)

        requestsContainer = findViewById(R.id.requestsContainer)
        loadRequests()
    }

    private fun loadRequests() {
        val teacherUid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(teacherUid)
            .get()
            .addOnSuccessListener { doc ->
                val isClassTeacher = doc.getBoolean("classTeacher") ?: false
                val classId = doc.getString("classId") ?: ""
                if (!isClassTeacher || classId.isEmpty()) {
                    Toast.makeText(this, "Only the class teacher can view these", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
                    .whereEqualTo("requesterRole", "student")
                    .whereEqualTo("classId", classId)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val requests = snapshot.documents.mapNotNull { it.toObject(LeaveRequest::class.java) }
                            .sortedByDescending { it.timestamp }
                        render(requests)
                    }
            }
    }

    private fun render(requests: List<LeaveRequest>) {
        requestsContainer.removeAllViews()
        if (requests.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No leave requests from your class"
            requestsContainer.addView(tv)
            return
        }

        for (req in requests) {
            val wrapper = LinearLayout(this)
            wrapper.orientation = LinearLayout.VERTICAL
            wrapper.setPadding(0, 16, 0, 16)

            val infoText = TextView(this)
            infoText.text = "${req.requesterName}\n${req.startDate} to ${req.endDate}\n${req.reason}\nStatus: ${req.status.uppercase()}"
            infoText.textSize = 14f
            wrapper.addView(infoText)

            if (req.status == "pending") {
                val buttonsRow = LinearLayout(this)
                buttonsRow.orientation = LinearLayout.HORIZONTAL

                val approveButton = Button(this)
                approveButton.text = "Approve"
                approveButton.setOnClickListener { updateStatus(req.requestId, "approved") }

                val rejectButton = Button(this)
                rejectButton.text = "Reject"
                rejectButton.setOnClickListener { updateStatus(req.requestId, "rejected") }

                buttonsRow.addView(approveButton)
                buttonsRow.addView(rejectButton)
                wrapper.addView(buttonsRow)
            }

            requestsContainer.addView(wrapper)
        }
    }

    private fun updateStatus(requestId: String, status: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
            .document(requestId)
            .update("status", status)
            .addOnSuccessListener {
                Toast.makeText(this, "Request $status", Toast.LENGTH_SHORT).show()
                loadRequests()
            }
    }
}