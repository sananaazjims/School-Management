package com.example.schoolmgmt.student

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.Mark

class MarksAdapter(
    private val marks: List<Mark>
) : RecyclerView.Adapter<MarksAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val subjectText: TextView = view.findViewById(R.id.subjectText)
        val examTypeText: TextView = view.findViewById(R.id.examTypeText)
        val scoreText: TextView = view.findViewById(R.id.scoreText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_mark, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val mark = marks[position]
        holder.subjectText.text = mark.subject
        holder.examTypeText.text = mark.examType
        holder.scoreText.text = "Score: ${mark.score}"
    }

    override fun getItemCount(): Int = marks.size
}