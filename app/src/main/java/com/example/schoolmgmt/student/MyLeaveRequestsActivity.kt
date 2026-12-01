package com.example.schoolmgmt.student

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.LeaveRequest
import com.example.schoolmgmt.util.FirebaseHelper

class MyLeaveRequestsActivity : AppCompatActivity() {

    private lateinit var startDateField: EditText
    private lateinit var endDateField: EditText
    private lateinit var reasonField: EditText
    private lateinit var submitButton: Button
    private lateinit var requestsContainer: LinearLayout
    private var editingRequestId: String? = null

    private var studentName: String = "Student"
    private var studentClassId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_leave_requests)

        startDateField = findViewById(R.id.startDateField)
        endDateField = findViewById(R.id.endDateField)
        reasonField = findViewById(R.id.reasonField)
        submitButton = findViewById(R.id.submitButton)
        requestsContainer = findViewById(R.id.requestsContainer)

        submitButton.setOnClickListener { submitRequest() }
        loadProfileThenRequests()
    }

    private fun loadProfileThenRequests() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                studentName = doc.getString("name") ?: "Student"
                studentClassId = doc.getString("classId") ?: ""
                loadRequests()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
                loadRequests()
            }
    }

    private fun submitRequest() {
        val start = startDateField.text.toString().trim()
        val end = endDateField.text.toString().trim()
        val reason = reasonField.text.toString().trim()

        if (start.isEmpty() || end.isEmpty() || reason.isEmpty()) {
            Toast.makeText(this, "Fill start date, end date, and reason", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = FirebaseHelper.studentUid ?: return

        submitButton.isEnabled = false
        val requestId = editingRequestId
            ?: FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS).document().id

        val request = LeaveRequest(
            requestId = requestId,
            requesterUid = uid,
            requesterName = studentName,
            requesterRole = "student",
            classId = studentClassId,
            extraInfo = "",
            reason = reason,
            startDate = start,
            endDate = end,
            status = "pending"
        )

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
            .document(requestId)
            .set(request)
            .addOnSuccessListener {
                submitButton.isEnabled = true
                submitButton.text = "Submit Request"
                editingRequestId = null
                startDateField.text.clear()
                endDateField.text.clear()
                reasonField.text.clear()
                Toast.makeText(this, "Leave request saved", Toast.LENGTH_SHORT).show()
                loadRequests()
            }
            .addOnFailureListener { e ->
                submitButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadRequests() {
        val uid = FirebaseHelper.studentUid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
            .whereEqualTo("requesterUid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val requests = snapshot.documents.mapNotNull { it.toObject(LeaveRequest::class.java) }
                    .sortedByDescending { it.timestamp }
                renderRequests(requests)
            }
    }

    private fun renderRequests(requests: List<LeaveRequest>) {
        requestsContainer.removeAllViews()
        if (requests.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No leave requests yet"
            requestsContainer.addView(tv)
            return
        }

        for (req in requests) {
            val wrapper = LinearLayout(this)
            wrapper.orientation = LinearLayout.VERTICAL
            wrapper.setPadding(0, 16, 0, 16)

            val infoText = TextView(this)
            infoText.text = "${req.startDate} to ${req.endDate}\n${req.reason}\nStatus: ${req.status.uppercase()}"
            infoText.textSize = 14f
            wrapper.addView(infoText)

            if (req.status == "pending") {
                val buttonsRow = LinearLayout(this)
                buttonsRow.orientation = LinearLayout.HORIZONTAL

                val editButton = Button(this)
                editButton.text = "Edit"
                editButton.setOnClickListener {
                    editingRequestId = req.requestId
                    startDateField.setText(req.startDate)
                    endDateField.setText(req.endDate)
                    reasonField.setText(req.reason)
                    submitButton.text = "Update Request"
                }

                val deleteButton = Button(this)
                deleteButton.text = "Delete"
                deleteButton.setOnClickListener { confirmDelete(req.requestId) }

                buttonsRow.addView(editButton)
                buttonsRow.addView(deleteButton)
                wrapper.addView(buttonsRow)
            }

            requestsContainer.addView(wrapper)
        }
    }

    private fun confirmDelete(requestId: String) {
        AlertDialog.Builder(this)
            .setTitle("Delete request?")
            .setMessage("This cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                FirebaseHelper.firestore.collection(FirebaseHelper.COL_LEAVE_REQUESTS)
                    .document(requestId)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show()
                        loadRequests()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}