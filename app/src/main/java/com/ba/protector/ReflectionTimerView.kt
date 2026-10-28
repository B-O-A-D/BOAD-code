package com.ba.protector

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class ReflectionTimerView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var fraction = 1f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var timeText = "00:20"
        set(value) {
            field = value
            contentDescription = "$value restantes da pausa"
            invalidate()
        }
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val track = Paint(3).apply { color = 0xffdce8e0.toInt(); style = Paint.Style.STROKE; strokeWidth = 5*density }
    private val arc = Paint(3).apply { color = 0xff236a52.toInt(); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 5*density }
    private val small = Paint(3).apply { color = 0xff60716b.toInt(); textSize = 11*scaledDensity; textAlign = Paint.Align.CENTER }
    private val big = Paint(3).apply { color = 0xff1b332e.toInt(); textSize = 58*scaledDensity; typeface = android.graphics.Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    override fun onDraw(canvas: Canvas) {
        val cx=width/2f; val cy=height/2f; val r=minOf(width,height)*.43f; val rect=RectF(cx-r,cy-r,cx+r,cy+r)
        canvas.drawArc(rect,0f,360f,false,track); canvas.drawArc(rect,-90f,360*fraction,false,arc)
        canvas.drawText("TEMPO PARA REFLETIR",cx,cy-35*density,small)
        canvas.drawText(timeText,cx,cy+10*density,big)
        canvas.drawText("restantes da pausa",cx,cy+43*density,small)
    }
}
