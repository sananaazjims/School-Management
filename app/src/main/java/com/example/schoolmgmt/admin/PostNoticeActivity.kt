package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Notice
import com.example.schoolmgmt.util.FirebaseHelper

class PostNoticeActivity : AppCompatActivity() {

    private lateinit var titleField: EditText
    private lateinit var messageField: EditText
    private lateinit var audienceGroup: RadioGroup
    private lateinit var postButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_post_notice)

        titleField = findViewById(R.id.titleField)
        messageField = findViewById(R.id.messageField)
        audienceGroup = findViewById(R.id.audienceGroup)
        postButton = findViewById(R.id.postButton)

        postButton.setOnClickListener { postNotice() }
    }

    private fun postNotice() {
        val title = titleField.text.toString().trim()
        val message = messageField.text.toString().trim()

        if (title.isEmpty() || message.isEmpty()) {
            Toast.makeText(this, "Enter both a title and a message", Toast.LENGTH_SHORT).show()
            return
        }

        val audience = when (audienceGroup.checkedRadioButtonId) {
            R.id.audienceStudent -> "student"
            R.id.audienceTeacher -> "teacher"
            else -> "all"
        }

        postButton.isEnabled = false

        val currentAdminEmail = FirebaseHelper.auth.currentUser?.email ?: "admin"
        val noticeRef = FirebaseHelper.firestore.collection(FirebaseHelper.COL_NOTICES).document()

        val notice = Notice(
            noticeId = noticeRef.id,
            title = title,
            message = message,
            postedBy = currentAdminEmail,
            audience = audience,
            timestamp = System.currentTimeMillis()
        )

        noticeRef.set(notice)
            .addOnSuccessListener {
                postButton.isEnabled = true
                Toast.makeText(this, "Notice posted to $audience", Toast.LENGTH_SHORT).show()
                titleField.text.clear()
                messageField.text.clear()
            }
            .addOnFailureListener { e ->
                postButton.isEnabled = true
                Toast.makeText(this, "Failed to post: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}