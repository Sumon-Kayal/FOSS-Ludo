// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

/** A candidate is never published before storage acknowledges its exact snapshot. */
class MatchTransaction(initial:Record?=null) {
    data class Record(val snapshot:LudoSession.Snapshot,val stats:LifetimeStats)
    var committed=initial
        private set
    var pending:Record?=null
        private set

    fun submit(snapshot:LudoSession.Snapshot,stats:LifetimeStats,write:(Record)->Boolean):Boolean {
        check(pending==null){"Retry the pending transaction first"}
        pending=Record(snapshot,stats.record(snapshot))
        return retry(write)
    }
    fun retry(write:(Record)->Boolean):Boolean {
        val candidate=pending?:return true
        if(!write(candidate))return false
        committed=candidate
        pending=null
        return true
    }
}
