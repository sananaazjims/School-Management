package com.example.schoolmgmt.teacher

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Notice
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.NoticeAdapter
import com.example.schoolmgmt.util.LastSeenStore

class ViewNoticesActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_notices)

        LastSeenStore.markSeen(this, "notices")
        recyclerView = findViewById(R.id.noticesRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        loadNotices()
    }

    private fun loadNotices() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_NOTICES)
            .whereIn("audience", listOf("teacher", "all"))
            .get()
            .addOnSuccessListener { snapshot ->
                val notices = snapshot.documents.mapNotNull { it.toObject(Notice::class.java) }
                    .sortedByDescending { it.timestamp }
                recyclerView.adapter = NoticeAdapter(notices)
            }
    }
}