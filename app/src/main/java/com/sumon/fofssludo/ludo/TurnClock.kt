// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

/** Countdown state independent of Android handlers and rendering.
 * One phase is keyed by match, roll count, seat and committed face.
 */
internal class TurnClock(private val now:()->Long){
    var key:String=""
        private set
    private var budget=0L
    private var started:Long?=null
    fun remaining():Long=started?.let{(budget-(now()-it).coerceAtLeast(0L)).coerceAtLeast(0L)}?:budget
    fun pause(){budget=remaining();started=null}
    fun restore(phase:String,remaining:Long){key=phase;budget=remaining.coerceAtLeast(0);started=null}
    fun clear()=restore("",0)
    /** Called only after an acknowledged transaction, including successful retry.
     * A committed face becoming unrolled advances the phase even at Int.MAX_VALUE.
     * Metadata-only writes and ordinary pause/recreation preserve the budget.
     */
    fun afterCommit(previous:LudoSession.Snapshot?,next:LudoSession.Snapshot){
        if(previous==null||previous.matchId!=next.matchId||previous.pending!=next.pending||
            previous.state.turn!=next.state.turn||previous.state.rolls!=next.state.rolls)clear()
    }
    fun start(phase:String,seconds:Int){
        require(seconds>0)
        if(key!=phase)restore(phase,seconds*1000L)
        if(started==null)started=now()
    }
}
