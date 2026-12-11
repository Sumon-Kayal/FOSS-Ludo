// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import com.sumon.fofssludo.ludo.LudoEngine as E

class StabilityTest {
    @Test fun invalidTapCannotSelectAdjacentLegalToken(){
        val blocked=BoardGeometry.Spot(1,0,BoardGeometry.Point(2f,2f),.25f,false)
        val legal=BoardGeometry.Spot(0,0,BoardGeometry.Point(2.4f,2f),.25f,true)
        val spots=listOf(blocked,legal)
        assertNull(BoardGeometry.hit(spots,2f,2f))
        assertEquals(legal,BoardGeometry.hit(spots,2.4f,2f))
        assertNull(BoardGeometry.hit(spots,2.2f,2f))
        assertNull(BoardGeometry.hit(spots,3f,2f))
    }
    @Test fun cancelledSaveDoesNotPublishRollAndRetriesExactCandidate(){
        val initial=LudoSession.Snapshot(E.newGame(2,2))
        val tx=MatchTransaction(MatchTransaction.Record(initial,LifetimeStats()))
        val candidate=LudoSession(initial);candidate.commitRoll(6)
        assertFalse(tx.submit(candidate.snapshot,LifetimeStats()){false})
        assertEquals(0,tx.committed!!.snapshot.pending)
        val pending=tx.pending
        assertEquals(6,pending!!.snapshot.pending)
        assertTrue(tx.retry{assertEquals(pending,it);true})
        assertEquals(6,tx.committed!!.snapshot.pending)
        assertEquals(listOf(1,0),tx.committed!!.snapshot.seatRolls)
        assertNull(tx.pending)
    }
    @Test fun failedMovePreservesCommittedFaceAndStats(){
        val initial=LudoSession.Snapshot(E.newGame(2,2).copy(positions=listOf(listOf(56,55),listOf(-1,-1))))
        val s=LudoSession(initial);s.commitRoll(1)
        val tx=MatchTransaction(MatchTransaction.Record(s.snapshot,LifetimeStats()))
        val move=LudoSession(s.snapshot);move.move(1)
        assertFalse(tx.submit(move.snapshot,LifetimeStats()){false})
        assertEquals(1,tx.committed!!.snapshot.pending)
        assertEquals(0L,tx.committed!!.stats.matches)
        assertTrue(tx.retry{true})
        assertEquals(0,tx.committed!!.snapshot.pending)
        assertEquals(1L,tx.committed!!.stats.matches)
        assertTrue(tx.retry{error("No duplicate write")})
    }
    @Test fun roundTripRetainsPendingRollAndMixedSeats(){
        val s=LudoSession(LudoSession.Snapshot(E.newGame(3,4),names=listOf("A","B","C"),botSeats=setOf(2)))
        s.commitRoll(6)
        val r=MatchTransaction.Record(s.snapshot,LifetimeStats())
        assertEquals(r,MatchStore.decode(MatchStore.encode(r)))
    }
    @Test fun versionOneMigrationStableAndCorruptSaveRejected(){
        val s=LudoSession.Snapshot(E.newGame(2,2),pending=6,versusBots=true)
        val old=JSONObject(LudoSave.encode(s)).apply{put("version",1);remove("names");remove("botSeats");remove("seatRolls");remove("captures");remove("matchId")}.toString()
        val decoded=LudoSave.decode(old)!!
        assertEquals(decoded,LudoSave.decode(old))
        assertEquals(6,decoded.pending)
        assertEquals(setOf(1),decoded.botSeats)
        assertNull(LudoSave.decode("{broken"))
        assertNull(LudoSave.decode(JSONObject(old).put("pending",7).toString()))
    }
    @Test fun duplicateSubmissionRejectedWhileWritePending(){
        val s=LudoSession.Snapshot(E.newGame(2,2))
        val tx=MatchTransaction()
        assertFalse(tx.submit(s,LifetimeStats()){false})
        try{tx.submit(s,LifetimeStats()){true};fail("Expected pending write guard")}
        catch(_:IllegalStateException){}
    }
}
