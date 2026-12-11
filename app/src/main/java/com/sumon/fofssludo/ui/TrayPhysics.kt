// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import kotlin.math.*

/** Fixed-step bounded tray motion. A separate secure RNG owns the outcome. */
object TrayPhysics {
    data class Sample(val x:Float,val y:Float,val z:Float,val spin:Float)
    data class Throw(val force:Float=1f,val dx:Float=.7f,val dy:Float=-.35f)
    fun trajectory(input:Throw,tiltX:Float=0f,tiltY:Float=0f):List<Sample>{
        val force=input.force.coerceIn(.6f,1.5f)
        val length=hypot(input.dx,input.dy).coerceAtLeast(.001f)
        var vx=input.dx/length*force*1.9f
        var vy=input.dy/length*force*1.3f
        var vz=force*1.25f
        var x=0f;var y=0f;var z=0f;var spin=force*14f
        val dt=1f/120f
        val frames=ArrayList<Sample>(181)
        repeat(181){
            frames.add(Sample(x,y,z,spin))
            vx+=tiltX.coerceIn(-1f,1f)*.28f*dt
            vy+=tiltY.coerceIn(-1f,1f)*.28f*dt
            vz-=8f*dt
            x+=vx*dt;y+=vy*dt;z+=vz*dt
            if(abs(x)>.28f){x=x.coerceIn(-.28f,.28f);vx=-vx*.56f;spin*=.84f}
            if(abs(y)>.12f){y=y.coerceIn(-.12f,.12f);vy=-vy*.56f;spin*=.84f}
            if(z<0f){z=0f;vz=if(abs(vz)>.18f)-vz*.43f else 0f;vx*=.79f;vy*=.79f}
            val friction=if(z<.005f).965f else .994f
            vx*=friction;vy*=friction;spin*=.984f
        }
        // Smoothly settle on the committed orientation and central readable tray area.
        return frames.mapIndexed{i,f->
            val t=((i-132)/48f).coerceIn(0f,1f)
            val remain=1f-t*t*(3f-2f*t)
            Sample(f.x*remain,f.y*remain,f.z.coerceIn(0f,.25f)*remain,f.spin*remain)
        }
    }
    fun sample(path:List<Sample>,fraction:Float):Sample{
        val t=fraction.coerceIn(0f,1f)*(path.size-1)
        val i=t.toInt();val a=path[i];val b=path[(i+1).coerceAtMost(path.lastIndex)]
        val f=t-i
        fun mix(x:Float,y:Float)=x+(y-x)*f
        return Sample(mix(a.x,b.x),mix(a.y,b.y),mix(a.z,b.z),mix(a.spin,b.spin))
    }
}
