package com.example.schoolmgmt.util

import android.app.Activity
import android.content.Intent
import com.example.schoolmgmt.auth.LoginActivity

object SessionHelper {
    fun logout(activity: Activity) {
        ActiveStudent.clear()
        FirebaseHelper.auth.signOut()
        val intent = Intent(activity, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        activity.startActivity(intent)
    }
}