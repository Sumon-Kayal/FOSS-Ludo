// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.DiceEngine
import com.sumon.fofssludo.ludo.LudoEngine as E
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameplayRegressionTest {
    @Test fun seededMatchesAcrossAllVariantsAndSizes(){
        var matches=0
        for(variant in E.Variant.entries) for(players in 2..4) for(tokens in listOf(2,4)) {
            repeat(10){seed->
                val random=Random(1000+seed)
                var session=LudoSession(LudoSession.Snapshot(
                    E.newGame(players,tokens,variant,seed%players)))
                val label="$variant / $players players / $tokens tokens / seed $seed"
                var rolls=0
                while(session.state.winner<0&&rolls<10000){
                    val face=random.nextInt(1,7)
                    session.commitRoll(face)
                    if(rolls%17==0) {
                        val restored=LudoSave.decode(LudoSave.encode(session.snapshot))
                        assertEquals(label,session.snapshot,restored)
                        session=LudoSession(checkNotNull(restored))
                    }
                    if(session.dead()!=null)session.pass()
                    else{
                        val token=E.think(session.state,face,E.Level.entries[(seed+session.state.turn)%3],random)
                        assertNotNull(label,token)
                        assertTrue(label,token in session.legalMoves())
                        session.move(checkNotNull(token))
                    }
                    rolls++
                    assertEquals(label,0,session.pending)
                    assertTrue(label,E.valid(session.state))
                    assertEquals(label,rolls,session.state.rolls)
                    assertEquals(label,rolls,session.snapshot.seatRolls.sum())
                }
                assertTrue("Unfinished: $label",session.state.winner>=0)
                val result=LifetimeStats().record(session.snapshot)
                assertEquals(label,1L,result.matches)
                assertEquals(label,result,result.record(session.snapshot))
                matches++
            }
        }
        assertEquals(180,matches)
    }

    @Test fun secureDieAlwaysReturnsLegalFace(){
        val dice=DiceEngine()
        repeat(12000){assertTrue(dice.roll() in 1..6)}
        assertFalse(dice.isRolling)
    }
}
