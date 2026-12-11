package com.sumon.fofssludo.ludo

import android.content.Context
import android.animation.ValueAnimator
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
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
    private var animator:ValueAnimator?=null
    private var transient:List<BoardGeometry.Spot>?=null
    fun cancelMotion(){val a=animator;animator=null;a?.cancel();transient=null;invalidate()}
    fun animateMove(before:E.State,token:Int,move:E.Move,done:()->Unit){
        cancelMotion()
        update(before,emptyList())
        val seat=before.turn
        val from=BoardGeometry.spots(before,emptyList()).first{it.seat==seat&&it.token==token}
        val path=listOf(from.centre)+move.steps.map{BoardGeometry.point(before.colours[seat],token,it,before.tokenCount)}
        val initial=BoardGeometry.spots(before,emptyList())
        val target=BoardGeometry.spots(move.state,emptyList())
        val duration=move.steps.size*125L
        val captureTime=if(move.captured.isEmpty())0L else 280L
        val a=ValueAnimator.ofFloat(0f,1f).apply{this.duration=duration+captureTime;interpolator=android.view.animation.LinearInterpolator()}
        animator=a
        a.addUpdateListener{
            if(animator!==a)return@addUpdateListener
            val elapsed=it.animatedFraction*(duration+captureTime)
            val progress=(elapsed/duration).coerceIn(0f,1f)*move.steps.size
            val index=progress.toInt().coerceAtMost(path.size-2)
            val fraction=(progress-index).coerceIn(0f,1f)
            fun mix(p:BoardGeometry.Point,q:BoardGeometry.Point,f:Float)=BoardGeometry.Point(p.x+(q.x-p.x)*f,p.y+(q.y-p.y)*f)
            val p=mix(path[index],path[index+1],fraction)
            transient=initial.map{spot->
                if(spot.seat==seat&&spot.token==token)spot.copy(centre=p,movable=false)
                else if(captureTime>0&&elapsed>=duration&&move.captured.any{c->c.seat==spot.seat&&c.token==spot.token}){
                    val end=target.first{t->t.seat==spot.seat&&t.token==spot.token}
                    spot.copy(centre=mix(spot.centre,end.centre,((elapsed-duration)/captureTime).coerceIn(0f,1f)))
                }else spot
            };invalidate()
        }
        a.addListener(object:AnimatorListenerAdapter(){override fun onAnimationEnd(animation:Animator){
            if(animator!==a)return
            animator=null;transient=null;update(move.state,emptyList());done()
        }})
        a.start()
    }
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
        for(t in transient?:spots){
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
        if(animator!=null)return true
        if(event.action==MotionEvent.ACTION_UP){
            if(area.width()>0&&area.contains(event.x,event.y)){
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
