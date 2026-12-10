package com.sumon.fofssludo.carrom

import com.sumon.fofssludo.carrom.CarromEngine as E

/** Single-thread-owned controller. Never expose its mutable state to a worker. */
class CarromSession(saved:E.Snapshot?=null){
    private var board=if(saved==null)E.board() else requireNotNull(E.restore(saved))
    private var active:E.Shot?=null
    private var beforeShot:E.Snapshot?=null
    var lastEvent:E.Event?=null
        private set
    val rolling get()=active!=null
    val over get()=board.over
    val turn get()=board.turn
    fun boardCopy()=board.deepCopy()
    fun visibleBodies()=(active?.bodies?:board.bodies).map{it.copy()}
    fun position(x:Double):Boolean{
        if(rolling||over)return false
        return E.freeX(board,x)?.let{E.place(board,it)}?:false
    }
    fun fire(aim:E.Aim):Boolean{
        if(rolling||over)return false
        val save=E.snapshot(board)
        active=E.shoot(board,aim)?:return false
        beforeShot=save;lastEvent=null
        return true
    }
    /** Advance fixed steps; the returned events can drive sound and haptics. */
    data class Frame(val impacts:Int,val cushions:Int,val drops:List<E.Drop>,val result:E.Event?)
    fun advance(steps:Int):Frame{
        require(steps in 0..300)
        val drops=mutableListOf<E.Drop>();var hits=0;var cushions=0
        repeat(steps){
            val s=active?:return Frame(hits,cushions,drops,null)
            val more=E.step(s);hits+=s.hits;cushions+=s.cushions;drops+=s.drops
            if(!more){
                val event=E.resolve(board,s);lastEvent=event;active=null;beforeShot=null
                return Frame(hits,cushions,drops,event)
            }
        }
        return Frame(hits,cushions,drops,null)
    }
    /** Saves the previous resting state if interrupted mid-shot, as upstream did. */
    fun save():E.Snapshot?=if(over)null else beforeShot?:E.snapshot(board)
}
