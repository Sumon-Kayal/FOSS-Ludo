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
    private var trajectory=TrayPhysics.trajectory(TrayPhysics.Throw())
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
    fun showFace(face:Int){target=face.coerceIn(1,6);invalidate()}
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
    private fun rx(p:V,a:Float)=V(p.x,p.y*cos(a)-p.z*sin(a),p.y*sin(a)+p.z*cos(a))
    private fun ry(p:V,a:Float)=V(p.x*cos(a)+p.z*sin(a),p.y,-p.x*sin(a)+p.z*cos(a))
    private fun rz(p:V,a:Float)=V(p.x*cos(a)-p.y*sin(a),p.x*sin(a)+p.y*cos(a),p.z)
    private fun orient(p:V):V {
        val half=(PI/2).toFloat()
        val base=when(target){2->ry(p,-half);5->ry(p,half);3->rx(p,half);4->rx(p,-half);6->ry(p,2*half);else->p}
        val q=motion.rotation.rotate(TrayPhysics.Vec(base.x,base.y,base.z))
        return ry(rx(V(q.x,q.y,q.z),-.18f),.22f)
    }
    private fun pips(n:Int):List<Pair<Float,Float>>{
        val corners=listOf(-.48f to -.48f,.48f to -.48f,-.48f to .48f,.48f to .48f)
        return when(n){1->listOf(0f to 0f);2->listOf(corners[0],corners[3]);3->listOf(corners[0],0f to 0f,corners[3]);4->corners;5->corners+(0f to 0f);else->corners+listOf(-.48f to 0f,.48f to 0f)}
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(width==0||height==0)return
        cache.picture("dice/tray.svg")?.let{c.drawPicture(it,RectF(0f,0f,width.toFloat(),height.toFloat()))}
        val size=min(width,height)*.105f
        val cx=width/2f+motion.x*width
        val ground=height*.60f+motion.y*height
        val cy=ground-motion.z*height
        paint.style=Paint.Style.FILL;paint.color=0x55172338
        val shadow=RectF(cx-size,ground+size*.55f,cx+size,ground+size*1.15f)
        cache.picture("dice/shadow.svg")?.let{c.drawPicture(it,shadow)}?:c.drawOval(shadow,paint)
        fun project(v:V):Pair<Float,Float>{
            val q=orient(v);val perspective=5f/(5f-q.z)
            return cx+q.x*size*perspective to cy+q.y*size*perspective
        }
        fun polygon(points:List<Pair<Float,Float>>){path.reset();path.moveTo(points[0].first,points[0].second);for(pt in points.drop(1))path.lineTo(pt.first,pt.second);path.close()}
        for(f in faces.filter{orient(it.n).z>.015f}.sortedBy{orient(it.n).z}){
            val depth=orient(f.n).z
            val pts=listOf(-1f to -1f,1f to -1f,1f to 1f,-1f to 1f).map{(u,v)->project(f.n+f.u*u+f.v*v)}
            polygon(pts)
            val shade=if(dark)(45+35*depth).toInt() else (195+55*depth).toInt()
            paint.color=if(dark)Color.rgb(shade,shade+12,shade+30) else Color.rgb(shade,shade,shade-5)
            paint.style=Paint.Style.FILL;c.drawPath(path,paint)
            paint.style=Paint.Style.STROKE;paint.strokeWidth=max(1f,size*.055f);paint.color=0xFF172338.toInt();c.drawPath(path,paint)
            paint.style=Paint.Style.FILL;paint.color=if(dark)Color.WHITE else 0xFF172338.toInt()
            for((u,v) in pips(f.number)){
                val ring=(0..15).map{i->val a=(2*PI*i/16).toFloat();project(f.n+f.u*(u+.13f*cos(a))+f.v*(v+.13f*sin(a)))}
                polygon(ring);c.drawPath(path,paint)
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
