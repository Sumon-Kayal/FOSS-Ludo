// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import org.junit.Assert.*
import org.junit.Test
import com.sumon.fossludo.ludo.LudoEngine as E

class AsyncTransactionTest {
    @Test fun stagedRollCannotBePublishedUntilExactAcknowledgement(){
        val original=MatchTransaction.Record(LudoSession.Snapshot(E.newGame(2,2)),LifetimeStats())
        val tx=MatchTransaction(original)
        val roll=LudoSession(original.snapshot).apply{commitRoll(6)}
        tx.stageSubmit(roll.snapshot,original.stats)
        val candidate=checkNotNull(tx.pending)
        assertSame(original,tx.committed)
        assertTrue(runCatching{tx.stageSubmit(roll.snapshot,original.stats)}.isFailure)
        assertTrue(runCatching{tx.acknowledge(candidate.copy())}.isFailure)
        assertFalse(tx.retry{false})
        assertSame(candidate,tx.pending)
        tx.acknowledge(candidate)
        assertSame(candidate,tx.committed)
        assertNull(tx.pending)
    }
    @Test fun stagedImportAndDeletionDoNotReplaceCommittedUntilSuccess(){
        val active=LudoSession.Snapshot(E.newGame(2,2))
        val saved=LudoSession.Snapshot(E.newGame(2,4))
        val original=MatchTransaction.Record(active,LifetimeStats(),listOf(saved))
        val tx=MatchTransaction(original)
        tx.stageDelete(saved.matchId)
        assertSame(original,tx.committed)
        assertFalse(tx.retry{false})
        assertTrue(tx.retry{true})
        assertTrue(tx.committed!!.saved.isEmpty())
        tx.stageReplace(original)
        assertTrue(tx.committed!!.saved.isEmpty())
        tx.acknowledge(checkNotNull(tx.pending))
        assertSame(original,tx.committed)
    }
}
