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
    fun show(initial:AppearanceSelection,page:((LinearLayout,LinearLayout?,()->Unit)->Unit)?=null,onApply:(AppearanceSelection)->Unit){
        val b=builder();val ctx=b.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        val preview=FrameLayout(ctx).apply{contentDescription=context.getString(R.string.appearance_preview)}
        val dicePreview=DiceMotionView(ctx,cache).apply{isEnabled=false;flat=true;showFace(5)}
        val previewRow=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL}
        previewRow.addView(preview,LinearLayout.LayoutParams(0,dp(160),1f))
        previewRow.addView(dicePreview,LinearLayout.LayoutParams(dp(84),dp(84)))
        val previewPanel=LinearLayout(ctx).apply{
            orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(4),dp(8),dp(4))
            addView(TextView(ctx).apply{setText(R.string.appearance_preview);textSize=16f;setAccessibilityHeading(true)})
            addView(previewRow)
        }
        val config=context.resources.configuration
        val pinPreview=page!=null&&config.screenHeightDp>=720&&config.screenWidthDp>=360&&config.fontScale<=1.3f
        if(!pinPreview)content.addView(previewPanel)
        var selection=initial
        var category=0
        var shown:AppearanceSelection?=null
        var boardPreview:LudoBoardView?=null
        val categories=listOf(R.string.board_theme,R.string.pawn_style,R.string.dice_material,R.string.table_background)
        val tabs=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
        val gallery=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
        content.addView(tabs);content.addView(gallery)
        fun current()=selection
        fun refresh(){
            val value=current()
            if(value==shown)return
            if(shown?.theme!=value.theme||shown?.background!=value.background||boardPreview==null){
                preview.removeAllViews()
                boardPreview=LudoBoardView(ctx,value.theme,value.background).apply{
                    showSymbols=value.theme==GameTheme.CONTRAST;animateHints=false
                    isEnabled=false;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    update(LudoEngine.newGame(4,4),emptyList())
                }
                preview.addView(checkNotNull(boardPreview),FrameLayout.LayoutParams(-1,-1))
            }
            boardPreview?.pawnStyle=value.pawn
            dicePreview.material=value.dice
            shown=value
        }
        fun selected(index:Int)=when(category){0->index==selection.theme.ordinal;1->index==selection.pawn.ordinal;2->index==selection.dice.ordinal;else->index==selection.background.ordinal}
        fun renderGallery(){
            // Preserve keyboard focus by logical index, not by a detached view instance.
            val focusedTab=tabs.findFocus()?.tag as? Int
            val focusedCard=gallery.findFocus()?.tag as? Int
            var restoreFocus:View?=null
            tabs.removeAllViews();gallery.removeAllViews()
            for(group in categories.indices.chunked(2)){
                val row=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
                for(i in group)row.addView(Button(ctx).apply{
                    tag=i;setText(categories[i]);isAllCaps=false;minHeight=dp(48);isSelected=i==category
                    if(focusedTab==i)restoreFocus=this
                    if(i==category){background=PremiumArt.card(0xFF246B4E.toInt(),dp(10).toFloat());setTextColor(android.graphics.Color.WHITE)}
                    setOnClickListener{category=i;renderGallery()}
                },LinearLayout.LayoutParams(0,-2,1f))
                tabs.addView(row)
            }
            val labels=when(category){0->GameTheme.entries.map{it.labelRes};1->PawnStyle.entries.map{it.labelRes};2->DiceMaterial.entries.map{it.labelRes};else->TableBackground.entries.map{it.labelRes}}
            val columns=if(context.resources.configuration.fontScale>1.3f||context.resources.configuration.screenWidthDp<340)1 else 2
            for(group in labels.indices.chunked(columns)){
                val row=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
                for(i in group){
                    val chosen=selected(i)
                    val card=LinearLayout(ctx).apply{
                        orientation=LinearLayout.VERTICAL;gravity=android.view.Gravity.CENTER_HORIZONTAL
                        setPadding(dp(8),dp(8),dp(8),dp(8))
                        background=PremiumArt.card(if(chosen)0xFF246B4E.toInt() else 0xFF26374C.toInt(),dp(12).toFloat(),if(chosen)0xFFF8D780.toInt() else null)
                        tag=i;isFocusable=true;isClickable=true;isSelected=chosen;contentDescription=context.getString(labels[i])
                        if(focusedCard==i&&focusedTab==null)restoreFocus=this
                    }
                    val art:View=when(category){
                        0->SvgView(ctx,cache).apply{asset=GameTheme.entries[i].boardAsset()}
                        1->if(PawnStyle.entries[i]==PawnStyle.CLASSIC)SvgView(ctx,cache).apply{asset="tokens/red_flat.svg"} else PremiumSample(ctx,pawn=PawnStyle.entries[i])
                        2->PremiumSample(ctx,dice=DiceMaterial.entries[i])
                        else->SvgView(ctx,cache).apply{asset=TableBackground.entries[i].path(selection.theme)}
                    }
                    art.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    card.addView(art,LinearLayout.LayoutParams(-1,dp(76)))
                    card.addView(TextView(ctx).apply{
                        text=(if(chosen)"✓ " else "")+context.getString(labels[i]);gravity=android.view.Gravity.CENTER
                        setTextColor(android.graphics.Color.WHITE);textSize=14f;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    },LinearLayout.LayoutParams(-1,-2))
                    card.setOnClickListener{
                        selection=when(category){0->selection.copy(theme=GameTheme.entries[i]);1->selection.copy(pawn=PawnStyle.entries[i]);2->selection.copy(dice=DiceMaterial.entries[i]);else->selection.copy(background=TableBackground.entries[i])}
                        refresh();renderGallery()
                    }
                    row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
                }
                gallery.addView(row)
            }
            restoreFocus?.requestFocus()
        }
        fun choose(value:AppearanceSelection){selection=value;refresh();renderGallery()}
        renderGallery()
        fun action(id:Int,run:()->Unit)=Button(ctx).apply{setText(id);isAllCaps=false;minimumHeight=dp(48);setOnClickListener{run()}}
        content.addView(action(R.string.cosmetic_random){choose(AppearanceSelection(GameTheme.entries.random(),PawnStyle.entries.random(),DiceMaterial.entries.random(),TableBackground.entries.random()))})
        content.addView(action(R.string.cosmetic_default){choose(AppearanceSelection())})
        content.addView(TextView(ctx).apply{setText(R.string.cosmetic_save_preset);textSize=16f;setTypeface(null,android.graphics.Typeface.BOLD);setAccessibilityHeading(true);setPadding(0,dp(12),0,dp(4))})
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
        if(page!=null)page(content,previewPanel.takeIf{pinPreview}){onApply(current())}
        else{
            val d=present(b.setTitle(R.string.appearance).setView(ScrollView(ctx).apply{addView(content)})
                .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save){_,_->onApply(current())})
            d.window?.setLayout(-1,-1)
        }
    }
}
