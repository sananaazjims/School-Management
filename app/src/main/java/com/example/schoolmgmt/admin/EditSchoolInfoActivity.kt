package com.example.schoolmgmt.admin

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.util.FirebaseHelper
import com.google.firebase.firestore.SetOptions

class EditSchoolInfoActivity : AppCompatActivity() {

    private lateinit var nameField: EditText
    private lateinit var taglineField: EditText
    private lateinit var aboutField: EditText
    private lateinit var websiteField: EditText
    private lateinit var facebookField: EditText
    private lateinit var instagramField: EditText
    private lateinit var youtubeField: EditText
    private lateinit var saveButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_school_info)

        nameField = findViewById(R.id.nameField)
        taglineField = findViewById(R.id.taglineField)
        aboutField = findViewById(R.id.aboutField)
        websiteField = findViewById(R.id.websiteField)
        facebookField = findViewById(R.id.facebookField)
        instagramField = findViewById(R.id.instagramField)
        youtubeField = findViewById(R.id.youtubeField)
        saveButton = findViewById(R.id.saveButton)

        saveButton.setOnClickListener { save() }
        load()
    }

    private fun load() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SCHOOL)
            .document("info")
            .get()
            .addOnSuccessListener { doc ->
                nameField.setText(doc.getString("name") ?: "")
                taglineField.setText(doc.getString("tagline") ?: "")
                aboutField.setText(doc.getString("about") ?: "")
                websiteField.setText(doc.getString("website") ?: "")
                facebookField.setText(doc.getString("facebook") ?: "")
                instagramField.setText(doc.getString("instagram") ?: "")
                youtubeField.setText(doc.getString("youtube") ?: "")
            }
    }

    private fun save() {
        val name = nameField.text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Enter the school name", Toast.LENGTH_SHORT).show()
            return
        }

        val data = mapOf(
            "name" to name,
            "tagline" to taglineField.text.toString().trim(),
            "about" to aboutField.text.toString().trim(),
            "website" to websiteField.text.toString().trim(),
            "facebook" to facebookField.text.toString().trim(),
            "instagram" to instagramField.text.toString().trim(),
            "youtube" to youtubeField.text.toString().trim(),
            "updatedAt" to System.currentTimeMillis()
        )

        saveButton.isEnabled = false
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_SCHOOL)
            .document("info")
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                Toast.makeText(this, "School info saved", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}