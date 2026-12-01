package com.example.schoolmgmt.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

class StackedBarChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    class Row(val label: String, val values: List<Float>, val valueText: String)

    private var rows: List<Row> = emptyList()
    private var colors: List<Int> = listOf(Color.parseColor("#1565C0"))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val rowHeight = 34 * density
    private val labelWidth = 56 * density
    private val valueWidth = 92 * density
    private val barHeight = 16 * density

    fun setData(rows: List<Row>, colors: List<Int>) {
        this.rows = rows
        this.colors = colors
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = (maxOf(rows.size, 1) * rowHeight).toInt()
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    private fun fit(text: String, width: Float): String {
        if (paint.measureText(text) <= width) return text
        val count = paint.breakText(text, true, width - paint.measureText("…"), null)
        return text.substring(0, maxOf(0, count)) + "…"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (rows.isEmpty()) {
            paint.style = Paint.Style.FILL
            paint.color = Color.GRAY
            paint.textSize = 13 * density
            paint.typeface = Typeface.DEFAULT
            canvas.drawText("No data yet", 4 * density, rowHeight / 2 + 5 * density, paint)
            return
        }

        val barLeft = labelWidth
        val barRight = width - valueWidth
        val barSpace = (barRight - barLeft).coerceAtLeast(10f)
        val maxTotal = rows.maxOf { it.values.sum() }.coerceAtLeast(1f)

        rows.forEachIndexed { i, row ->
            val centerY = i * rowHeight + rowHeight / 2
            val trackRect = RectF(barLeft, centerY - barHeight / 2, barRight, centerY + barHeight / 2)

            paint.style = Paint.Style.FILL
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 12 * density
            paint.color = Color.parseColor("#0D47A1")
            canvas.drawText(fit(row.label, labelWidth - 6 * density), 2 * density, centerY + 4 * density, paint)

            paint.color = Color.parseColor("#EEF3FA")
            canvas.drawRoundRect(trackRect, 6 * density, 6 * density, paint)

            canvas.save()
            val clip = Path()
            clip.addRoundRect(trackRect, 6 * density, 6 * density, Path.Direction.CW)
            canvas.clipPath(clip)
            var x = barLeft
            row.values.forEachIndexed { s, v ->
                if (v > 0f) {
                    val w = v / maxTotal * barSpace
                    paint.color = colors[s % colors.size]
                    canvas.drawRect(x, trackRect.top, x + w, trackRect.bottom, paint)
                    x += w
                }
            }
            canvas.restore()

            paint.typeface = Typeface.DEFAULT
            paint.textSize = 11 * density
            paint.color = Color.parseColor("#455A64")
            canvas.drawText(fit(row.valueText, valueWidth - 6 * density), barRight + 8 * density, centerY + 4 * density, paint)
        }
    }
}