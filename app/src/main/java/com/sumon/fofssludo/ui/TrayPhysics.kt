// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import kotlin.math.*

/** Cosmetic fixed-step cube solver. No RNG or game outcome is read here. */
object TrayPhysics {
    data class Vec(val x:Float,val y:Float,val z:Float){
        operator fun plus(v:Vec)=Vec(x+v.x,y+v.y,z+v.z)
        operator fun minus(v:Vec)=Vec(x-v.x,y-v.y,z-v.z)
        operator fun times(k:Float)=Vec(x*k,y*k,z*k)
        fun dot(v:Vec)=x*v.x+y*v.y+z*v.z
        fun cross(v:Vec)=Vec(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x)
        fun length()=sqrt(dot(this))
    }
    data class Rotation(val w:Float=1f,val x:Float=0f,val y:Float=0f,val z:Float=0f){
        fun inverse()=Rotation(w,-x,-y,-z) // unit quaternions
        fun norm():Rotation{val n=sqrt(w*w+x*x+y*y+z*z).coerceAtLeast(.000001f);return Rotation(w/n,x/n,y/n,z/n)}
        operator fun times(b:Rotation)=Rotation(w*b.w-x*b.x-y*b.y-z*b.z,w*b.x+x*b.w+y*b.z-z*b.y,w*b.y-x*b.z+y*b.w+z*b.x,w*b.z+x*b.y-y*b.x+z*b.w)
        fun rotate(v:Vec):Vec{val u=Vec(x,y,z);val t=u.cross(v)*2f;return v+t*w+u.cross(t)}
        fun blend(b:Rotation,f:Float):Rotation{
            val sign=if(w*b.w+x*b.x+y*b.y+z*b.z<0f)-1f else 1f
            return Rotation(w*(1-f)+b.w*f*sign,x*(1-f)+b.x*f*sign,y*(1-f)+b.y*f*sign,z*(1-f)+b.z*f*sign).norm()
        }
        fun step(omega:Vec,dt:Float):Rotation{
            val speed=omega.length()
            if(speed<.00001f)return this
            val a=speed*dt/2;val k=sin(a)/speed
            return (Rotation(cos(a),omega.x*k,omega.y*k,omega.z*k)*this).norm()
        }
    }
    data class Sample(val x:Float,val y:Float,val z:Float,val spin:Float,val rotation:Rotation=Rotation())
    data class Throw(val force:Float=1f,val dx:Float=.7f,val dy:Float=-.35f)
    const val HALF_EDGE=.10f
    private const val H=HALF_EDGE
    private const val INV_I=150f // unit mass, cube inertia = 2/3 * half-edge squared
    private val corners=buildList{for(x in listOf(-H,H))for(y in listOf(-H,H))for(z in listOf(-H,H))add(Vec(x,y,z))}
    private data class Plane(val normal:Vec,val offset:Float)
    private val planes=listOf(Plane(Vec(0f,0f,1f),0f),Plane(Vec(1f,0f,0f),-.38f),Plane(Vec(-1f,0f,0f),-.38f),Plane(Vec(0f,1f,0f),-.22f),Plane(Vec(0f,-1f,0f),-.22f))
    /** Same canonical target orientation used by DiceProjection. */
    fun faceOrientation(face:Int):Rotation{
        val h=sqrt(.5f)
        return when(face){
            2->Rotation(h,0f,-h,0f);5->Rotation(h,0f,h,0f)
            3->Rotation(h,h,0f,0f);4->Rotation(h,-h,0f,0f)
            6->Rotation(0f,0f,1f,0f);else->Rotation()
        }
    }
    fun relativeStart(previous:Int,target:Int):Rotation=
        (faceOrientation(previous)*faceOrientation(target).inverse()).norm()

    /** Distance from cube centre to lowest vertex along world vertical. */
    private fun support(q:Rotation):Float{
        val vertical=q.inverse().rotate(Vec(0f,0f,1f))
        return H*(abs(vertical.x)+abs(vertical.y)+abs(vertical.z))
    }
    private fun finite(v:Float,fallback:Float=0f)=if(v.isFinite())v else fallback
    fun trajectory(input:Throw,tiltX:Float=0f,tiltY:Float=0f,
                   initial:Rotation=Rotation()):List<Sample>{
        val force=finite(input.force,1f).coerceIn(.6f,1.5f)
        val rawX=finite(input.dx,.7f).coerceIn(-1e6f,1e6f)
        val rawY=finite(input.dy,-.35f).coerceIn(-1e6f,1e6f)
        val len=hypot(rawX,rawY)
        val dx=if(len<.001f).8944272f else rawX/len
        val dy=if(len<.001f)-.4472136f else rawY/len
        var q=initial.norm()
        var pos=Vec(0f,0f,support(q));var vel=Vec(dx*force*1.9f,dy*force*1.3f,force*1.25f)
        var omega=Vec(-dy*force*13f,dx*force*15f,force*7f)
        val dt=1f/120f
        val frames=ArrayList<Sample>(181)
        val gravity=Vec(finite(tiltX).coerceIn(-1f,1f)*.28f,finite(tiltY).coerceIn(-1f,1f)*.28f,-8f)
        repeat(133){
            // z is clearance above the floor, not height of a fixed cube centre.
            frames.add(Sample(pos.x.coerceIn(-.28f,.28f),pos.y.coerceIn(-.12f,.12f),(pos.z-support(q)).coerceIn(0f,.25f),omega.length(),q))
            vel+=gravity*dt
            pos+=vel*dt;q=q.step(omega,dt)
            // Resolve vertex/plane penetration and contact impulses with angular
            // response. Tangential friction is bounded by the normal impulse.
            repeat(4){for(plane in planes){
                val n=plane.normal
                var r=q.rotate(corners[0]);var lowest=r.dot(n)
                for(i in 1 until corners.size){val candidate=q.rotate(corners[i]);val depth=candidate.dot(n);if(depth<lowest){r=candidate;lowest=depth}}
                val depth=plane.offset-(pos+r).dot(n)
                if(depth>0f){
                    pos+=n*depth
                    val contact=vel+omega.cross(r)
                    val vn=contact.dot(n)
                    if(vn<0f){
                        val rn=r.cross(n)
                        val j=-(1f+if(vn<-.25f).43f else 0f)*vn/(1f+INV_I*rn.dot(rn))
                        val impulse=n*j
                        vel+=impulse;omega+=r.cross(impulse)*INV_I
                        val tangent=contact-n*vn;val speed=tangent.length()
                        if(speed>.0001f){
                            val t=tangent*(1f/speed);val rt=r.cross(t)
                            val jt=minOf(.48f*j,speed/(1f+INV_I*rt.dot(rt)))
                            val friction=t*(-jt)
                            vel+=friction;omega+=r.cross(friction)*INV_I
                        }
                    }
                }
            }}
            vel=vel*.996f;omega=omega*.991f
        }
        // One continuous, damped settle from the last simulated pose. Do not
        // blend a still-spinning sequence of poses toward the committed result.
        val start=frames.last()
        for(i in 1..48){
            val t=i/48f;val smooth=t*t*(3f-2f*t);val remain=1f-smooth
            frames.add(Sample(start.x*remain,start.y*remain,start.z*remain,start.spin*remain,
                start.rotation.blend(Rotation(),smooth)))
        }
        return frames
    }
    fun sample(path:List<Sample>,fraction:Float):Sample{
        val t=fraction.coerceIn(0f,1f)*(path.size-1);val i=t.toInt();val a=path[i];val b=path[(i+1).coerceAtMost(path.lastIndex)]
        val f=t-i;fun mix(x:Float,y:Float)=x+(y-x)*f
        return Sample(mix(a.x,b.x),mix(a.y,b.y),mix(a.z,b.z),mix(a.spin,b.spin),a.rotation.blend(b.rotation,f))
    }
}
