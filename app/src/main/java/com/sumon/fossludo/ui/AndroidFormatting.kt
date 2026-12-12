// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

private fun Context.androidDp(value:Int)=(resources.displayMetrics.density*value+.5f).toInt()

/** Shared native preference/list presentation, independent of the board renderer. */
internal fun androidSeparator(context:Context,colour:Int)=View(context).apply{
    setBackgroundColor((colour and 0x00FFFFFF) or 0x24000000)
    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

internal fun androidSection(parent:LinearLayout,title:Int,theme:GameTheme){
    val context=parent.context
    if(parent.childCount>0)parent.addView(androidSeparator(context,theme.text),LinearLayout.LayoutParams(-1,context.androidDp(1)).apply{topMargin=context.androidDp(12)})
    parent.addView(TextView(context).apply{
        setText(title);textSize=16f;setTextColor(theme.text);setTypeface(null,android.graphics.Typeface.BOLD)
        setPadding(0,context.androidDp(12),0,context.androidDp(6));setAccessibilityHeading(true)
    })
}

internal fun androidListAction(context:Context,theme:GameTheme,cache:SvgAssetCache,title:String,art:String,subtitle:String?=null,enabled:Boolean=true,action:()->Unit):View{
    fun dp(value:Int)=context.androidDp(value)
    return LinearLayout(context).apply{
        orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
        minimumHeight=dp(56);setPadding(dp(12),dp(8),dp(12),dp(8))
        background=android.content.res.ColorStateList.valueOf(if(theme.darkUi)0x33FFFFFF else 0x22000000).let{ripple->
            android.graphics.drawable.RippleDrawable(ripple,rounded(theme.surface,dp(10).toFloat()),rounded(android.graphics.Color.WHITE,dp(10).toFloat()))
        }
        isEnabled=enabled;isClickable=enabled;isFocusable=enabled;alpha=if(enabled)1f else .55f
        contentDescription=listOfNotNull(title,subtitle).joinToString(". ")
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
        fun glyph(name:String)=ImageView(context).apply{
            setImageDrawable(cache.icon("ui/icons/$name.svg",dp(24),theme.text))
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(glyph(art),LinearLayout.LayoutParams(dp(32),dp(32)))
        val labels=LinearLayout(context).apply{
            orientation=LinearLayout.VERTICAL;setPaddingRelative(dp(12),0,dp(8),0)
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(TextView(context).apply{text=title;textSize=16f;setTextColor(theme.text)})
            if(subtitle!=null)addView(TextView(context).apply{text=subtitle;textSize=13f;setTextColor(theme.muted)})
        }
        addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        addView(glyph("forward"),LinearLayout.LayoutParams(dp(24),dp(24)))
        if(enabled)setOnClickListener{action()}
    }
}
