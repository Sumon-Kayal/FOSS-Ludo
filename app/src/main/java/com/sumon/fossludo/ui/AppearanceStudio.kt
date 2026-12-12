// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.widget.*
import com.sumon.fossludo.R
import com.sumon.fossludo.ludo.LudoBoardView
import com.sumon.fossludo.ludo.LudoEngine

internal data class AppearanceSelection(val theme:GameTheme=GameTheme.LIGHT,val pawn:PawnStyle=PawnStyle.CLASSIC,
    val dice:DiceMaterial=DiceMaterial.IVORY,val background:TableBackground=TableBackground.AUTO){
    fun encode()=listOf(theme.name,pawn.name,dice.name,background.name).joinToString("|")
    companion object{
        fun decode(raw:String?):AppearanceSelection?{
            val parts=raw?.split('|')?:return null
            if(parts.size!=4)return null
            return AppearanceSelection(GameTheme.entries.firstOrNull{it.name==parts[0]}?:return null,
                PawnStyle.entries.firstOrNull{it.name==parts[1]}?:return null,
                DiceMaterial.entries.firstOrNull{it.name==parts[2]}?:return null,
                TableBackground.entries.firstOrNull{it.name==parts[3]}?:return null)
        }
    }
}

internal class AppearanceStudio(private val context:Context,private val cache:SvgAssetCache,
    private val prefs:SharedPreferences,private val builder:()->AlertDialog.Builder,
    private val present:(AlertDialog.Builder)->AlertDialog){
    private fun dp(n:Int)=(context.resources.displayMetrics.density*n+.5f).toInt()
    fun show(initial:AppearanceSelection,onApply:(AppearanceSelection)->Unit){
        val b=builder();val ctx=b.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        val preview=FrameLayout(ctx).apply{contentDescription=context.getString(R.string.appearance_preview)}
        content.addView(preview,LinearLayout.LayoutParams(-1,dp(240)))
        val dicePreview=DiceMotionView(ctx,cache).apply{isEnabled=false;flat=true;showFace(5)}
        content.addView(dicePreview,LinearLayout.LayoutParams(-1,dp(92)))
        fun select(title:Int,names:List<Int>,index:Int):Spinner{
            content.addView(TextView(ctx).apply{setText(title);textSize=16f})
            return Spinner(ctx).apply{
                adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,names.map{context.getString(it)})
                setSelection(index);contentDescription=context.getString(title);minimumHeight=dp(48);content.addView(this)
            }
        }
        val themes=select(R.string.board_theme,GameTheme.entries.map{it.labelRes},initial.theme.ordinal)
        val pawns=select(R.string.pawn_style,PawnStyle.entries.map{it.labelRes},initial.pawn.ordinal)
        val dice=select(R.string.dice_material,DiceMaterial.entries.map{it.labelRes},initial.dice.ordinal)
        val backgrounds=select(R.string.table_background,TableBackground.entries.map{it.labelRes},initial.background.ordinal)
        fun current()=AppearanceSelection(GameTheme.entries.getOrNull(themes.selectedItemPosition)?:initial.theme,PawnStyle.entries.getOrNull(pawns.selectedItemPosition)?:initial.pawn,DiceMaterial.entries.getOrNull(dice.selectedItemPosition)?:initial.dice,TableBackground.entries.getOrNull(backgrounds.selectedItemPosition)?:initial.background)
        var shown:AppearanceSelection?=null
        fun refresh(){
            val value=current();if(value==shown)return;shown=value
            preview.removeAllViews()
            preview.addView(LudoBoardView(ctx,value.theme,value.background).apply{
                pawnStyle=value.pawn;showSymbols=value.theme==GameTheme.CONTRAST;animateHints=false
                isEnabled=false;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                update(LudoEngine.newGame(4,4),emptyList())
            },FrameLayout.LayoutParams(-1,-1))
            dicePreview.material=value.dice
        }
        val listener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){refresh()}
        }
        listOf(themes,pawns,dice,backgrounds).forEach{it.onItemSelectedListener=listener}
        fun choose(value:AppearanceSelection){themes.setSelection(value.theme.ordinal);pawns.setSelection(value.pawn.ordinal);dice.setSelection(value.dice.ordinal);backgrounds.setSelection(value.background.ordinal);refresh()}
        fun action(id:Int,run:()->Unit)=Button(ctx).apply{setText(id);isAllCaps=false;minimumHeight=dp(48);setOnClickListener{run()}}
        content.addView(action(R.string.cosmetic_random){choose(AppearanceSelection(GameTheme.entries.random(),PawnStyle.entries.random(),DiceMaterial.entries.random(),TableBackground.entries.random()))})
        content.addView(action(R.string.cosmetic_default){choose(AppearanceSelection())})
        val slots=Spinner(ctx).apply{adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,(1..3).map{context.getString(R.string.preset_slot,it)});minimumHeight=dp(48);contentDescription=context.getString(R.string.cosmetic_save_preset)}
        content.addView(slots)
        fun presetKey()=if(slots.selectedItemPosition<=0)"appearancePreset" else "appearancePreset"+(slots.selectedItemPosition+1)
        val load=action(R.string.cosmetic_load_preset){AppearanceSelection.decode(prefs.getString(presetKey(),null))?.let{choose(it)}}
        fun refreshLoad(){load.isEnabled=AppearanceSelection.decode(prefs.getString(presetKey(),null))!=null}
        slots.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){refreshLoad()}
        }
        content.addView(action(R.string.cosmetic_save_preset){prefs.edit().putString(presetKey(),current().encode()).apply();refreshLoad()})
        content.addView(load);refreshLoad()
        refresh()
        val d=present(b.setTitle(R.string.appearance).setView(ScrollView(ctx).apply{addView(content)})
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save){_,_->onApply(current())})
        d.window?.setLayout(-1,-1)
    }
}
