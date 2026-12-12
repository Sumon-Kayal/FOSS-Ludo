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
        assertEquals(MatchTransaction.Operation.SUBMIT,tx.pendingOperation)
        assertTrue(runCatching{tx.stageSubmit(roll.snapshot,original.stats)}.isFailure)
        assertTrue(runCatching{tx.acknowledge(candidate.copy())}.isFailure)
        assertFalse(tx.retry{false})
        assertSame(candidate,tx.pending)
        assertEquals(MatchTransaction.Operation.SUBMIT,tx.pendingOperation)
        tx.acknowledge(candidate)
        assertSame(candidate,tx.committed)
        assertNull(tx.pending)
        assertNull(tx.pendingOperation)
    }
    @Test fun stagedImportAndDeletionDoNotReplaceCommittedUntilSuccess(){
        val active=LudoSession.Snapshot(E.newGame(2,2))
        val saved=LudoSession.Snapshot(E.newGame(2,4))
        val original=MatchTransaction.Record(active,LifetimeStats(),listOf(saved))
        val tx=MatchTransaction(original)
        tx.stageDelete(saved.matchId)
        assertEquals(MatchTransaction.Operation.DELETE,tx.pendingOperation)
        assertSame(original,tx.committed)
        assertFalse(tx.retry{false})
        assertTrue(tx.retry{true})
        assertTrue(tx.committed!!.saved.isEmpty())
        tx.stageReplace(original)
        assertEquals(MatchTransaction.Operation.REPLACE,tx.pendingOperation)
        assertTrue(tx.committed!!.saved.isEmpty())
        tx.acknowledge(checkNotNull(tx.pending))
        assertSame(original,tx.committed)
    }
    @Test fun sameMatchIdImportWithDifferentBoardShapeRetainsReplacementKindThroughRetry(){
        val active=LudoSession(LudoSession.Snapshot(E.newGame(4,4,first=3))).apply{commitRoll(6)}.snapshot
        val original=MatchTransaction.Record(active,LifetimeStats())
        val replacement=MatchTransaction.Record(LudoSession.Snapshot(E.newGame(2,2)).copy(matchId=active.matchId),LifetimeStats())
        val tx=MatchTransaction(original)
        tx.stageReplace(replacement)
        assertEquals(MatchTransaction.Operation.REPLACE,tx.pendingOperation)
        assertFalse(tx.retry{false})
        assertEquals(MatchTransaction.Operation.REPLACE,tx.pendingOperation)
        assertSame(original,tx.committed)
        tx.acknowledge(checkNotNull(tx.pending))
        assertSame(replacement,tx.committed)
        assertNull(tx.pendingOperation)
        tx.stageReset()
        assertEquals(MatchTransaction.Operation.RESET,tx.pendingOperation)
    }
}
