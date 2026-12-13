// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import com.sumon.fossludo.ui.DiceProjection
import com.sumon.fossludo.ui.TrayPhysics
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class OptimizationTest{
    @Test fun countdownPausesAndRestoresWithoutTimeLoss(){
        var now=0L
        val clock=TurnClock{now}
        clock.start("a",15);now=5000
        assertEquals(10000L,clock.remaining())
        clock.pause();now=9000;assertEquals(10000L,clock.remaining())
        clock.start("a",15);now=10000;assertEquals(9000L,clock.remaining())
        val restored=TurnClock{now};restored.restore(clock.key,clock.remaining());now=20000
        assertEquals(9000L,restored.remaining());restored.start("a",15);now=30000
        assertEquals(0L,restored.remaining())
        restored.start("b",30);assertEquals(30000L,restored.remaining())
        restored.clear();assertEquals("",restored.key);assertEquals(0L,restored.remaining())
    }
    @Test fun libgdxMatrixUsesCorrectQuaternionComponentOrder(){
        val p=DiceProjection()
        val q=TrayPhysics.Rotation(.41f,-.23f,.67f,.54f).norm()
        p.prepare(1,q)
        val v=q.rotate(TrayPhysics.Vec(.3f,-.6f,.8f))
        val cy=v.y*cos(-.18f)-v.z*sin(-.18f)
        val cz=v.y*sin(-.18f)+v.z*cos(-.18f)
        p.transform(.3f,-.6f,.8f)
        assertEquals(v.x*cos(.22f)+cz*sin(.22f),p.x,.00001f)
        assertEquals(cy,p.y,.00001f)
        assertEquals(-v.x*sin(.22f)+cz*cos(.22f),p.z,.00001f)
    }
    @Test fun projectionMatchesPreviousQuaternionRenderer(){
        fun rx(p:TrayPhysics.Vec,a:Float)=TrayPhysics.Vec(p.x,p.y*cos(a)-p.z*sin(a),p.y*sin(a)+p.z*cos(a))
        fun ry(p:TrayPhysics.Vec,a:Float)=TrayPhysics.Vec(p.x*cos(a)+p.z*sin(a),p.y,-p.x*sin(a)+p.z*cos(a))
        val projection=DiceProjection()
        val half=(PI/2).toFloat()
        val samples=TrayPhysics.trajectory(TrayPhysics.Throw(1.2f,.5f,-.7f))
        for(target in 1..6)for(i in samples.indices step 9){
            val q=samples[i].rotation;projection.prepare(target,q)
            for(x in listOf(-1f,0f,.48f,1f))for(y in listOf(-1f,.13f,1f))for(z in listOf(-1f,1f)){
                val p=TrayPhysics.Vec(x,y,z)
                val base=when(target){2->ry(p,-half);5->ry(p,half);3->rx(p,half);4->rx(p,-half);6->ry(p,2*half);else->p}
                val expected=ry(rx(q.rotate(base),-.18f),.22f)
                projection.transform(x,y,z)
                assertEquals(expected.x,projection.x,.00001f);assertEquals(expected.y,projection.y,.00001f);assertEquals(expected.z,projection.z,.00001f)
                projection.project(x,y,z,100f,80f,20f)
                val scale=5f/(5f-expected.z)
                assertEquals(100f+expected.x*20f*scale,projection.x,.0001f)
                assertEquals(80f+expected.y*20f*scale,projection.y,.0001f)
            }
        }
    }
}
