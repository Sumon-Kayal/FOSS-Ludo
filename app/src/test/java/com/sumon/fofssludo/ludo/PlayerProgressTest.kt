// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo
import org.junit.Assert.*
import org.junit.Test
import com.sumon.fofssludo.ludo.LudoEngine as E

class PlayerProgressTest {
    @Test fun seatsAndCounters(){
        val s=LudoSession(LudoSession.Snapshot(E.newGame(3,2),names=listOf("A","B","C"),botSeats=setOf(2)))
        assertFalse(s.isBot);assertTrue(s.isBotSeat(2));s.commitRoll(6)
        assertEquals(listOf(1,0,0),s.snapshot.seatRolls)
        val restored=LudoSession(s.snapshot);restored.move(0)
        assertEquals(listOf(1,0,0),restored.snapshot.seatRolls)
    }
    @Test fun completedMatchRecordedOnce(){
        val st=E.newGame(2,2).copy(positions=listOf(listOf(56,56),listOf(-1,-1)),winner=0,rolls=42)
        val snap=LudoSession.Snapshot(st,captures=listOf(3,2),matchId="one")
        val stats=LifetimeStats().record(snap)
        assertEquals(1L,stats.matches);assertEquals(1L,stats.humanWins);assertEquals(42L,stats.rolls)
        assertEquals(5L,stats.captures);assertEquals(stats,stats.record(snap))
    }
    @Test fun incompleteMatchNotCounted(){
        assertEquals(LifetimeStats(),LifetimeStats().record(LudoSession.Snapshot(E.newGame(2,2))))
    }
}
