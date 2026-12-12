// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/** Best-effort sound effects; missing audio must never affect the rules. */
class GameAudio(context:Context) {
    private val pool=SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids=mutableMapOf<String,Int>()
    private val ready=mutableSetOf<Int>()
    private var released=false
    init {
        pool.setOnLoadCompleteListener{_,id,status->if(!released&&status==0)ready.add(id)}
        val paths=mapOf("roll" to "boardgame-pack/dieShuffle1.ogg",
            "land" to "boardgame-pack/dieThrow1.ogg",
            "step" to "boardgame-pack/chipsCollide1.ogg",
            "capture" to "impact-sounds/impactGeneric_light_000.ogg",
            "win" to "interface-sounds/confirmation_001.ogg",
            "click" to "interface-sounds/click_001.ogg",
            "wood_land" to "boardgame-pack/dieThrow2.ogg",
            "wood_capture" to "impact-sounds/impactPlank_medium_000.ogg",
            "wood_step" to "boardgame-pack/chipsCollide1.ogg")
        for((key,path) in paths)runCatching{
            context.assets.openFd("audio/kenney/"+path).use{ids[key]=pool.load(it,1)}
        }
    }
    fun play(key:String,volume:Float=.7f,wooden:Boolean=false){val id=(if(wooden)ids["wood_"+key]?:ids[key] else ids[key])?:return;if(!released&&id in ready)pool.play(id,volume.coerceIn(0f,1f),volume.coerceIn(0f,1f),1,0,if(wooden).85f else 1f)}
    fun pause(){if(!released)pool.autoPause()}
    fun release(){if(!released){released=true;pool.release();ready.clear()}}
}
