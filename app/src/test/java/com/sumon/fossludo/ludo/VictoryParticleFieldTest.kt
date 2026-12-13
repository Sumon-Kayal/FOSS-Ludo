// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import com.sumon.fossludo.ui.VictoryParticleField
import org.junit.Assert.*
import org.junit.Test

class VictoryParticleFieldTest{
    @Test fun bothRenderersShareDeterministicParticlePositions(){
        val a=VictoryParticleField();val b=VictoryParticleField()
        assertEquals(40,a.count)
        for(i in 0 until a.count)for(p in listOf(0f,.5f,1f)){
            assertEquals(a.x(i,p),b.x(i,p),0f)
            assertEquals(a.y(i,p),b.y(i,p),0f)
            assertEquals(a.angle(i,p),b.angle(i,p),0f)
            assertEquals(a.colour(i),b.colour(i))
            assertTrue(a.x(i,p) in -.075f..1.075f)
            assertTrue(a.y(i,p) in 0f..1f)
        }
    }
}
