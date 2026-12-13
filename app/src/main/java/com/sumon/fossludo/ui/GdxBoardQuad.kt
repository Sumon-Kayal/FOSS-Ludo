// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

/** Screen corner order: top-left, top-right, bottom-right, bottom-left. */
internal object GdxBoardQuad {
    fun sourceCorner(screen:Int,quarterTurns:Int)=(screen-quarterTurns).mod(4)
}

/** Rotation and frame identity are captured atomically. Only the UI thread publishes requests. */
internal data class BoardGlSnapshot(val rotation:Int,val generation:Long)

internal class BoardGlState(rotation:Int){
    @Volatile var snapshot=BoardGlSnapshot(rotation.mod(4),0L)
        private set
    fun rotate(rotation:Int){
        val old=snapshot
        snapshot=BoardGlSnapshot(rotation.mod(4),old.generation+1L)
    }
    fun isCurrent(generation:Long)=snapshot.generation==generation
}
