// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Finite, deterministic celebratory particles; never affects game state. */
internal class VictoryParticles(context:Context,private val animate:Boolean,private val scale:Float,
    private val field:VictoryParticleField=VictoryParticleField()):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var gpuReady=false
        set(value){if(field!=value){field=value;invalidate()}}
    var onProgress:((Float)->Unit)?=null
    private var progress=1f
    private var animator:ValueAnimator?=null
    init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        progress=if(animate&&ValueAnimator.areAnimatorsEnabled())0f else 1f
        onProgress?.invoke(progress)
        if(animate&&ValueAnimator.areAnimatorsEnabled()){
            animator=ValueAnimator.ofFloat(0f,1f).apply{
                duration=(900*scale.coerceIn(.65f,1.5f)).toLong()
                addUpdateListener{progress=it.animatedValue as Float;onProgress?.invoke(progress);invalidate()}
                start()
            }
        }
    }
    override fun onDetachedFromWindow(){animator?.cancel();animator=null;super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val size=resources.displayMetrics.density*3f
        if(gpuReady)return
        for(i in 0 until field.count){
            val px=field.x(i,progress)*width
            val py=field.y(i,progress)*height
            p.color=field.colour(i)
            c.save();c.rotate(field.angle(i,progress),px,py)
            c.drawRect(px-size,py-size*.6f,px+size,py+size*.6f,p);c.restore()
        }
    }
}
