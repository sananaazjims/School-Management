package com.example.schoolmgmt.teacher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.AttendanceRecord

class StudentAttendanceAdapter(
    private val students: MutableList<AttendanceRecord>
) : RecyclerView.Adapter<StudentAttendanceAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nameText: TextView = view.findViewById(R.id.studentNameText)
        val presentSwitch: Switch = view.findViewById(R.id.presentSwitch)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_student_attendance, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val student = students[position]
        holder.nameText.text = student.studentName
        holder.presentSwitch.isChecked = student.status == "present"

        holder.presentSwitch.setOnCheckedChangeListener { _, isChecked ->
            students[position] = student.copy(status = if (isChecked) "present" else "absent")
        }
    }

    override fun getItemCount(): Int = students.size
}