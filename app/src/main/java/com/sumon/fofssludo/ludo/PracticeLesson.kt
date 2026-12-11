// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.ludo.LudoEngine as E

/** Scripted exercises deliberately separate from live game randomness/persistence. */
class PracticeLesson {
    enum class Topic { ENTRY, MOVE, CAPTURE, SAFE, HOME, BLOCKADE, THREE_SIXES }
    data class Exercise(val topic:Topic,val initial:E.State,val face:Int)
    companion object {
        private fun board(red:List<Int>,yellow:List<Int>,blocks:Boolean=false,sixes:Int=0)=
            E.newGame(2,2,rules=E.HouseRules(blockades=blocks)).copy(positions=listOf(red,yellow),sixes=sixes)
        val exercises=listOf(
            Exercise(Topic.ENTRY,board(listOf(-1,-1),listOf(-1,-1)),6),
            Exercise(Topic.MOVE,board(listOf(0,-1),listOf(-1,-1)),3),
            Exercise(Topic.CAPTURE,board(listOf(3,-1),listOf(30,-1)),1),
            Exercise(Topic.SAFE,board(listOf(7,-1),listOf(34,-1)),1),
            Exercise(Topic.HOME,board(listOf(55,-1),listOf(-1,-1)),1),
            Exercise(Topic.BLOCKADE,board(listOf(3,-1),listOf(30,30),true),1),
            Exercise(Topic.THREE_SIXES,board(listOf(0,-1),listOf(-1,-1),sixes=2),6))
    }
    var index=0
        private set
    val exercise get()=exercises[index]
    var state=exercise.initial
        private set
    var revealed=false
        private set
    var solved=false
        private set
    val face get()=if(revealed)exercise.face else 0
    val legal get()=if(revealed&&!solved)E.legalTokens(state,face) else emptyList()
    val canPass get()=revealed&&!solved&&E.dead(state,face)!=null
    fun reveal(){if(!solved)revealed=true}
    fun move(token:Int):Boolean{
        if(token !in legal)return false
        state=checkNotNull(E.play(state,token,face)).state
        solved=true
        return true
    }
    fun pass():Boolean{
        if(!canPass)return false
        state=E.pass(state,face);solved=true;return true
    }
    fun next():Boolean{
        if(!solved||index==exercises.lastIndex)return false
        index++;reset();return true
    }
    fun reset(){state=exercise.initial;revealed=false;solved=false}
}
