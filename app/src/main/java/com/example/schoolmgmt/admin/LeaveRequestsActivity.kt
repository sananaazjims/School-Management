package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.LeaveRequest
import com.example.schoolmgmt.util.FirebaseHelper

class LeaveRequestsActivity : AppCompatActivity() {

    private lateinit var tabGroup: RadioGroup
    private lateinit var requestsContainer: LinearLayout
    private val allRequests = mutableListOf<LeaveRequest>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_review_leave_requests)

        tabGroup = findViewById(R.id.tabGroup)
        requestsContainer = findViewById(R.id.requestsContainer)
        tabGroup.setOnCheckedChangeListener { _, _ -> render() }

        loadRequests()
    }

    private fun loadRequests() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
            .get()
            .addOnSuccessListener { snapshot ->
                allRequests.clear()
                allRequests.addAll(snapshot.documents.mapNotNull { it.toObject(LeaveRequest::class.java) })
                render()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun render() {
        requestsContainer.removeAllViews()
        val showingTeachers = tabGroup.checkedRadioButtonId == R.id.teacherTab
        val filtered = allRequests.filter { it.requesterRole == if (showingTeachers) "teacher" else "student" }
            .sortedByDescending { it.timestamp }

        if (filtered.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No requests"
            requestsContainer.addView(tv)
            return
        }

        for (req in filtered) addRequestRow(req)
    }

    private fun addRequestRow(req: LeaveRequest) {
        val wrapper = LinearLayout(this)
        wrapper.orientation = LinearLayout.VERTICAL
        wrapper.setPadding(0, 16, 0, 16)

        val subtitle = if (req.requesterRole == "teacher") {
            req.extraInfo.ifEmpty { "No class/subject assigned" }
        } else {
            if (req.classId.isNotEmpty()) "Class ${req.classId}" else ""
        }

        val infoText = TextView(this)
        infoText.text = "${req.requesterName}\n$subtitle\n${req.startDate} to ${req.endDate}\n${req.reason}\nStatus: ${req.status.uppercase()}"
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

    private fun updateStatus(requestId: String, status: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
            .document(requestId)
            .update("status", status)
            .addOnSuccessListener {
                Toast.makeText(this, "Request $status", Toast.LENGTH_SHORT).show()
                loadRequests()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}