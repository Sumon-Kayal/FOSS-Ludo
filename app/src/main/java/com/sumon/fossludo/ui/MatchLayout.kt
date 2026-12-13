// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

/** Window-dependent dimensions only: a turn, timer or action never changes board size. */
internal object MatchLayout {
    data class Plan(val boardSize:Int,val hudHeight:Int,val trayWidth:Int,val timerWidth:Int)
    /** Precision actions use the control pane width, not the entire split window. */
    fun precisionColumns(widthDp:Int,fontScale:Float,split:Boolean,wide:Boolean):Int{
        val available=if(split){
            val tableWeight=if(wide)1.65f else 1.2f
            ((widthDp-22).coerceAtLeast(1)/(1f+tableWeight)).toInt()
        }else (widthDp-12).coerceAtLeast(1)
        val perButton=(95*fontScale.coerceIn(1f,2.5f)).toInt()
        return when{
            available>=perButton*4&&fontScale<=1.2f->4
            available>=perButton*2->2
            else->1
        }
    }
    fun plan(widthDp:Int,heightDp:Int,fontScale:Float,split:Boolean,wide:Boolean,precision:Boolean):Plan{
        val scale=fontScale.coerceIn(1f,2.5f)
        val hud=(if(wide)86 else 74)+(36*(scale-1f)).toInt()
        val tray=if(wide)96 else if(widthDp<340)52 else 66
        val width=if(split)(widthDp*(if(wide).60f else .51f)).toInt()-22 else widthDp-12
        val reserve=if(split)2*hud+60 else 2*hud+180+(if(precision)56 else 0)+(54*(scale-1f)).toInt()
        val fit=heightDp-reserve
        // On short windows keep a usable board and let the surrounding pane scroll.
        val size=minOf(width.coerceAtLeast(1),maxOf(240,fit),680).coerceAtLeast(1)
        val timer=(72*scale).toInt().coerceAtMost((widthDp/3).coerceAtLeast(1))
        return Plan(size,hud,tray,timer)
    }
}
