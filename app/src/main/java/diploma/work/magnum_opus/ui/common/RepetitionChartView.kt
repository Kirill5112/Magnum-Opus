package diploma.work.magnum_opus.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import diploma.work.magnum_opus.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * График степени запоминания материала по повторениям.
 *
 * Рисуется на Canvas вместо MPAndroidChart: библиотека давно не обновляется,
 * а приложению нужен один линейный график. По оси X — даты повторений,
 * по оси Y — оценка запоминания от 0 до 10.
 */
class RepetitionChartView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    View(context, attrs, defStyleAttr) {

    /** Точка графика: время повторения (мс) и оценка 0–10. */
    data class Point(val timestamp: Long, val valuation: Int)

    private var points: List<Point> = emptyList()

    private val density = resources.displayMetrics.density
    private val pointRadius = 4f * density
    private val padding = 12f * density
    private val labelGap = 4f * density
    private val legendSampleWidth = 18f * density
    private val textSize = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        12f,
        resources.displayMetrics,
    )

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLUE
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }

    private val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLUE
        style = Paint.Style.FILL
    }

    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.secondText)
        strokeWidth = 1f * density
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.secondText)
        alpha = 64
        strokeWidth = 1f * density
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.secondText)
        textSize = this@RepetitionChartView.textSize
    }

    private val dateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())

    init {
        contentDescription = context.getString(R.string.chart_description)
    }

    /** Задаёт точки графика. Для отрисовки нужно хотя бы две точки. */
    fun setData(points: List<Point>) {
        if (this.points == points) return
        this.points = points
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (points.size < MIN_POINTS) return

        val chartLeft = padding + textPaint.measureText(MAX_VALUATION.toString()) + labelGap
        val chartRight = width - padding
        val chartTop = padding + textPaint.textSize + labelGap + pointRadius
        val chartBottom = height - padding - textPaint.textSize - labelGap - pointRadius
        if (chartRight <= chartLeft || chartBottom <= chartTop) return

        val minTime = points.minOf { it.timestamp }
        val maxTime = points.maxOf { it.timestamp }
        val timeSpan = max(maxTime - minTime, 1L)

        drawHeader(canvas, chartLeft, chartRight)
        drawGrid(canvas, chartLeft, chartTop, chartRight, chartBottom)
        drawSeries(canvas, chartLeft, chartTop, chartRight, chartBottom, minTime, timeSpan)
        drawXLabels(canvas, chartLeft, chartRight, chartBottom, minTime, timeSpan)
    }

    /** Заголовок графика и, если помещается, легенда серии. */
    private fun drawHeader(canvas: Canvas, left: Float, right: Float) {
        val baseline = padding + textPaint.textSize
        val title = context.getString(R.string.chart_description)
        canvas.drawText(title, left, baseline, textPaint)

        val legend = context.getString(R.string.chart_series_name)
        val legendWidth = legendSampleWidth + labelGap + textPaint.measureText(legend)
        val legendLeft = right - legendWidth
        val titleRight = left + textPaint.measureText(title)
        if (legendLeft >= titleRight + padding) {
            val lineY = baseline - textPaint.textSize / 3f
            canvas.drawLine(legendLeft, lineY, legendLeft + legendSampleWidth, lineY, linePaint)
            canvas.drawText(legend, legendLeft + legendSampleWidth + labelGap, baseline, textPaint)
        }
    }

    /** Горизонтальная сетка и подписи оси Y (0, 5, 10). */
    private fun drawGrid(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val maxValue = MAX_VALUATION.toFloat()
        var valuation = MIN_VALUATION
        while (valuation <= MAX_VALUATION) {
            val y = bottom - valuation / maxValue * (bottom - top)
            canvas.drawLine(left, y, right, y, if (valuation == MIN_VALUATION) axisPaint else gridPaint)
            val label = valuation.toString()
            val labelWidth = textPaint.measureText(label)
            canvas.drawText(label, left - labelGap - labelWidth, y + textPaint.textSize / 3f, textPaint)
            valuation += GRID_STEP
        }
        canvas.drawLine(left, top, left, bottom, axisPaint)
    }

    /** Линия графика и точки повторений. */
    private fun drawSeries(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, minTime: Long, timeSpan: Long) {
        val maxValue = MAX_VALUATION.toFloat()
        val path = Path()
        points.forEachIndexed { index, point ->
            val x = left + (point.timestamp - minTime).toFloat() / timeSpan * (right - left)
            val valuation = point.valuation.coerceIn(MIN_VALUATION, MAX_VALUATION)
            val y = bottom - valuation / maxValue * (bottom - top)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, linePaint)

        points.forEach { point ->
            val x = left + (point.timestamp - minTime).toFloat() / timeSpan * (right - left)
            val valuation = point.valuation.coerceIn(MIN_VALUATION, MAX_VALUATION)
            val y = bottom - valuation / maxValue * (bottom - top)
            canvas.drawCircle(x, y, pointRadius, pointPaint)
        }
    }

    /** Подписи дат по оси X: первая, средняя и последняя точки. */
    private fun drawXLabels(canvas: Canvas, left: Float, right: Float, bottom: Float, minTime: Long, timeSpan: Long) {
        val indices = buildList {
            add(0)
            if (points.size > 2) add(points.size / 2)
            add(points.lastIndex)
        }.distinct()
        val baseline = bottom + labelGap + textPaint.textSize
        var lastRight = Float.NEGATIVE_INFINITY
        for (index in indices) {
            val point = points[index]
            val x = left + (point.timestamp - minTime).toFloat() / timeSpan * (right - left)
            val label = dateFormat.format(Date(point.timestamp))
            val labelWidth = textPaint.measureText(label)
            val labelLeft = (x - labelWidth / 2f).coerceIn(padding, width - padding - labelWidth)
            if (labelLeft >= lastRight + labelGap) {
                canvas.drawText(label, labelLeft, baseline, textPaint)
                lastRight = labelLeft + labelWidth
            }
        }
    }

    private companion object {
        const val MIN_POINTS = 2
        const val MIN_VALUATION = 0
        const val MAX_VALUATION = 10
        const val GRID_STEP = 5
    }
}
