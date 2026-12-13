// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import com.sumon.fossludo.ui.GdxBoardQuad
import org.junit.Assert.assertEquals
import org.junit.Test

class GdxBoardQuadTest{
    @Test fun gpuTextureRotationMatchesNativeTouchCoordinates(){
        val corners=listOf(BoardGeometry.Point(0f,0f),BoardGeometry.Point(15f,0f),
            BoardGeometry.Point(15f,15f),BoardGeometry.Point(0f,15f))
        for(turns in -4..8)for(screen in 0..3){
            val source=GdxBoardQuad.sourceCorner(screen,turns)
            assertEquals(corners[screen],BoardGeometry.rotate(corners[source],turns))
        }
    }
}
