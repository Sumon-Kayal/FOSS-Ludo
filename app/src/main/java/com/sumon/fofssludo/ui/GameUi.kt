// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import com.caverock.androidsvg.SVG
import com.sumon.fofssludo.R

enum class GameTheme(val labelRes:Int,val background:Int,val surface:Int,val text:Int,val muted:Int,val accent:Int) {
    LIGHT(R.string.theme_light,0xFFFAF8EF.toInt(),0xFFFFFFFF.toInt(),0xFF172338.toInt(),0xFF526174.toInt(),0xFF2859A7.toInt()),
    DARK(R.string.theme_dark,0xFF172338.toInt(),0xFF29384F.toInt(),0xFFF8FAFF.toInt(),0xFFBDC9DB.toInt(),0xFF2859A7.toInt()),
    WOOD(R.string.theme_wood,0xFFB58D60.toInt(),0xFFFFF1D8.toInt(),0xFF302318.toInt(),0xFF5D4836.toInt(),0xFF704625.toInt()),
    FELT(R.string.theme_felt,0xFFC5DEC9.toInt(),0xFFEAF4E8.toInt(),0xFF17382A.toInt(),0xFF405B4D.toInt(),0xFF246D4D.toInt())
}
class SvgAssetCache(private val context:Context) {
    private val pictures=mutableMapOf<String,Picture?>()
    private val icons=mutableMapOf<Pair<String,Int>,android.graphics.Bitmap>()
    fun icon(path:String,size:Int,tint:Int):Drawable?{
        val p=picture(path)?:return null
        if(size<=0||p.width<=0||p.height<=0)return null
        val bitmap=icons.getOrPut(path to size){
            android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888).also{
                val scale=minOf(size.toFloat()/p.width,size.toFloat()/p.height)
                val w=p.width*scale;val h=p.height*scale
                Canvas(it).drawPicture(p,RectF((size-w)/2,(size-h)/2,(size+w)/2,(size+h)/2))
            }
        }
        return android.graphics.drawable.BitmapDrawable(context.resources,bitmap).apply{
            setTint(tint);setBounds(0,0,size,size)
        }
    }
    fun picture(path:String):Picture? {
        if(!pictures.containsKey(path)) pictures[path]=runCatching {
            SVG.getFromAsset(context.assets,"svg/"+path).renderToPicture()
        }.getOrNull()
        return pictures[path]
    }
}
class SvgView(context:Context,private val cache:SvgAssetCache):View(context) {
    var asset:String="" 
        set(value){if(field!=value){field=value;invalidate()}}
    init { importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val p=cache.picture(asset)?:return
        if(p.width<=0||p.height<=0||width<=0||height<=0)return
        val scale=minOf(width.toFloat()/p.width,height.toFloat()/p.height)
        val w=p.width*scale;val h=p.height*scale
        canvas.drawPicture(p,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2))
    }
}
fun GameTheme.boardAsset():String=if(this==GameTheme.LIGHT)"board/ludo_board.svg"
    else "board/ludo_board_"+name.lowercase(java.util.Locale.ROOT)+".svg"

fun rounded(fill:Int,radius:Float,stroke:Int?=null):GradientDrawable=GradientDrawable().apply{
    setColor(fill);cornerRadius=radius
    if(stroke!=null)setStroke(2,stroke)
}
fun buttonBackground(fill:Int,radius:Float):Drawable=RippleDrawable(
    ColorStateList.valueOf(0x33FFFFFF),rounded(fill,radius),rounded(Color.WHITE,radius))
