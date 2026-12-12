// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import com.sumon.fossludo.R

enum class PawnStyle(val labelRes:Int){
    CLASSIC(R.string.pawn_classic), WOODEN(R.string.pawn_wooden), ROYAL(R.string.pawn_royal),
    COIN(R.string.pawn_coin), PIN(R.string.pawn_pin), GEM(R.string.pawn_gem),
    MINIMAL(R.string.pawn_minimal), NEON(R.string.pawn_neon)
}
enum class DiceMaterial(val labelRes:Int,val face:Int,val pip:Int){
    IVORY(R.string.dice_ivory,0xFFFFF6DA.toInt(),0xFF27251F.toInt()),
    EBONY(R.string.dice_ebony,0xFF222B3B.toInt(),0xFFF5FAFF.toInt()),
    WOOD(R.string.dice_wood,0xFFC58D52.toInt(),0xFF382010.toInt()),
    GOLD(R.string.dice_gold,0xFFEBC052.toInt(),0xFF563407.toInt()),
    RUBY(R.string.dice_ruby,0xFFC41D40.toInt(),0xFFFFFFFF.toInt()),
    SAPPHIRE(R.string.dice_sapphire,0xFF2458C4.toInt(),0xFFFFFFFF.toInt()),
    EMERALD(R.string.dice_emerald,0xFF13815A.toInt(),0xFFFFFFFF.toInt()),
    NEON(R.string.dice_neon,0xFF111827.toInt(),0xFF39E9F5.toInt())
}
enum class TableBackground(val labelRes:Int,val asset:String?){
    AUTO(R.string.background_auto,null), LIGHT(R.string.background_light,"light"),
    DARK(R.string.background_dark,"dark"), WOOD(R.string.background_wood,"wood"), FELT(R.string.background_felt,"felt");
    fun path(theme:GameTheme)="backgrounds/"+(asset?:when(theme){
        GameTheme.WOOD,GameTheme.ROSEWOOD->"wood"
        GameTheme.FELT,GameTheme.CASINO->"felt"
        else->if(theme.darkUi)"dark" else "light"
    })+".svg"
}
enum class RenderQuality(val labelRes:Int){
    AUTO(R.string.quality_auto), ECONOMY(R.string.quality_economy),
    BALANCED(R.string.quality_balanced), HIGH(R.string.quality_high);
    fun flat(lowRam:Boolean)=this==ECONOMY||(this==AUTO&&lowRam)
}
enum class SoundPack(val labelRes:Int){CLASSIC(R.string.sound_classic),WOODEN(R.string.sound_wooden),SILENT(R.string.sound_silent)}
internal inline fun <reified T:Enum<T>> choice(value:String?,fallback:T):T=
    enumValues<T>().firstOrNull{it.name==value}?:fallback

enum class AppChrome(val labelRes:Int){
    BOARD(R.string.background_auto),SYSTEM(R.string.system_appearance),LIGHT(R.string.theme_light),DARK(R.string.theme_dark);
    fun resolve(board:GameTheme,night:Boolean)=when(this){
        BOARD->board
        SYSTEM->if(night)GameTheme.DARK else GameTheme.LIGHT
        LIGHT->GameTheme.LIGHT
        DARK->GameTheme.DARK
    }
}
