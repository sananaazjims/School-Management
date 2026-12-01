package com.example.schoolmgmt

import android.app.Application
import android.content.Context

class SchoolApp : Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
    }

    companion object {
        lateinit var appContext: Context
    }
}