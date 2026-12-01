package com.example.schoolmgmt.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateUtil {
    private fun parser() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    /** Days from today until the date (negative = already passed). Null if it isn't a valid yyyy-MM-dd date. */
    fun daysUntil(date: String): Int? {
        if (date.isBlank()) return null
        val fmt = parser()
        val target = (try { fmt.parse(date.trim()) } catch (e: Exception) { null }) ?: return null
        val today = fmt.parse(fmt.format(Date())) ?: return null
        return Math.round((target.time - today.time) / 86_400_000.0).toInt()
    }

    fun pretty(date: String): String {
        val target = (try { parser().parse(date.trim()) } catch (e: Exception) { null }) ?: return date
        return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(target)
    }

    fun today(): String = parser().format(Date())
}