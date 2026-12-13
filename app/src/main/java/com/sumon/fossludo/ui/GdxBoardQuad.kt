// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

/** Screen corner order: top-left, top-right, bottom-right, bottom-left. */
internal object GdxBoardQuad {
    fun sourceCorner(screen:Int,quarterTurns:Int)=(screen-quarterTurns).mod(4)
}
