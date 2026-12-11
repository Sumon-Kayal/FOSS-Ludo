// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

/** Cumulative completed-match statistics. Persist alongside the match, atomically. */
data class LifetimeStats(val matches:Long=0,val humanWins:Long=0,val aiWins:Long=0,
                         val rolls:Long=0,val captures:Long=0,val bestRolls:Int=0,
                         val lastMatchId:String="") {
    fun record(s:LudoSession.Snapshot):LifetimeStats {
        if(s.state.winner<0||s.matchId==lastMatchId)return this
        val human=s.state.winner !in s.botSeats
        val r=s.state.rolls
        return copy(matches=matches+1,humanWins=humanWins+if(human)1 else 0,
            aiWins=aiWins+if(human)0 else 1,rolls=rolls+r,
            captures=captures+s.captures.sumOf{it.toLong()},
            bestRolls=if(r>0&&(bestRolls==0||r<bestRolls))r else bestRolls,lastMatchId=s.matchId)
    }
}
