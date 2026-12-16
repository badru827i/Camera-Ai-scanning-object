package com.aifusion.objectscanner

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class ScannerOverlayView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF58E8FF.toInt(); style = Paint.Style.STROKE
        strokeWidth = 2.4f * resources.displayMetrics.density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = 12f * resources.displayMetrics.scaledDensity; isFakeBoldText = true
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA071827.toInt() }
    private var items: List<VisionObject> = emptyList()
    private var imageWidth = 1
    private var imageHeight = 1
    var onObjectSelected: ((VisionObject) -> Unit)? = null

    fun submit(objects: List<VisionObject>, sourceWidth: Int, sourceHeight: Int) {
        items = objects; imageWidth = sourceWidth.coerceAtLeast(1); imageHeight = sourceHeight.coerceAtLeast(1)
        postInvalidateOnAnimation()
    }

    private fun scale() = maxOf(width.toFloat() / imageWidth, height.toFloat() / imageHeight)
    private fun offsetX(s: Float) = (width - imageWidth * s) / 2f
    private fun offsetY(s: Float) = (height - imageHeight * s) / 2f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = scale(); val dx = offsetX(s); val dy = offsetY(s)
        items.forEach { item ->
            val r = RectF(item.bounds.left*s+dx, item.bounds.top*s+dy, item.bounds.right*s+dx, item.bounds.bottom*s+dy)
            canvas.drawRoundRect(r, 9f, 9f, boxPaint)
            val label = "${item.title}  ${(item.confidence * 100).toInt()}%"
            val labelWidth = textPaint.measureText(label) + 18f
            val labelTop = (r.top - 30f).coerceAtLeast(8f)
            canvas.drawRoundRect(r.left, labelTop, r.left + labelWidth, labelTop + 25f, 6f, 6f, fillPaint)
            canvas.drawText(label, r.left + 9f, labelTop + 17f, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val s = scale(); val dx = offsetX(s); val dy = offsetY(s)
            val hit = items.lastOrNull { item ->
                val l=item.bounds.left*s+dx; val t=item.bounds.top*s+dy
                val r=item.bounds.right*s+dx; val b=item.bounds.bottom*s+dy
                event.x in l..r && event.y in t..b
            }
            if (hit != null) onObjectSelected?.invoke(hit)
            return hit != null
        }
        return true
    }
}
