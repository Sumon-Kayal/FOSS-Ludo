// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.FrameLayout

/** Visual countdown mirrors the host's existing TurnClock; no independent timer. */
internal class PlayerHudAvatar(context:Context,private val colour:Int):FrameLayout(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND}
    private val bounds=RectF()
    private val density=resources.displayMetrics.density
    var fraction:Float=-1f
        set(value){val next=if(value<0f)-1f else value.coerceIn(0f,1f);if(field!=next){field=next;invalidate()}}
    init { importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO;setPadding((4*density).toInt(),(4*density).toInt(),(4*density).toInt(),(4*density).toInt()) }
    override fun dispatchDraw(canvas:Canvas){
        super.dispatchDraw(canvas)
        if(fraction<0f||width<=0||height<=0)return
        val radius=minOf(width,height)*.5f-2*density
        if(radius<=0f)return
        val cx=width*.5f;val cy=height*.5f
        paint.strokeWidth=2.5f*density
        bounds.set(cx-radius,cy-radius,cx+radius,cy+radius)
        paint.color=colour;paint.alpha=52;canvas.drawOval(bounds,paint)
        paint.color=if(fraction<.25f)0xFFDC2626.toInt() else colour;paint.alpha=255
        canvas.drawArc(bounds,-90f,360f*fraction,false,paint)
    }
}
