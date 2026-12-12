// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

/** A candidate is never published before storage acknowledges its exact snapshot. */
class MatchTransaction(initial:Record?=null) {
    data class Record(val snapshot:LudoSession.Snapshot,val stats:LifetimeStats,val saved:List<LudoSession.Snapshot> = emptyList()){
        /** Protect names in unfinished legacy slots even before their first write. */
        fun reservedProfileKeys():Set<String> = (listOf(snapshot)+saved)
            .filter{it.state.winner<0}.flatMap{AdvancedStats.profileKeys(it)}.toSet()
    }
    enum class Operation { SUBMIT, DELETE, REPLACE, RESET }
    var pendingOperation:Operation?=null
        private set
    var committed=initial
        private set
    var pending:Record?=null
        private set

    fun stageSubmit(snapshot:LudoSession.Snapshot,stats:LifetimeStats) {
        check(pending==null){"Retry the pending transaction first"}
        val prior=committed
        val saved=prior?.saved.orEmpty().filter{it.matchId!=snapshot.matchId}.toMutableList()
        val old=prior?.snapshot
        if(old!=null&&old.matchId!=snapshot.matchId&&old.state.winner<0)saved.add(old)
        require(saved.size<=7){"No free save slot"}
        pending=Record(snapshot,stats.record(snapshot),saved.toList())
        pendingOperation=Operation.SUBMIT
    }
    fun submit(snapshot:LudoSession.Snapshot,stats:LifetimeStats,write:(Record)->Boolean):Boolean {stageSubmit(snapshot,stats);return retry(write)}
    fun stageDelete(id:String){
        check(pending==null)
        val current=checkNotNull(committed)
        pending=current.copy(saved=current.saved.filter{it.matchId!=id})
        pendingOperation=Operation.DELETE
    }
    fun deleteSaved(id:String,write:(Record)->Boolean):Boolean{stageDelete(id);return retry(write)}
    /** Replace the whole record (including saved slots) without recording a match again. */
    fun stageReplace(record:Record){
        check(pending==null)
        pending=record
        pendingOperation=Operation.REPLACE
    }
    fun replace(record:Record,write:(Record)->Boolean):Boolean{stageReplace(record);return retry(write)}
    fun stageReset(){val current=checkNotNull(committed);stageReplace(current.copy(stats=current.stats.reset(current.snapshot)));pendingOperation=Operation.RESET}
    fun resetStatistics(write:(Record)->Boolean):Boolean{stageReset();return retry(write)}
    /** The UI owner acknowledges the exact staged record after background I/O. */
    fun acknowledge(candidate:Record){check(pending===candidate);committed=candidate;pending=null;pendingOperation=null}
    fun retry(write:(Record)->Boolean):Boolean {
        val candidate=pending?:return true
        if(!write(candidate))return false
        acknowledge(candidate)
        return true
    }
}
