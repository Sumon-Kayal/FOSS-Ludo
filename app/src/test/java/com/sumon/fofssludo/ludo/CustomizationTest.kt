package com.sumon.fofssludo.ludo
import org.junit.Assert.*
import org.junit.Test
import com.sumon.fofssludo.ludo.LudoEngine as E

class CustomizationTest {
    @Test fun colourRotationAndHouseRules(){
        for(c in E.Colour.entries)for(n in 2..4){
            val s=E.newGame(n,4,colour=c)
            assertEquals(c,s.colours.first());assertTrue(E.valid(s))
        }
        val st=E.newGame(2,2, E.Variant.CHOGAN,rules=E.HouseRules()).copy(
            positions=listOf(listOf(10,-1),listOf(40,-1)))
        val capture=E.play(st,0,4)!!
        assertEquals(1,capture.captured.size);assertFalse(capture.again)
        val snap=LudoSession.Snapshot(st,seatLevels=listOf(E.Level.EASY,E.Level.HARD),autoMove=true)
        assertEquals(snap,LudoSave.decode(LudoSave.encode(snap)))
    }
    @Test fun permanentMilestonesAndHistoryRoundTrip(){
        val s=LudoSession(LudoSession.Snapshot(E.newGame(2,2)))
        s.commitRoll(6)
        val stats=LifetimeStats().record(s.snapshot)
        assertTrue("first_roll" in stats.unlocked)
        assertTrue("first_roll" in stats.record(LudoSession.Snapshot(E.newGame(2,2))).unlocked)
        val done=s.snapshot.copy(state=s.state.copy(positions=listOf(listOf(56,56),listOf(-1,-1)),winner=0,rolls=10),pending=0)
        val result=stats.record(done)
        assertEquals(1L,result.faces[5]);assertEquals(1,result.history.size)
        assertEquals(result,result.record(done))
        val record=MatchTransaction.Record(done,result)
        assertEquals(record,MatchStore.decode(MatchStore.encode(record)))
    }
}
