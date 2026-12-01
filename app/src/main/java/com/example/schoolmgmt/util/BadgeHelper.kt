package com.example.schoolmgmt.util

import android.widget.Button
import com.example.schoolmgmt.R

object BadgeHelper {
    /** Shows "Label (3)" plus a red dot when count > 0, otherwise just "Label". */
    fun apply(button: Button, label: String, count: Int) {
        button.text = if (count > 0) "$label ($count)" else label
        button.setCompoundDrawablesWithIntrinsicBounds(0, 0, if (count > 0) R.drawable.badge_dot else 0, 0)
        button.compoundDrawablePadding = 16
    }
}