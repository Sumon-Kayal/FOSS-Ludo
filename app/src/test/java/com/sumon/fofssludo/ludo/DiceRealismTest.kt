// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.ui.DiceInput
import com.sumon.fofssludo.ui.DiceProjection
import com.sumon.fofssludo.ui.TrayPhysics
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class DiceRealismTest{
    @Test fun previousFaceIsPreservedAtStartAndCommittedFaceAtEnd(){
        val normals=listOf(TrayPhysics.Vec(0f,0f,1f),TrayPhysics.Vec(1f,0f,0f),TrayPhysics.Vec(0f,1f,0f),
            TrayPhysics.Vec(0f,-1f,0f),TrayPhysics.Vec(-1f,0f,0f),TrayPhysics.Vec(0f,0f,-1f))
        val projection=DiceProjection()
        for(previous in 1..6)for(target in 1..6){
            val initial=TrayPhysics.relativeStart(previous,target)
            val path=TrayPhysics.trajectory(TrayPhysics.Throw(),initial=initial)
            assertEquals(181,path.size)
            projection.prepare(target,path.first().rotation)
            fun front()=normals.indices.maxBy{n->val v=normals[n];projection.depth(v.x,v.y,v.z)}+1
            assertEquals(previous,front())
            projection.prepare(target,path.last().rotation)
            assertEquals(target,front())
            assertEquals(0f,path.last().z,.0001f)
        }
    }
    @Test fun finalSettleIsMonotonicAndFinite(){
        for(force in listOf(.6f,1f,1.5f)){
            val path=TrayPhysics.trajectory(TrayPhysics.Throw(force,-1f,.7f),.5f,-.5f)
            val settle=path.drop(132)
            fun distance(q:TrayPhysics.Rotation)=1f-abs(q.w)
            for((a,b) in settle.zipWithNext()){
                assertTrue(abs(b.x)<=abs(a.x)+.0001f)
                assertTrue(abs(b.y)<=abs(a.y)+.0001f)
                assertTrue(b.z<=a.z+.0001f)
                assertTrue(distance(b.rotation)<=distance(a.rotation)+.0001f)
            }
        }
        val path=TrayPhysics.trajectory(TrayPhysics.Throw(Float.NaN,Float.POSITIVE_INFINITY,0f),Float.NaN,Float.POSITIVE_INFINITY)
        assertTrue(path.all{it.x.isFinite()&&it.y.isFinite()&&it.z.isFinite()&&it.rotation.w.isFinite()})
    }
    @Test fun gesturesUseVelocityAndHoldWithoutChangingTap(){
        assertNull(DiceInput.gesture(2f,1f,100,0f,0f,100f,1f))
        val hold=checkNotNull(DiceInput.gesture(0f,0f,900,0f,0f,100f,1f))
        assertTrue(hold.force>1f)
        val slow=checkNotNull(DiceInput.gesture(30f,0f,400,10f,0f,100f,1f))
        val fast=checkNotNull(DiceInput.gesture(30f,0f,100,500f,0f,100f,1f))
        assertTrue(fast.force>slow.force)
        assertTrue(checkNotNull(DiceInput.gesture(30f,0f,100,-500f,0f,100f,1f)).dx<0f)
    }
    @Test fun rotationAndShakeStrengthUseScreenCoordinates(){
        assertEquals(-2f,DiceInput.screenX(2f,3f,0),0f)
        assertEquals(3f,DiceInput.screenY(2f,3f,0),0f)
        assertEquals(-3f,DiceInput.screenX(2f,3f,1),0f)
        assertEquals(-2f,DiceInput.screenY(2f,3f,1),0f)
        assertEquals(2f,DiceInput.screenX(2f,3f,2),0f)
        assertEquals(-3f,DiceInput.screenY(2f,3f,2),0f)
        assertEquals(3f,DiceInput.screenX(2f,3f,3),0f)
        assertEquals(2f,DiceInput.screenY(2f,3f,3),0f)
        assertTrue(DiceInput.shake(4f,1f,0f).force>DiceInput.shake(2.6f,1f,0f).force)
    }
    @Test fun perspectiveHidesFacesBehindTheirPlane(){
        val p=DiceProjection()
        assertFalse(p.isVisible(.19f));assertFalse(p.isVisible(-1f));assertTrue(p.isVisible(.21f));assertTrue(p.isVisible(1f))
    }
}
