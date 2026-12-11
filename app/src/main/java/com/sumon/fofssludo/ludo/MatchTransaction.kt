// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

/** A candidate is never published before storage acknowledges its exact snapshot. */
class MatchTransaction(initial:Record?=null) {
    data class Record(val snapshot:LudoSession.Snapshot,val stats:LifetimeStats,val saved:List<LudoSession.Snapshot> = emptyList()){
        /** Protect names in unfinished legacy slots even before their first write. */
        fun reservedProfileKeys():Set<String> = (listOf(snapshot)+saved)
            .filter{it.state.winner<0}.flatMap{AdvancedStats.profileKeys(it)}.toSet()
    }
    var committed=initial
        private set
    var pending:Record?=null
        private set

    fun submit(snapshot:LudoSession.Snapshot,stats:LifetimeStats,write:(Record)->Boolean):Boolean {
        check(pending==null){"Retry the pending transaction first"}
        val prior=committed
        val saved=prior?.saved.orEmpty().filter{it.matchId!=snapshot.matchId}.toMutableList()
        val old=prior?.snapshot
        if(old!=null&&old.matchId!=snapshot.matchId&&old.state.winner<0)saved.add(old)
        require(saved.size<=7){"No free save slot"}
        pending=Record(snapshot,stats.record(snapshot),saved.toList())
        return retry(write)
    }
    fun deleteSaved(id:String,write:(Record)->Boolean):Boolean{
        check(pending==null)
        val current=checkNotNull(committed)
        pending=current.copy(saved=current.saved.filter{it.matchId!=id})
        return retry(write)
    }
    /** Replace the whole record (including saved slots) without recording a match again. */
    fun replace(record:Record,write:(Record)->Boolean):Boolean{
        check(pending==null)
        pending=record
        return retry(write)
    }
    fun resetStatistics(write:(Record)->Boolean):Boolean{
        val current=checkNotNull(committed)
        return replace(current.copy(stats=current.stats.reset(current.snapshot)),write)
    }
    fun retry(write:(Record)->Boolean):Boolean {
        val candidate=pending?:return true
        if(!write(candidate))return false
        committed=candidate
        pending=null
        return true
    }
}
