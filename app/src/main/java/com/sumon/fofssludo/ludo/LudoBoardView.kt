package com.sumon.fofssludo.ludo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.caverock.androidsvg.SVG
import kotlin.math.hypot
import com.sumon.fofssludo.ludo.LudoEngine as E

/** Renders the editable FOSS Ludo SVG artwork, with game state supplied by Kotlin. */
class LudoBoardView(context:Context):View(context) {
    private val board=SVG.getFromAsset(context.assets,"svg/board/ludo_board.svg").renderToPicture()
    private val tokens=E.Colour.entries.associateWith {
        SVG.getFromAsset(context.assets,"svg/tokens/"+it.name.lowercase(java.util.Locale.ROOT)+"_flat.svg").renderToPicture()
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var state:E.State?=null
    private var spots=emptyList<BoardGeometry.Spot>()
    private var area=RectF()
    var onToken:((Int)->Unit)?=null

    init { isClickable=true;contentDescription="Ludo board. Use the token buttons to select a legal move." }
    fun update(s:E.State?,legal:List<Int>){
        state=s;spots=s?.let{BoardGeometry.spots(it,legal)}?:emptyList();invalidate()
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val size=minOf(width,height).toFloat()
        if(size<=0)return
        val x=(width-size)/2;val y=(height-size)/2
        area=RectF(x,y,x+size,y+size)
        canvas.drawPicture(board,area)
        val s=state?:return
        val unit=size/15
        // Blockades use the same coordinate map as move validation.
        for(seat in s.colours.indices) for(index in E.blockades(s,seat)){
            val cell=E.track[index]
            paint.color=0xFF172338.toInt()
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=unit*.085f
            canvas.drawRoundRect(x+(cell.x+.07f)*unit,y+(cell.y+.07f)*unit,
                x+(cell.x+.93f)*unit,y+(cell.y+.93f)*unit,unit*.12f,unit*.12f,paint)
            paint.style=Paint.Style.FILL
        }
        for(t in spots){
            val px=x+t.centre.x*unit;val py=y+t.centre.y*unit
            val r=t.radius*unit
            if(t.movable){
                paint.color=0xFF172338.toInt();paint.style=Paint.Style.STROKE
                paint.strokeWidth=unit*.075f;canvas.drawCircle(px,py,r*1.36f,paint)
                paint.style=Paint.Style.FILL
            }
            canvas.drawPicture(checkNotNull(tokens[s.colours[t.seat]]),RectF(px-r,py-r,px+r,py+r))
        }
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(event.action==MotionEvent.ACTION_UP){
            if(area.width()>0){
                val x=(event.x-area.left)/area.width()*15
                val y=(event.y-area.top)/area.height()*15
                val chosen=spots.filter{it.movable}.minByOrNull{hypot(it.centre.x-x,it.centre.y-y)}
                if(chosen!=null && hypot(chosen.centre.x-x,chosen.centre.y-y)<=.8f){
                    performClick();onToken?.invoke(chosen.token)
                }
            }
            return true
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
