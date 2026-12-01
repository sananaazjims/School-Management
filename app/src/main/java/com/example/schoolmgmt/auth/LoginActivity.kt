package com.example.schoolmgmt.auth
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.admin.AdminDashboardActivity
import com.example.schoolmgmt.student.StudentDashboardActivity
import com.example.schoolmgmt.teacher.TeacherDashboardActivity
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.ActiveStudent

class LoginActivity : AppCompatActivity() {

    private lateinit var emailField: EditText
    private lateinit var passwordField: EditText
    private lateinit var loginButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        emailField = findViewById(R.id.emailField)
        passwordField = findViewById(R.id.passwordField)
        loginButton = findViewById(R.id.loginButton)
        findViewById<TextView>(R.id.forgotPasswordText).setOnClickListener { sendResetEmail() }

        loginButton.setOnClickListener { attemptLogin() }
    }
    private fun sendResetEmail() {
        val email = emailField.text.toString().trim()
        if (email.isEmpty()) {
            Toast.makeText(this, "Type your email in the email box first", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Reset password")
            .setMessage("Send a password reset link to $email?")
            .setPositiveButton("Send") { _, _ ->
                FirebaseHelper.auth.sendPasswordResetEmail(email)
                    .addOnSuccessListener {
                        Toast.makeText(this, "If this email has an account, a reset link was sent. Check your inbox and spam folder.", Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Could not send: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun attemptLogin() {
        val email = emailField.text.toString().trim()
        val password = passwordField.text.toString().trim()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Enter email and password", Toast.LENGTH_SHORT).show()
            return
        }

        loginButton.isEnabled = false

        FirebaseHelper.auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid ?: return@addOnSuccessListener
                fetchRoleAndRoute(uid)
            }
            .addOnFailureListener { e ->
                loginButton.isEnabled = true
                Toast.makeText(this, "Login failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun fetchRoleAndRoute(uid: String) {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS)
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                loginButton.isEnabled = true
                ActiveStudent.clear()
                val role = doc.getString("role")
                val intent = when (role) {
                    "admin" -> Intent(this, AdminDashboardActivity::class.java)
                    "teacher" -> Intent(this, TeacherDashboardActivity::class.java)
                    "student" -> {
                        ActiveStudent.startForStudent()
                        Intent(this, StudentDashboardActivity::class.java)
                    }
                    "parent" -> {
                        val children = (doc.get("childUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                        if (children.isEmpty()) {
                            Toast.makeText(this, "No child is linked to this account yet. Please contact the school.", Toast.LENGTH_LONG).show()
                            FirebaseHelper.auth.signOut()
                            return@addOnSuccessListener
                        }
                        ActiveStudent.startForParent(children)
                        Intent(this, StudentDashboardActivity::class.java)
                    }
                    else -> {
                        Toast.makeText(this, "No role assigned to this account", Toast.LENGTH_LONG).show()
                        return@addOnSuccessListener
                    }
                }
                startActivity(intent)
                finish()
            }
            .addOnFailureListener { e ->
                loginButton.isEnabled = true
                Toast.makeText(this, "Could not load user profile: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}