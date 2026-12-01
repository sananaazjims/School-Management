package com.example.schoolmgmt.util

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Notice

class NoticeAdapter(
    private val notices: List<Notice>
) : RecyclerView.Adapter<NoticeAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val titleText: TextView = view.findViewById(R.id.noticeTitleText)
        val messageText: TextView = view.findViewById(R.id.noticeMessageText)
        val metaText: TextView = view.findViewById(R.id.noticeMetaText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notice, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val notice = notices[position]
        holder.titleText.text = notice.title
        holder.messageText.text = notice.message
        holder.metaText.text = "Posted by ${notice.postedBy}"
    }

    override fun getItemCount(): Int = notices.size
}