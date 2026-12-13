// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.random.Random

/** Finite, deterministic celebratory particles; never affects game state. */
internal class VictoryParticles(context:Context,private val animate:Boolean,private val scale:Float):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val palette=intArrayOf(0xFFE9B72C.toInt(),0xFFDC393E.toInt(),0xFF24985B.toInt(),0xFF2876CB.toInt())
    private val random=Random(42)
    private val x=FloatArray(40){random.nextFloat()}
    private val y=FloatArray(40){random.nextFloat()}
    private val drift=FloatArray(40){random.nextFloat()-.5f}
    private var progress=1f
    private var animator:ValueAnimator?=null
    init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        if(animate&&ValueAnimator.areAnimatorsEnabled()){
            animator=ValueAnimator.ofFloat(0f,1f).apply{
                duration=(900*scale.coerceIn(.65f,1.5f)).toLong()
                addUpdateListener{progress=it.animatedValue as Float;invalidate()}
                start()
            }
        }
    }
    override fun onDetachedFromWindow(){animator?.cancel();animator=null;super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val size=resources.displayMetrics.density*3f
        for(i in x.indices){
            val px=(x[i]+drift[i]*progress*.15f)*width
            val py=(y[i]*.68f+.30f*progress*progress)*height
            p.color=palette[i%palette.size]
            c.save();c.rotate((i*37f+progress*180f),px,py)
            c.drawRect(px-size,py-size*.6f,px+size,py+size*.6f,p);c.restore()
        }
    }
}
