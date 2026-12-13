// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import kotlin.math.*

/** Native projected 3D cube with libGDX rotation math and an optional GPU mesh fill. Physics never determines RNG. */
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
    private var trajectory=emptyList<TrayPhysics.Sample>()
    private var motion=TrayPhysics.Sample(0f,0f,0f,0f)
    var tiltX=0f
    var tiltY=0f
    var animationScale=1f
    private var downAt=0L
    var material:DiceMaterial?=null
        set(value){field=value;invalidate()}
    var enhancedLighting=false
        set(value){field=value;invalidate()}
    var flat=false
        set(value){field=value;invalidate()}
    var trayColour=Color.TRANSPARENT
        set(value){if(field!=value){field=value;invalidate()}}
    var dark=false
        set(value){field=value;invalidate()}
    var onThrow:((TrayPhysics.Throw)->Unit)?=null
    private var startX=0f;private var startY=0f
    private var touchActive=false
    private var velocity:VelocityTracker?=null
    init{isClickable=true;isFocusable=true}
    fun showFace(face:Int){val next=face.coerceIn(1,6);if(target!=next){target=next;invalidate()}}
    private fun cancelGesture(){touchActive=false;velocity?.recycle();velocity=null;parent?.requestDisallowInterceptTouchEvent(false)}
    override fun setEnabled(enabled:Boolean){if(!enabled)cancelGesture();super.setEnabled(enabled)}
    override fun onDetachedFromWindow(){stop();super.onDetachedFromWindow()}
    fun stop(){cancelGesture();val a=animator;animator=null;a?.cancel();fraction=1f;motion=TrayPhysics.Sample(0f,0f,0f,0f);invalidate()}
    fun rollTo(face:Int,input:TrayPhysics.Throw,done:()->Unit){
        val previous=target
        stop();target=face.coerceIn(1,6);fraction=0f
        trajectory=TrayPhysics.trajectory(input,tiltX,tiltY,TrayPhysics.relativeStart(previous,target))
        motion=trajectory.first()
        val a=ValueAnimator.ofFloat(0f,1f).apply{
            duration=(1500*animationScale.coerceIn(.65f,1.5f)).toLong();interpolator=android.view.animation.LinearInterpolator()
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
    private val faceVertices=FloatArray(8)
    private val faceColours=IntArray(4)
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
        if(trayColour!=Color.TRANSPARENT){paint.style=Paint.Style.STROKE;paint.strokeWidth=resources.displayMetrics.density*2;paint.color=trayColour;rect.inset(paint.strokeWidth,paint.strokeWidth);c.drawRoundRect(rect,12f,12f,paint);paint.style=Paint.Style.FILL}
        val skin=material?:if(dark)DiceMaterial.EBONY else DiceMaterial.IVORY
        if(flat){
            val r=min(width,height)*.30f;val x=width/2f;val y=height/2f
            val shown=if(fraction<1f)(target+(fraction*18).toInt())%6+1 else target
            paint.style=Paint.Style.FILL;paint.color=skin.face
            rect.set(x-r,y-r,x+r,y+r);c.drawRoundRect(rect,r*.20f,r*.20f,paint)
            paint.color=skin.pip
            val dots=pips[shown];var k=0
            while(k<dots.size){c.drawCircle(x+dots[k]*r,y+dots[k+1]*r,r*.13f,paint);k+=2}
            return
        }
        // Enlarge the settled face in small HUD trays. During the throw
        // retain space for the existing physical trajectory and settle smoothly.
        val compact=min(width,height)/resources.displayMetrics.density<100f
        val settle=((fraction-.75f)/.25f).coerceIn(0f,1f)
        val launch=(1f-fraction/.10f).coerceIn(0f,1f)
        val emphasis=max(settle,launch)
        val size=min(width,height)*(if(compact).105f+.095f*emphasis else .105f)
        val ground=height*.60f+motion.y*height
        projection.prepare(target,motion.rotation)
        // Fit the projected cube inside the tray without changing the RNG,
        // simulated orientation, bounce height or committed face.
        var left=Float.POSITIVE_INFINITY;var right=Float.NEGATIVE_INFINITY
        var top=Float.POSITIVE_INFINITY;var bottom=Float.NEGATIVE_INFINITY
        for(i in 0..7){
            projection.project(if(i and 1==0)-1f else 1f,if(i and 2==0)-1f else 1f,
                if(i and 4==0)-1f else 1f,0f,0f,size)
            left=min(left,projection.x);right=max(right,projection.x)
            top=min(top,projection.y);bottom=max(bottom,projection.y)
        }
        val clearance=motion.z/TrayPhysics.HALF_EDGE*size
        val floor=ground+size*.65f
        val margin=resources.displayMetrics.density*2f
        fun fit(value:Float,low:Float,high:Float)=if(low<=high)value.coerceIn(low,high) else (low+high)*.5f
        val cx=fit(width/2f+motion.x*width,margin-left,width-margin-right)
        val cy=fit(floor-bottom-clearance,margin-top,height-margin-bottom)
        val shadowScale=(1f-motion.z*1.8f).coerceIn(.55f,1f)
        paint.style=Paint.Style.FILL;paint.color=Color.argb((85*shadowScale).toInt(),23,35,56)
        rect.set(cx-size*shadowScale,floor-size*.15f*shadowScale,cx+size*shadowScale,floor+size*.45f*shadowScale)
        shadowArt?.let{c.drawPicture(it,rect)}?:c.drawOval(rect,paint)
        var count=0
        // Stable insertion sort of at most six faces; no filter/sort collections.
        for(i in faces.indices){
            val n=faces[i].n
            val depth=projection.depth(n.x,n.y,n.z)
            depths[i]=depth
            if(!projection.isVisible(depth))continue
            var j=count
            while(j>0&&depths[visible[j-1]]>depth){visible[j]=visible[j-1];j--}
            visible[j]=i;count++
        }
        for(i in 0 until count){
            val index=visible[i];val f=faces[index];val depth=depths[index]
            path.rewind()
            for(k in 0..3){
                point(f,corners[k*2],corners[k*2+1],cx,cy,size,k==0)
                faceVertices[k*2]=projection.x;faceVertices[k*2+1]=projection.y
            }
            path.close()
            val shade=(.68f+.32f*depth).coerceIn(.55f,1f)
            val baseColour=Color.rgb((Color.red(skin.face)*shade).toInt(),(Color.green(skin.face)*shade).toInt(),(Color.blue(skin.face)*shade).toInt())
            paint.style=Paint.Style.FILL
            // Hardware drawVertices is supported from API 29. Keep the accessible
            // native View and original path renderer for API 28 and software canvases.
            if(enhancedLighting&&Build.VERSION.SDK_INT>=29&&c.isHardwareAccelerated){
                var topY=faceVertices[1];var bottomY=topY
                for(k in 1..3){topY=min(topY,faceVertices[k*2+1]);bottomY=max(bottomY,faceVertices[k*2+1])}
                val span=(bottomY-topY).coerceAtLeast(1f)
                for(k in 0..3){
                    val light=(1f-(faceVertices[k*2+1]-topY)/span).coerceIn(0f,1f)*.12f*depth.coerceIn(0f,1f)
                    fun brighten(channel:Int)=(channel+(255-channel)*light).toInt().coerceIn(0,255)
                    faceColours[k]=Color.rgb(brighten(Color.red(baseColour)),brighten(Color.green(baseColour)),brighten(Color.blue(baseColour)))
                }
                paint.color=Color.WHITE
                // Canvas.drawVertices counts coordinate values (x,y), not vertex pairs.
                c.drawVertices(Canvas.VertexMode.TRIANGLE_FAN,faceVertices.size,faceVertices,0,
                    null,0,faceColours,0,null,0,0,paint)
            }else{
                paint.color=baseColour;c.drawPath(path,paint)
                if(enhancedLighting){paint.color=Color.argb((25*depth.coerceIn(0f,1f)).toInt(),255,255,255);c.drawPath(path,paint)}
            }
            paint.style=Paint.Style.STROKE;paint.strokeWidth=max(1f,size*.055f);paint.color=0xFF172338.toInt();c.drawPath(path,paint)
            paint.style=Paint.Style.FILL;paint.color=skin.pip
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
            MotionEvent.ACTION_DOWN->{cancelGesture();parent?.requestDisallowInterceptTouchEvent(true);touchActive=true;startX=e.x;startY=e.y;downAt=e.eventTime;velocity=VelocityTracker.obtain().also{it.addMovement(e)};return true}
            MotionEvent.ACTION_MOVE->{if(touchActive)velocity?.addMovement(e);return true}
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_CANCEL->{cancelGesture();return true}
            MotionEvent.ACTION_UP->{
                if(!touchActive){cancelGesture();return true}
                val tracker=velocity
                tracker?.addMovement(e);tracker?.computeCurrentVelocity(1000)
                val input=DiceInput.gesture(e.x-startX,e.y-startY,e.eventTime-downAt,
                    tracker?.xVelocity?:0f,tracker?.yVelocity?:0f,width.toFloat(),resources.displayMetrics.density)
                cancelGesture()
                if(input==null)performClick() else onThrow?.invoke(input)
                return true
            }
        };return true
    }
    override fun performClick():Boolean{if(!isEnabled)return false;super.performClick();onThrow?.invoke(TrayPhysics.Throw());return true}
}
