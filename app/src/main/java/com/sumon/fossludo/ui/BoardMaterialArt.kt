// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.sin

/** Small deterministic material tiles. Geometry and hit-testing are never altered. */
internal class BoardMaterialArt(theme:GameTheme){
    private val kind=when(theme){
        GameTheme.WOOD,GameTheme.ROSEWOOD,GameTheme.VINTAGE->0
        GameTheme.MARBLE->1
        GameTheme.FELT,GameTheme.CASINO->2
        else->-1
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shader by lazy{if(kind<0)null else BitmapShader(tile(kind),Shader.TileMode.MIRROR,Shader.TileMode.MIRROR)}
    fun draw(canvas:Canvas,area:RectF){
        val material=shader?:return
        paint.shader=material
        canvas.drawRect(area,paint)
    }
    private companion object{
        private const val SIDE=128
        private val tiles=arrayOfNulls<Bitmap>(3)
        @Synchronized private fun tile(kind:Int):Bitmap{
            tiles[kind]?.let{return it}
            val pixels=IntArray(SIDE*SIDE)
            for(y in 0 until SIDE)for(x in 0 until SIDE){
                val n=sin(x*12.9898+y*78.233)
                val v=when(kind){
                    0->sin(y*.33+sin(x*.045)*1.4+n*.22)*.8
                    1->1.0-2.0*abs(sin(x*.055+y*.071+sin(y*.085)*1.7)).coerceIn(0.0,1.0)
                    else->(sin(x*1.57)*sin(y*1.57)*.7+n*.3)
                }
                val alpha=(abs(v)*22).toInt().coerceIn(0,22)
                pixels[y*SIDE+x]=if(v>=0)Color.argb(alpha,255,255,255) else Color.argb(alpha,0,0,0)
            }
            return Bitmap.createBitmap(pixels,SIDE,SIDE,Bitmap.Config.ARGB_8888).also{tiles[kind]=it}
        }
    }
}
