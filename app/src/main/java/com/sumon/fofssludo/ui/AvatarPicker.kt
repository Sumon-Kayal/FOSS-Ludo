// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.*
import com.sumon.fofssludo.R
import com.sumon.fofssludo.ludo.LudoEngine
import com.sumon.fofssludo.ludo.PlayerAvatar

/** Local preset picker; preview follows the actual selected seat colour. */
class AvatarPicker(context:Context,cache:SvgAssetCache,private val seat:Int,initial:PlayerAvatar):LinearLayout(context){
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    private val art=SvgView(context,cache).apply{importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
    private val options=PlayerAvatar.entries
    private val spinner=Spinner(context)
    val selectedAvatar get()=options[spinner.selectedItemPosition.coerceIn(0,options.lastIndex)]
    var colour=LudoEngine.Colour.RED
        set(value){field=value;refresh()}
    init{
        orientation=VERTICAL
        addView(TextView(context).apply{text=context.getString(R.string.player_avatar,seat+1)})
        val line=LinearLayout(context).apply{orientation=HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        line.addView(art,LayoutParams(dp(48),dp(48)))
        spinner.adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,options.map{context.getString(label(it))})
        spinner.minimumHeight=dp(48)
        spinner.setSelection(initial.ordinal)
        spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){refresh()}
            override fun onNothingSelected(parent:AdapterView<*>?){refresh()}
        }
        line.addView(spinner,LayoutParams(0,-2,1f))
        addView(line,LayoutParams(-1,-2))
        refresh()
    }
    fun choose(avatar:PlayerAvatar){spinner.setSelection(avatar.ordinal);refresh()}
    private fun refresh(){
        val avatar=selectedAvatar
        art.asset=avatar.asset(colour)
        spinner.contentDescription=context.getString(R.string.player_avatar_selection,seat+1,context.getString(label(avatar)))
    }
    private fun label(avatar:PlayerAvatar)=when(avatar){
        PlayerAvatar.AUTO->R.string.avatar_auto
        PlayerAvatar.STAR->R.string.avatar_star
        PlayerAvatar.ROBOT->R.string.avatar_robot
        PlayerAvatar.CAT->R.string.avatar_cat
        PlayerAvatar.FOX->R.string.avatar_fox
        PlayerAvatar.OWL->R.string.avatar_owl
        PlayerAvatar.PANDA->R.string.avatar_panda
        PlayerAvatar.CROWN->R.string.avatar_crown
        PlayerAvatar.ROCKET->R.string.avatar_rocket
        PlayerAvatar.LEAF->R.string.avatar_leaf
        PlayerAvatar.MOON->R.string.avatar_moon
        PlayerAvatar.DICE->R.string.avatar_dice
        PlayerAvatar.SHIELD->R.string.avatar_shield
    }
}
