// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.ludo.LudoEngine as E
import com.sumon.fofssludo.ui.TrayPhysics
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random
import kotlin.math.abs

class AdvancedGameplayTest {
    @Test fun rankingsContinueAndSkipFinishedSeats(){
        val start=E.newGame(3,2,mode=E.Mode.RANKED).copy(positions=listOf(listOf(56,55),listOf(56,55),listOf(-1,-1)))
        val first=E.play(start,1,1)!!.state
        assertEquals(-1,first.winner);assertEquals(listOf(0),first.order);assertEquals(1,first.turn);assertTrue(E.valid(first))
        val second=E.play(first,1,1)!!.state
        assertEquals(0,second.winner);assertEquals(listOf(0,1,2),second.order);assertTrue(E.valid(second))
    }
    @Test fun partnersNeverCaptureOrBlockEachOther(){
        val s=E.newGame(4,2,rules=E.HouseRules(blockades=true),mode=E.Mode.TEAMS)
            .copy(positions=listOf(listOf(30,-1),listOf(-1,-1),listOf(5,5),listOf(-1,-1)))
        val moved=E.play(s,0,1)!!
        assertTrue(moved.captured.isEmpty());assertEquals(listOf(5,5),moved.state.positions[2])
        val finish=s.copy(positions=listOf(listOf(56,55),listOf(-1,-1),listOf(56,56),listOf(-1,-1)),order=listOf(2))
        val win=E.play(finish,1,1)!!.state
        assertEquals(listOf(0,2),E.winners(win));assertTrue(E.valid(win))
    }
    @Test fun newModesCompleteAndSurviveSaveRestore(){
        for(mode in listOf(E.Mode.RANKED,E.Mode.TEAMS))repeat(4){seed->
            val random=Random(seed)
            var session=LudoSession(LudoSession.Snapshot(E.newGame(4,2,mode=mode),timerSeconds=30))
            repeat(5000){i->
                if(session.state.winner>=0)return@repeat
                session.commitRoll(random.nextInt(1,7))
                if(i%19==0)session=LudoSession(checkNotNull(LudoSave.decode(LudoSave.encode(session.snapshot))))
                if(session.dead()!=null)session.pass() else session.move(checkNotNull(E.think(session.state,session.pending,E.Level.MEDIUM,random)))
                assertTrue(E.valid(session.state))
            }
            assertTrue(session.state.winner>=0)
        }
    }
    @Test fun timerPassDoesNotInventRoll(){
        val s=LudoSession(LudoSession.Snapshot(E.newGame(2,2),timerSeconds=15))
        s.skipUnrolled();assertEquals(1,s.state.turn);assertEquals(0,s.state.rolls);assertEquals(0,s.snapshot.faces.sum())
        assertEquals(s.snapshot,LudoSave.decode(LudoSave.encode(s.snapshot)))
    }
    @Test fun slotsSwitchAtomicallyAndKeepPendingFace(){
        val a=LudoSession(LudoSession.Snapshot(E.newGame(2,2)));a.commitRoll(6)
        val tx=MatchTransaction(MatchTransaction.Record(a.snapshot,LifetimeStats()))
        val b=LudoSession.Snapshot(E.newGame(3,2))
        assertFalse(tx.submit(b,tx.committed!!.stats){false})
        assertEquals(a.snapshot,tx.committed!!.snapshot)
        assertTrue(tx.retry{true})
        assertEquals(listOf(a.snapshot),tx.committed!!.saved)
        val record=MatchStore.decode(MatchStore.encode(tx.committed!!))
        assertEquals(tx.committed,record)
        assertTrue(tx.submit(a.snapshot,record.stats){true})
        assertEquals(6,tx.committed!!.snapshot.pending)
        assertEquals(listOf(b),tx.committed!!.saved)
        assertTrue(tx.deleteSaved(b.matchId){true})
        assertTrue(tx.committed!!.saved.isEmpty())
    }
    @Test fun angularSolverStaysNormalizedAndSettles(){
        for(force in listOf(.6f,1f,1.5f)){
            val path=TrayPhysics.trajectory(TrayPhysics.Throw(force,1f,-1f))
            assertTrue(path.any{abs(it.rotation.x)>.1f&&abs(it.rotation.y)>.1f})
            for(f in path){val q=f.rotation;assertEquals(1f,q.w*q.w+q.x*q.x+q.y*q.y+q.z*q.z,.001f)}
            val last=path.last().rotation;assertEquals(1f,abs(last.w),.001f);assertEquals(0f,last.x,.001f)
        }
    }
}
