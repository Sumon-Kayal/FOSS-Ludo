// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import android.app.Activity
import android.os.Build
import android.provider.Settings
import android.animation.ValueAnimator
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

/** Optional, skippable entrance over an already constructed home screen.
 * Never delays loading a save or relies on the gameplay callback handler.
 */
class StartupIntro(private val activity:Activity,private val underlying:View,cache:SvgAssetCache,
                   theme:GameTheme,scale:Float){
    private fun dp(n:Int)=(n*activity.resources.displayMetrics.density+.5f).toInt()
    private val parent=activity.findViewById<FrameLayout>(android.R.id.content)
    private val previousAccessibility=underlying.importantForAccessibility
    private val overlay=FrameLayout(activity).apply{
        setBackgroundColor(theme.background)
        isClickable=true
        setOnClickListener{dismiss()}
        // Keep touch dismissal, but expose only the labelled Skip button
        // as the accessible and keyboard-focusable dismissal action.
        isFocusable=false
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val stack=LinearLayout(activity).apply{
        orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
        setPadding(dp(16),dp(16),dp(16),dp(16))
    }
    private val logo=SvgView(activity,cache).apply{asset="branding/app_icon.svg";scaleX=.72f;scaleY=.72f;alpha=0f}
    private val name=TextView(activity).apply{
        text=activity.getString(com.sumon.fofssludo.R.string.app_name);textSize=28f
        gravity=Gravity.CENTER;setTextColor(theme.text);alpha=0f
    }
    private val skip=Button(activity).apply{
        setText(com.sumon.fofssludo.R.string.skip_intro);isAllCaps=false
        minHeight=dp(48);setTextColor(theme.text)
        background=buttonBackground(theme.surface,dp(14).toFloat())
        setOnClickListener{dismiss()}
    }
    private val speed=scale.coerceIn(.65f,1.5f)
    private val finish=Runnable{
        if(visible)overlay.animate().alpha(0f).setDuration((180*speed).toLong()).withEndAction{dismiss()}.start()
    }
    var visible=false
        private set
    fun show(){
        if(visible||underlying.parent==null||!animationsEnabled(activity))return
        visible=true
        underlying.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val compact=activity.resources.configuration.screenHeightDp<420||activity.resources.configuration.fontScale>1.3f
        val size=if(compact)72 else 112
        stack.addView(logo,LinearLayout.LayoutParams(dp(size),dp(size)))
        stack.addView(name,LinearLayout.LayoutParams(-1,-2))
        stack.addView(skip,LinearLayout.LayoutParams(-2,-2))
        overlay.addView(stack,FrameLayout.LayoutParams(-1,-2,Gravity.CENTER))
        parent.addView(overlay,FrameLayout.LayoutParams(-1,-1))
        skip.requestFocus()
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration((360*speed).toLong()).start()
        name.animate().alpha(1f).setDuration((320*speed).toLong()).start()
        overlay.postDelayed(finish,(600*speed).toLong())
    }
    companion object{
        fun animationsEnabled(activity:Activity):Boolean =
            if(Build.VERSION.SDK_INT>=26)ValueAnimator.areAnimatorsEnabled()
            else runCatching{Settings.Global.getFloat(activity.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f}.getOrDefault(false)
    }
    fun dismiss(){
        if(!visible)return
        visible=false
        overlay.removeCallbacks(finish)
        logo.animate().cancel();name.animate().cancel()
        overlay.animate().withEndAction(null).cancel()
        (overlay.parent as? ViewGroup)?.removeView(overlay)
        underlying.importantForAccessibility=previousAccessibility
    }
}
