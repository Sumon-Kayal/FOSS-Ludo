// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/** Original software 3D cube renderer. Physics is presentation, never the RNG. */
class DiceMotionView(context:Context,private val cache:SvgAssetCache):View(context){
    data class V(val x:Float,val y:Float,val z:Float){
        operator fun plus(b:V)=V(x+b.x,y+b.y,z+b.z)
        operator fun times(f:Float)=V(x*f,y*f,z*f)
    }
    data class Face(val number:Int,val n:V,val u:V,val v:V)
    private val faces=listOf(
        Face(1,V(0f,0f,1f),V(1f,0f,0f),V(0f,1f,0f)),
        Face(6,V(0f,0f,-1f),V(-1f,0f,0f),V(0f,1f,0f)),
        Face(2,V(1f,0f,0f),V(0f,0f,-1f),V(0f,1f,0f)),
        Face(5,V(-1f,0f,0f),V(0f,0f,1f),V(0f,1f,0f)),
        Face(3,V(0f,1f,0f),V(1f,0f,0f),V(0f,0f,-1f)),
        Face(4,V(0f,-1f,0f),V(1f,0f,0f),V(0f,0f,1f)))
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private var animator:ValueAnimator?=null
    private var fraction=1f
    private var target=1
    private var strength=1f
    private var trajectory=emptyList<TrayPhysics.Sample>()
    private var motion=TrayPhysics.Sample(0f,0f,0f,0f)
    var tiltX=0f
    var tiltY=0f
    var animationScale=1f
    private var downAt=0L
    var dark=false
        set(value){field=value;invalidate()}
    var onThrow:((TrayPhysics.Throw)->Unit)?=null
    private var startX=0f;private var startY=0f
    private var touchActive=false
    init{isClickable=true;isFocusable=true}
    fun showFace(face:Int){val next=face.coerceIn(1,6);if(target!=next){target=next;invalidate()}}
    private fun cancelGesture(){touchActive=false;parent?.requestDisallowInterceptTouchEvent(false)}
    override fun setEnabled(enabled:Boolean){if(!enabled)cancelGesture();super.setEnabled(enabled)}
    override fun onDetachedFromWindow(){stop();super.onDetachedFromWindow()}
    fun stop(){cancelGesture();val a=animator;animator=null;a?.cancel();fraction=1f;motion=TrayPhysics.Sample(0f,0f,0f,0f);invalidate()}
    fun rollTo(face:Int,input:TrayPhysics.Throw,done:()->Unit){
        stop();target=face;strength=input.force.coerceIn(.6f,1.5f);fraction=0f
        trajectory=TrayPhysics.trajectory(input,tiltX,tiltY)
        motion=trajectory.first()
        val a=ValueAnimator.ofFloat(0f,1f).apply{
            duration=(1450*strength*animationScale).toLong();interpolator=android.view.animation.LinearInterpolator()
        }
        animator=a
        a.addUpdateListener{if(animator===a){fraction=it.animatedFraction;motion=TrayPhysics.sample(trajectory,fraction);invalidate()}}
        a.addListener(object:AnimatorListenerAdapter(){
            override fun onAnimationEnd(animation:Animator){
                if(animator!==a)return
                animator=null;fraction=1f;motion=trajectory.last();invalidate();done()
            }
        });a.start()
    }
    // All draw-time scratch storage is reused. Face and pip geometry is immutable.
    private val projection=DiceProjection()
    private val depths=FloatArray(6)
    private val visible=IntArray(6)
    private val rect=RectF()
    private val trayArt by lazy{cache.picture("dice/tray.svg")}
    private val shadowArt by lazy{cache.picture("dice/shadow.svg")}
    private val ringX=FloatArray(16){(.13*cos(2*PI*it/16)).toFloat()}
    private val ringY=FloatArray(16){(.13*sin(2*PI*it/16)).toFloat()}
    private val corners=floatArrayOf(-1f,-1f,1f,-1f,1f,1f,-1f,1f)
    private val pips=arrayOf(
        floatArrayOf(),floatArrayOf(0f,0f),
        floatArrayOf(-.48f,-.48f,.48f,.48f),
        floatArrayOf(-.48f,-.48f,0f,0f,.48f,.48f),
        floatArrayOf(-.48f,-.48f,.48f,-.48f,-.48f,.48f,.48f,.48f),
        floatArrayOf(-.48f,-.48f,.48f,-.48f,-.48f,.48f,.48f,.48f,0f,0f),
        floatArrayOf(-.48f,-.48f,.48f,-.48f,-.48f,.48f,.48f,.48f,-.48f,0f,.48f,0f))
    private fun point(f:Face,u:Float,v:Float,cx:Float,cy:Float,size:Float,first:Boolean){
        projection.project(f.n.x+f.u.x*u+f.v.x*v,f.n.y+f.u.y*u+f.v.y*v,f.n.z+f.u.z*u+f.v.z*v,cx,cy,size)
        if(first)path.moveTo(projection.x,projection.y) else path.lineTo(projection.x,projection.y)
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(width==0||height==0)return
        rect.set(0f,0f,width.toFloat(),height.toFloat())
        trayArt?.let{c.drawPicture(it,rect)}
        val size=min(width,height)*.105f
        val cx=width/2f+motion.x*width
        val ground=height*.60f+motion.y*height
        val cy=ground-motion.z*height
        paint.style=Paint.Style.FILL;paint.color=0x55172338
        rect.set(cx-size,ground+size*.55f,cx+size,ground+size*1.15f)
        shadowArt?.let{c.drawPicture(it,rect)}?:c.drawOval(rect,paint)
        projection.prepare(target,motion.rotation)
        var count=0
        // Stable insertion sort of at most six faces; no filter/sort collections.
        for(i in faces.indices){
            val n=faces[i].n
            val depth=projection.depth(n.x,n.y,n.z)
            depths[i]=depth
            if(depth<=.015f)continue
            var j=count
            while(j>0&&depths[visible[j-1]]>depth){visible[j]=visible[j-1];j--}
            visible[j]=i;count++
        }
        for(i in 0 until count){
            val index=visible[i];val f=faces[index];val depth=depths[index]
            path.rewind()
            for(k in 0..3)point(f,corners[k*2],corners[k*2+1],cx,cy,size,k==0)
            path.close()
            val shade=if(dark)(45+35*depth).toInt() else (195+55*depth).toInt()
            paint.color=if(dark)Color.rgb(shade,shade+12,shade+30) else Color.rgb(shade,shade,shade-5)
            paint.style=Paint.Style.FILL;c.drawPath(path,paint)
            paint.style=Paint.Style.STROKE;paint.strokeWidth=max(1f,size*.055f);paint.color=0xFF172338.toInt();c.drawPath(path,paint)
            paint.style=Paint.Style.FILL;paint.color=if(dark)Color.WHITE else 0xFF172338.toInt()
            val dots=pips[f.number]
            var k=0
            while(k<dots.size){
                path.rewind()
                for(j in 0..15)point(f,dots[k]+ringX[j],dots[k+1]+ringY[j],cx,cy,size,j==0)
                path.close();c.drawPath(path,paint)
                k+=2
            }
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(!isEnabled){cancelGesture();return false}
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{parent?.requestDisallowInterceptTouchEvent(true);touchActive=true;startX=e.x;startY=e.y;downAt=e.eventTime;return true}
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_CANCEL->{cancelGesture();return true}
            MotionEvent.ACTION_UP->{
                if(!touchActive){cancelGesture();return true}
                cancelGesture()
                val dx=e.x-startX;val dy=e.y-startY
                val distance=hypot(dx,dy)
                val held=(e.eventTime-downAt).coerceIn(0L,1200L)
                if(distance<12*resources.displayMetrics.density&&held<300)performClick()
                else{
                    val force=(.6f+distance/max(1,width)+held/1500f).coerceIn(.6f,1.5f)
                    onThrow?.invoke(if(distance<1f)TrayPhysics.Throw(force) else TrayPhysics.Throw(force,dx,dy))
                }
                return true
            }
        };return true
    }
    override fun performClick():Boolean{if(!isEnabled)return false;super.performClick();onThrow?.invoke(TrayPhysics.Throw());return true}
}
