package com.sumon.fofssludo.ludo

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random
import kotlin.math.abs
import com.sumon.fofssludo.ludo.LudoEngine as E

class LudoEngineTest {
    @Test fun boardGeometry(){
        assertEquals(52,E.track.size);assertEquals(52,E.track.toSet().size)
        E.track.forEachIndexed{i,a->
            val b=E.track[(i+1)%52];assertTrue(abs(a.x-b.x)<=1&&abs(a.y-b.y)<=1&&a!=b)
        }
        val homes=E.Colour.entries.flatMap{c->(51..55).map{E.cell(c,it)}}
        assertEquals(20,homes.toSet().size);assertTrue(homes.none{it in E.track})
        E.Colour.entries.forEach{c->
            val a=E.cell(c,50)!!;val b=E.cell(c,51)!!
            assertEquals(1,abs(a.x-b.x)+abs(a.y-b.y));assertTrue(c.offset in E.safe)
        }
    }
    @Test fun entryAndThirdSix(){
        val s=E.newGame(2,2)
        assertEquals(listOf(E.Colour.RED,E.Colour.YELLOW),s.colours)
        assertEquals(E.Dead.NO_MOVE,E.dead(s,5))
        assertEquals(listOf(0),E.moves(s,6))
        val r=E.play(s,0,6)!!
        assertEquals(0,r.state.positions[0][0]);assertTrue(r.again)
        assertEquals(E.Dead.THREE_SIXES,E.dead(r.state.copy(sixes=2),6))
        assertNull(E.play(r.state.copy(sixes=2),0,6))
    }
    @Test fun captureAndHome(){
        val s=E.newGame(2,2).copy(positions=listOf(listOf(10,-1),listOf(40,-1)))
        val captured=E.play(s,0,4)!!
        assertEquals(1,captured.captured.size);assertTrue(captured.again)
        assertEquals(-1,captured.state.positions[1][0])
        val safe=s.copy(positions=listOf(listOf(10,-1),listOf(39,-1)))
        assertTrue(E.play(safe,0,3)!!.captured.isEmpty())
        val end=s.copy(positions=listOf(listOf(56,54),listOf(-1,-1)))
        assertNull(E.play(end,1,3))
        assertEquals(0,E.play(end,1,2)!!.state.winner)
    }
    @Test fun pendingRollSurvivesSnapshot(){
        val s=LudoSession(LudoSession.Snapshot(E.newGame(2,4)))
        s.commitRoll(6)
        val restored=LudoSession(s.snapshot)
        assertEquals(6,restored.pending)
        restored.move(0)
        assertEquals(0,restored.pending)
        assertEquals(0,restored.state.positions[0][0])
    }
    @Test fun botsFinishGames(){
        repeat(24){i->
            val random=Random(i+500)
            var s=E.newGame(2+i%3,if(i%2==0)2 else 4)
            var turns=0
            while(s.winner<0&&turns++<4000){
                val roll=random.nextInt(1,7)
                s=if(E.dead(s,roll)!=null)E.pass(s,roll) else {
                    val k=E.think(s,roll,E.Level.entries[(s.turn+i)%3],random)!!
                    assertTrue(E.canMove(s,k,roll));E.play(s,k,roll)!!.state
                }
                assertTrue(E.valid(s))
            }
            assertTrue("Match "+i+" did not finish",s.winner>=0)
        }
    }
}
