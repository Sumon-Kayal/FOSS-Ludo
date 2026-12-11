// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import org.junit.Assert.*
import org.junit.Test
import com.sumon.fofssludo.ludo.LudoEngine as E

class TraditionalRulesTest {
    private fun state(red:List<Int>,yellow:List<Int>,variant:E.Variant=E.Variant.FOSS_TRADITIONAL) =
        E.newGame(2,4,variant).copy(positions=listOf(red,yellow))

    @Test fun opponentCannotPassOrLandOnBlockade(){
        // Yellow progress 28 maps to global square 2.
        val s=state(listOf(0,-1,-1,-1),listOf(28,28,-1,-1))
        assertEquals(setOf(2),E.blockades(s,1))
        assertTrue(E.canMove(s,0,1))
        assertFalse(E.canMove(s,0,2))
        assertFalse(E.canMove(s,0,3))
        assertNull(E.play(s,0,3))
        assertTrue(E.canMove(s,1,6))
    }
    @Test fun ownBlockadeCanBeBrokenAndPassed(){
        val s=state(listOf(0,2,2,-1),listOf(-1,-1,-1,-1))
        assertTrue(E.canMove(s,0,3))
        val r=E.play(s,1,1)!!.state
        assertTrue(E.blockades(r,0).isEmpty())
    }
    @Test fun safeStacksDoNotBlockOrCapture(){
        val s=state(listOf(6,-1,-1,-1),listOf(34,34,-1,-1))
        assertTrue(E.blockades(s,1).isEmpty())
        val r=E.play(s,0,2)!!
        assertTrue(r.captured.isEmpty())
        assertEquals(listOf(34,34,-1,-1),r.state.positions[1])
        assertTrue(E.canMove(s,0,3))
    }
    @Test fun olderVariantsKeepStackCapture(){
        for(v in listOf(E.Variant.CHOGAN,E.Variant.FOSS_CLASSIC)){
            val s=state(listOf(0,-1,-1,-1),listOf(28,28,-1,-1),v)
            val r=E.play(s,0,2)!!
            assertEquals(2,r.captured.size)
            assertEquals(v==E.Variant.CHOGAN,r.again)
        }
    }
    @Test fun allTokensSelectableButThirdSixCannotMove(){
        val s=E.newGame(4,4,E.Variant.FOSS_TRADITIONAL)
        assertEquals(listOf(0,1,2,3),E.legalTokens(s,6))
        assertEquals(listOf(0),E.moves(s,6))
        val third=s.copy(sixes=2)
        assertTrue(E.legalTokens(third,6).isEmpty())
        assertEquals(E.Dead.THREE_SIXES,E.dead(third,6))
        assertEquals(1,E.pass(third,6).turn)
    }
    @Test fun unusableSixRulesRemainDistinct(){
        for(v in E.Variant.entries){
            val s=state(listOf(55,55,55,55),listOf(-1,-1,-1,-1),v)
            assertEquals(E.Dead.NO_MOVE,E.dead(s,6))
            val next=E.pass(s,6)
            assertEquals(if(v==E.Variant.FOSS_CLASSIC)0 else 1,next.turn)
        }
    }
    @Test fun blockadeCannotAffectPrivateHomeLane(){
        val s=state(listOf(50,-1,-1,-1),listOf(26,26,-1,-1))
        assertEquals(51,E.play(s,0,1)!!.state.positions[0][0])
        assertEquals(56,E.play(s,0,6)!!.state.positions[0][0])
    }
}
