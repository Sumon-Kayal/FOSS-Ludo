// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import com.badlogic.gdx.math.Quaternion
import kotlin.math.cos
import kotlin.math.sin

/** Reusable linear transform for one frame. Input is a unit cube coordinate.
 * Compose the committed face orientation, relative quaternion and fixed camera.
 */
internal class DiceProjection{
    private val m=FloatArray(9)
    private val rotation=Quaternion()
    private val rotationMatrix=FloatArray(16)
    private val cameraCx=cos(-.18f);private val cameraSx=sin(-.18f)
    private val cameraCy=cos(.22f);private val cameraSy=sin(.22f)
    var x=0f;private set
    var y=0f;private set
    var z=0f;private set
    fun prepare(target:Int,q:TrayPhysics.Rotation){
        // libGDX uses (x,y,z,w) and column-major matrices. TrayPhysics supplies unit rotations.
        rotation.set(q.x,q.y,q.z,q.w).toMatrix(rotationMatrix)
        // Columns are transformed unit basis vectors. Fixed quarter turns are exact.
        for(i in 0..2){
            val a=if(i==0)1f else 0f;val b=if(i==1)1f else 0f;val c=if(i==2)1f else 0f
            val bx=when(target){2->-c;5->c;6->-a;else->a}
            val by=when(target){3->-c;4->c;else->b}
            val bz=when(target){2->a;5->-a;6->-c;3->b;4->-b;else->c}
            val qx=rotationMatrix[0]*bx+rotationMatrix[4]*by+rotationMatrix[8]*bz
            val qy=rotationMatrix[1]*bx+rotationMatrix[5]*by+rotationMatrix[9]*bz
            val qz=rotationMatrix[2]*bx+rotationMatrix[6]*by+rotationMatrix[10]*bz
            val py=qy*cameraCx-qz*cameraSx;val pz=qy*cameraSx+qz*cameraCx
            m[i]=qx*cameraCy+pz*cameraSy
            m[3+i]=py
            m[6+i]=-qx*cameraSy+pz*cameraCy
        }
    }
    fun transform(a:Float,b:Float,c:Float){
        x=m[0]*a+m[1]*b+m[2]*c
        y=m[3]*a+m[4]*b+m[5]*c
        z=depth(a,b,c)
    }
    fun depth(a:Float,b:Float,c:Float)=m[6]*a+m[7]*b+m[8]*c
    // Camera is five unit lengths away; a plane at unit normal distance is
    // visible only when the camera is on its outer side.
    fun isVisible(depth:Float)=depth>.2001f
    fun project(a:Float,b:Float,c:Float,cx:Float,cy:Float,size:Float){
        transform(a,b,c)
        val perspective=5f/(5f-z)
        x=cx+x*size*perspective;y=cy+y*size*perspective
    }
}
