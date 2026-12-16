package com.aifusion.objectscanner

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class RadarView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0x9957E9FF.toInt(); style=Paint.Style.STROKE; strokeWidth=1.2f*resources.displayMetrics.density }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0xFF69F2FF.toInt(); style=Paint.Style.FILL }
    private val sweep = Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0x3357E9FF.toInt(); style=Paint.Style.FILL }
    private var points: List<Pair<Float,Float>> = emptyList()
    private var phase = 0f
    fun update(objects: List<VisionObject>, sourceWidth: Int, sourceHeight: Int) {
        points = objects.map {
            (it.bounds.exactCenterX()/sourceWidth.coerceAtLeast(1)).coerceIn(0f,1f) to
            (it.bounds.exactCenterY()/sourceHeight.coerceAtLeast(1)).coerceIn(0f,1f)
        }
        phase=(phase+0.08f)%1f; invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx=width/2f; val cy=height/2f; val radius=minOf(width,height)*0.43f
        canvas.drawCircle(cx,cy,radius,ring); canvas.drawCircle(cx,cy,radius*0.66f,ring)
        canvas.drawCircle(cx,cy,radius*0.33f,ring)
        canvas.drawLine(cx-radius,cy,cx+radius,cy,ring); canvas.drawLine(cx,cy-radius,cx,cy+radius,ring)
        canvas.drawArc(cx-radius,cy-radius,cx+radius,cy+radius,phase*360f,48f,true,sweep)
        points.forEach { (x,y) -> canvas.drawCircle(cx+(x-0.5f)*radius*1.8f,cy+(y-0.5f)*radius*1.8f,4f*resources.displayMetrics.density,glow) }
        glow.textSize=8f*resources.displayMetrics.scaledDensity
        canvas.drawText("RADAR",cx-16f,height-4f,glow)
    }
}
