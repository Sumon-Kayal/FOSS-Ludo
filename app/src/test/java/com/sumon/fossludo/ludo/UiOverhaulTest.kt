// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import com.sumon.fossludo.ui.*
import com.sumon.fossludo.ludo.LudoEngine as E
import org.junit.Assert.*
import org.junit.Test

class UiOverhaulTest {
    @Test fun legacyThemesAndIndependentCosmeticsRemainCompatible(){
        assertEquals(listOf("LIGHT","DARK","WOOD","FELT"),GameTheme.entries.take(4).map{it.name})
        assertEquals(13,GameTheme.entries.size)
        assertEquals(8,PawnStyle.entries.size)
        assertEquals(8,DiceMaterial.entries.size)
        for(theme in GameTheme.entries)for(pawn in PawnStyle.entries)for(dice in DiceMaterial.entries)for(background in TableBackground.entries){
            val appearance=AppearanceSelection(theme,pawn,dice,background)
            assertEquals(appearance,AppearanceSelection.decode(appearance.encode()))
        }
        assertNull(AppearanceSelection.decode("bad|CLASSIC|IVORY|AUTO"))
        assertEquals(GameTheme.LIGHT,choice("unknown",GameTheme.LIGHT))
        assertEquals("backgrounds/wood.svg",TableBackground.WOOD.path(GameTheme.NEON))
        assertEquals(GameTheme.DARK,AppChrome.SYSTEM.resolve(GameTheme.WOOD,true))
        assertEquals(GameTheme.WOOD,AppChrome.BOARD.resolve(GameTheme.WOOD,true))
        assertTrue(RenderQuality.AUTO.flat(true))
        assertFalse(RenderQuality.AUTO.flat(false))
        assertFalse(RenderQuality.HIGH.flat(true))
    }
    @Test fun rotatedPawnTouchesAndHudCornersMatchBoardGeometry(){
        val state=E.newGame(4,4)
        val spots=BoardGeometry.spots(state,listOf(0,1,2,3))
        for(rotation in -4..7)for(spot in spots){
            val mapped=BoardGeometry.rotate(spot.centre,rotation)
            val logical=BoardGeometry.unrotate(mapped,rotation)
            assertEquals(spot.centre.x,logical.x,.0001f)
            assertEquals(spot.centre.y,logical.y,.0001f)
            assertEquals(spot.takeIf{it.movable},BoardGeometry.hit(spots,logical.x,logical.y))
        }
        assertEquals(listOf(E.Colour.RED,E.Colour.GREEN,E.Colour.BLUE,E.Colour.YELLOW),BoardGeometry.rotatedCorners(0))
        assertEquals(listOf(E.Colour.BLUE,E.Colour.RED,E.Colour.YELLOW,E.Colour.GREEN),BoardGeometry.rotatedCorners(1))
        for(rotation in 0..3)assertEquals(4,BoardGeometry.rotatedCorners(rotation).distinct().size)
    }
    @Test fun allThemeTextMeetsNormalContrastOnBackgroundAndSurface(){
        fun ratio(first:Int,second:Int):Double{
            val a=relativeLuminance(first);val b=relativeLuminance(second)
            return (maxOf(a,b)+.05)/(minOf(a,b)+.05)
        }
        for(theme in GameTheme.entries)for(background in listOf(theme.background,theme.surface))for(text in listOf(theme.text,theme.muted)){
            assertTrue("${theme.name} contrast ${ratio(background,text)}",ratio(background,text)>=4.5)
        }
    }
    @Test fun activeDiceRowFollowsEveryRotatedHome(){
        for(rotation in -4..7){
            val corners=BoardGeometry.rotatedCorners(rotation)
            for(colour in E.Colour.entries){
                val expected=if(colour in corners.take(2))0 else 1
                assertEquals(expected,BoardGeometry.activeDiceRow(colour,rotation))
            }
        }
        assertEquals(0,BoardGeometry.activeDiceRow(E.Colour.RED,0))
        assertEquals(1,BoardGeometry.activeDiceRow(E.Colour.BLUE,0))
        assertEquals(0,BoardGeometry.activeDiceRow(E.Colour.BLUE,1))
    }
    @Test fun matchLayoutKeepsSquareUsableAcrossWindowSizes(){
        for(width in listOf(320,360,411,720,960,1280))for(height in listOf(320,480,640,900))for(scale in listOf(1f,1.3f,2f)){
            val split=width>=720||width>height
            val plan=com.sumon.fossludo.ui.MatchLayout.plan(width,height,scale,split,width>=720,true)
            assertTrue(plan.boardSize in 1..width)
            assertTrue(plan.hudHeight>=74)
            assertTrue(plan.timerWidth<=width/3)
        }
        val normal=com.sumon.fossludo.ui.MatchLayout.plan(393,720,1f,false,false,false)
        assertTrue(normal.boardSize>=320)
        assertEquals(normal,com.sumon.fossludo.ui.MatchLayout.plan(393,720,1f,false,false,false))
    }
    @Test fun precisionActionsFitTheControlPane(){
        assertEquals(2,MatchLayout.precisionColumns(720,1f,true,true))
        assertEquals(4,MatchLayout.precisionColumns(1280,1f,true,true))
        assertEquals(2,MatchLayout.precisionColumns(360,1f,false,false))
        assertEquals(1,MatchLayout.precisionColumns(320,2f,false,false))
        assertEquals(4,MatchLayout.precisionColumns(411,1f,false,false))
    }
}
