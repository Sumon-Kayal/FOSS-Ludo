// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import kotlin.math.hypot
import kotlin.math.max

/** Cosmetic gesture mapping only. No dice result or RNG is accepted. */
internal object DiceInput{
    /** null means a normal accessible click. Velocity is pixels/second. */
    fun gesture(dx:Float,dy:Float,heldMillis:Long,vx:Float,vy:Float,width:Float,density:Float):TrayPhysics.Throw?{
        val distance=hypot(dx,dy)
        val held=heldMillis.coerceIn(0,1200)
        val slop=12f*density.coerceAtLeast(.1f)
        if(distance<slop&&held<300)return null
        val extent=max(1f,width)
        if(distance<slop)return TrayPhysics.Throw((.65f+held/1600f).coerceIn(.6f,1.5f))
        val speed=hypot(vx,vy)/extent
        val force=(.6f+distance/extent*.35f+speed.coerceIn(0f,6f)*.12f+held/6000f).coerceIn(.6f,1.5f)
        // Prefer release direction for a real flick, otherwise total displacement.
        return if(speed>.5f)TrayPhysics.Throw(force,vx,vy) else TrayPhysics.Throw(force,dx,dy)
    }
    /** Android display rotation constants are 0,1,2,3. Return screen right/down. */
    fun screenX(x:Float,y:Float,rotation:Int)=when(rotation){1->-y;2->x;3->y;else->-x}
    fun screenY(x:Float,y:Float,rotation:Int)=when(rotation){1->-x;2->-y;3->x;else->y}
    fun shake(g:Float,x:Float,y:Float):TrayPhysics.Throw{
        val force=(.8f+(g-2.5f)*.28f).coerceIn(.6f,1.5f)
        return if(hypot(x,y)<.2f)TrayPhysics.Throw(force) else TrayPhysics.Throw(force,x,y)
    }
}
