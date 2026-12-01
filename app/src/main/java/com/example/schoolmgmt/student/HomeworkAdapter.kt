package com.example.schoolmgmt.student

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Homework

class HomeworkAdapter(
    private val items: List<Homework>
) : RecyclerView.Adapter<HomeworkAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val titleText: TextView = view.findViewById(R.id.hwTitleText)
        val subjectText: TextView = view.findViewById(R.id.hwSubjectText)
        val descriptionText: TextView = view.findViewById(R.id.hwDescriptionText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_homework, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val hw = items[position]
        holder.titleText.text = hw.title
        holder.subjectText.text = hw.subject
        holder.descriptionText.text = hw.description
    }

    override fun getItemCount(): Int = items.size
}