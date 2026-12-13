// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import com.sumon.fossludo.ui.GdxBoardQuad
import com.sumon.fossludo.ui.BoardGlState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class GdxBoardQuadTest{
    @Test fun frameGenerationRejectsStaleOutputAfterFullRotation(){
        val state=BoardGlState(0)
        val initial=state.snapshot
        for(turn in 1..4)state.rotate(turn)
        val latest=state.snapshot
        assertEquals(initial.rotation,latest.rotation)
        assertEquals(4L,latest.generation)
        assertFalse(state.isCurrent(initial.generation))
        assertTrue(state.isCurrent(latest.generation))
        state.rotate(1)
        assertFalse(state.isCurrent(latest.generation))
        assertEquals(0,latest.rotation)
        assertEquals(4L,latest.generation)
    }

    @Test fun gpuTextureRotationMatchesNativeTouchCoordinates(){
        val corners=listOf(BoardGeometry.Point(0f,0f),BoardGeometry.Point(15f,0f),
            BoardGeometry.Point(15f,15f),BoardGeometry.Point(0f,15f))
        for(turns in -4..8)for(screen in 0..3){
            val source=GdxBoardQuad.sourceCorner(screen,turns)
            assertEquals(corners[screen],BoardGeometry.rotate(corners[source],turns))
        }
    }
}
