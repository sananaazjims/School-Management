package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.SessionHelper

class AdminProfileActivity : AppCompatActivity() {

    private lateinit var nameField: EditText
    private lateinit var phoneField: EditText
    private lateinit var saveButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_profile)

        nameField = findViewById(R.id.nameField)
        phoneField = findViewById(R.id.phoneField)
        saveButton = findViewById(R.id.saveButton)

        saveButton.setOnClickListener { saveProfile() }
        findViewById<Button>(R.id.logoutButton).setOnClickListener { SessionHelper.logout(this) }

        loadProfile()
    }

    private fun loadProfile() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                findViewById<TextView>(R.id.emailText).text = "Email: ${doc.getString("email") ?: ""}"
                nameField.setText(doc.getString("name") ?: "")
                phoneField.setText(doc.getString("phone") ?: "")
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun saveProfile() {
        val uid = FirebaseHelper.auth.currentUser?.uid ?: return
        val name = nameField.text.toString().trim()
        val phone = phoneField.text.toString().trim()

        if (name.isEmpty()) {
            Toast.makeText(this, "Name can't be empty", Toast.LENGTH_SHORT).show()
            return
        }

        saveButton.isEnabled = false
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .update(mapOf("name" to name, "phone" to phone))
            .addOnSuccessListener {
                saveButton.isEnabled = true
                Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}