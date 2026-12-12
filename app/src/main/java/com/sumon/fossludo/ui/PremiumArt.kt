// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View

/** Bounded, asset-free gradients and reusable native drawing for the PDF visual refinement. */
internal object PremiumArt {
    fun card(fill:Int,radius:Float,stroke:Int?=null):Drawable{
        val surface=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(fill,tone(fill,.90f))).apply{
            cornerRadius=radius
            stroke?.let{setStroke(2,it)}
        }
        return RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),surface,rounded(Color.WHITE,radius))
    }
    fun tone(colour:Int,factor:Float)=Color.rgb((Color.red(colour)*factor).toInt().coerceIn(0,255),
        (Color.green(colour)*factor).toInt().coerceIn(0,255),(Color.blue(colour)*factor).toInt().coerceIn(0,255))
}

/** Shared by gameplay and gallery; all non-classic pawn geometry is mathematical. */
internal class PawnArt {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val shaders=object:LinkedHashMap<Pair<Int,PawnStyle>,Shader>(16,.75f,true){
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<Pair<Int,PawnStyle>,Shader>?)=size>32
    }
    private fun shader(colour:Int,style:PawnStyle):Shader=shaders.getOrPut(colour to style){
        if(style==PawnStyle.WOODEN)LinearGradient(-.8f,-.8f,.8f,.8f,intArrayOf(PremiumArt.tone(colour,1.35f),0xFF81522B.toInt(),colour),null,Shader.TileMode.CLAMP)
        else RadialGradient(-.3f,-.4f,1.5f,intArrayOf(PremiumArt.tone(colour,1.55f),colour,PremiumArt.tone(colour,.50f)),floatArrayOf(0f,.52f,1f),Shader.TileMode.CLAMP)
    }
    fun draw(canvas:Canvas,x:Float,y:Float,r:Float,colour:Int,style:PawnStyle){
        if(r<=0f)return
        canvas.save();canvas.translate(x,y);canvas.scale(r,r)
        val p=paint;p.shader=null;p.style=Paint.Style.FILL;p.color=0x66000000
        canvas.drawOval(-.86f,.52f,.86f,1f,p)
        p.color=0xFF161C25.toInt();canvas.drawCircle(0f,0f,.94f,p)
        p.color=colour
        when(style){
            PawnStyle.PIN->{p.shader=shader(colour,style);path.rewind();path.moveTo(0f,.96f);path.lineTo(-.72f,0f);path.lineTo(.72f,0f);path.close();canvas.drawPath(path,p);canvas.drawCircle(0f,-.18f,.72f,p)}
            PawnStyle.GEM->{p.shader=shader(colour,style);path.rewind();path.moveTo(0f,-.9f);path.lineTo(.9f,0f);path.lineTo(0f,.9f);path.lineTo(-.9f,0f);path.close();canvas.drawPath(path,p);p.shader=null;p.color=0x88FFFFFF.toInt();p.strokeWidth=.06f;canvas.drawLine(0f,-.75f,0f,.75f,p)}
            PawnStyle.NEON->{p.style=Paint.Style.STROKE;p.strokeWidth=.29f;canvas.drawCircle(0f,0f,.76f,p);p.color=0xAAFFFFFF.toInt();p.strokeWidth=.055f;canvas.drawCircle(0f,0f,.76f,p)}
            else->{
                if(style!=PawnStyle.MINIMAL)p.shader=shader(colour,style)
                canvas.drawCircle(0f,0f,.85f,p);p.shader=null
                if(style==PawnStyle.ROYAL||style==PawnStyle.COIN){
                    p.color=0xFFF8D780.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=.12f;canvas.drawCircle(0f,0f,.57f,p);p.style=Paint.Style.FILL
                    if(style==PawnStyle.ROYAL){path.rewind();path.moveTo(-.4f,-.28f);path.lineTo(-.15f,-.04f);path.lineTo(0f,-.39f);path.lineTo(.15f,-.04f);path.lineTo(.4f,-.28f);path.lineTo(.28f,.28f);path.lineTo(-.28f,.28f);path.close();canvas.drawPath(path,p)}
                }
                if(style==PawnStyle.WOODEN){p.color=0x66FFFFFF;p.strokeWidth=.07f;for(i in -1..1)canvas.drawLine(-.45f,i*.22f-.16f,.45f,i*.22f+.16f,p)}
            }
        }
        p.shader=null;p.style=Paint.Style.FILL;canvas.restore()
    }
}
internal class PremiumSample(context:Context,private val pawn:PawnStyle?=null,private val dice:DiceMaterial?=null):View(context){
    private val renderer=PawnArt()
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val r=minOf(width,height)*.36f
        if(r<=0f)return
        val x=width/2f;val y=height/2f
        pawn?.let{renderer.draw(c,x,y,r,0xFFDC393E.toInt(),it);return}
        val d=dice?:return
        p.color=d.face;c.drawRoundRect(x-r,y-r,x+r,y+r,r*.22f,r*.22f,p)
        p.color=d.pip
        for(i in -1..1)for(j in -1..1)if(i==0&&j==0||i!=0&&j!=0)c.drawCircle(x+i*r*.48f,y+j*r*.48f,r*.14f,p)
    }
}
