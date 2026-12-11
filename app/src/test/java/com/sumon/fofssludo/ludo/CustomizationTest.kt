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
    @Test fun setupRetainsOnlyPreviousTwoPlayerColourPair(){
        for(first in E.Colour.entries){
            val opposite=E.Colour.entries[(first.ordinal+2)%4]
            assertEquals(opposite,E.setupSecondColour(first,null))
            for(players in 3..4){
                assertEquals(opposite,E.setupSecondColour(first,E.newGame(players,4,colour=first)))
            }
            for(second in E.Colour.entries.filter{it!=first}){
                val previous=E.newGame(2,4,colour=first,secondColour=second)
                assertEquals(second,E.setupSecondColour(first,previous))
                assertEquals(E.Colour.entries[(second.ordinal+2)%4],E.setupSecondColour(second,previous))
            }
        }
    }
    @Test fun everyDistinctTwoPlayerColourPairWorksForLocalAndAI(){
        for(first in E.Colour.entries)for(second in E.Colour.entries.filter{it!=first}){
            for(variant in E.Variant.entries)for(tokens in listOf(2,4)){
                val st=E.newGame(2,tokens,variant,colour=first,secondColour=second)
                assertEquals(listOf(first,second),st.colours)
                assertTrue(E.valid(st))
                assertFalse(E.valid(st.copy(colours=listOf(first,first))))
                for(bots in listOf(false,true)){
                    val session=LudoSession(LudoSession.Snapshot(st,versusBots=bots))
                    session.commitRoll(6)
                    assertEquals((0 until tokens).toList(),session.legalMoves())
                    session.move(tokens-1)
                    assertTrue(E.valid(session.state))
                    val next=LudoSession(LudoSession.Snapshot(st.copy(turn=1),versusBots=bots))
                    next.commitRoll(6)
                    if(bots)assertTrue(next.botMove() in next.legalMoves())
                    val snapshot=next.snapshot
                    assertEquals(snapshot,LudoSave.decode(LudoSave.encode(snapshot)))
                }
            }
        }
    }
    @Test fun stackBadgesCountActualSharedCellsAndLeaveEveryPawnTouchable(){
        val st=E.newGame(2,4,colour=E.Colour.RED,secondColour=E.Colour.GREEN)
            .copy(positions=listOf(listOf(13,13,-1,-1),listOf(0,-1,-1,-1)))
        val badges=BoardGeometry.stackBadges(st)
        assertEquals(listOf(BoardGeometry.point(E.Colour.RED,0,13,4) to 3),badges)
        val spots=BoardGeometry.spots(st,listOf(0,1))
        spots.filter{it.movable}.forEach{assertEquals(it,BoardGeometry.hit(spots,it.centre.x,it.centre.y))}
        spots.filter{!it.movable}.forEach{assertNull(BoardGeometry.hit(spots,it.centre.x,it.centre.y))}
    }
    @Test fun keyboardSelectionCyclesOnlyThroughLegalPawns(){
        val legal=listOf(3,1)
        assertNull(BoardGeometry.keyboardToken(emptyList(),1))
        assertEquals(1,BoardGeometry.keyboardToken(legal,null))
        assertEquals(1,BoardGeometry.keyboardToken(legal,2))
        assertEquals(3,BoardGeometry.keyboardToken(legal,1,1))
        assertEquals(1,BoardGeometry.keyboardToken(legal,3,1))
        assertEquals(3,BoardGeometry.keyboardToken(legal,1,-1))
        assertEquals(2,BoardGeometry.keyboardToken(listOf(2),2,1))
        assertEquals(3,BoardGeometry.keyboardToken(listOf(3),1))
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
