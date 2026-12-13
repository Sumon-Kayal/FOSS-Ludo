// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import kotlin.random.Random

/** Shared immutable deterministic particle geometry for Canvas and OpenGL. */
internal class VictoryParticleField {
    val count=40
    private val palette=intArrayOf(0xFFE9B72C.toInt(),0xFFDC393E.toInt(),0xFF24985B.toInt(),0xFF2876CB.toInt())
    private val random=Random(42)
    private val xs=FloatArray(count){random.nextFloat()}
    private val ys=FloatArray(count){random.nextFloat()}
    private val drift=FloatArray(count){random.nextFloat()-.5f}
    fun x(i:Int,progress:Float)=xs[i]+drift[i]*progress*.15f
    fun y(i:Int,progress:Float)=ys[i]*.68f+.30f*progress*progress
    fun angle(i:Int,progress:Float)=i*37f+progress*180f
    fun colour(i:Int)=palette[i%palette.size]
}
