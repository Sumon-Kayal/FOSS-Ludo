// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sumon.fossludo.MainActivity
import com.sumon.fossludo.R
import com.sumon.fossludo.ui.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiPresentationTest {
    @Test fun allBoardThemesRenderAndLargeFontRowsHaveMinimumTouchHeight(){
        val inst=InstrumentationRegistry.getInstrumentation()
        val base=inst.targetContext
        val directory=File(base.filesDir,"ui-evidence").apply{mkdirs()}
        inst.runOnMainSync{
            val size=192
            val sheet=Bitmap.createBitmap(size*4,size*4,Bitmap.Config.ARGB_8888)
            try{
                val canvas=Canvas(sheet)
                val specs=View.MeasureSpec.makeMeasureSpec(size,View.MeasureSpec.EXACTLY)
                GameTheme.entries.forEachIndexed{index,theme->
                    val board=LudoBoardView(base,theme).apply{
                        animateHints=false;showSymbols=theme==GameTheme.CONTRAST
                        pawnStyle=PawnStyle.ROYAL;quarterTurns=index%4
                        update(LudoEngine.newGame(4,4),emptyList())
                    }
                    board.measure(specs,specs);board.layout(0,0,size,size)
                    assertEquals(size,board.measuredWidth);assertEquals(size,board.measuredHeight)
                    canvas.save();canvas.translate((index%4*size).toFloat(),(index/4*size).toFloat())
                    board.draw(canvas);canvas.restore()
                    assertTrue("Board ${theme.name} must render opaque content",sheet.getPixel(index%4*size+size/2,index/4*size+size/2) ushr 24>0)
                }
                File(directory,"board-themes.png").outputStream().use{assertTrue(sheet.compress(Bitmap.CompressFormat.PNG,100,it))}
            }finally{sheet.recycle()}
            for(scale in listOf(1f,2f)){
                val context=base.createConfigurationContext(Configuration(base.resources.configuration).apply{fontScale=scale})
                val row=androidListAction(context,GameTheme.LIGHT,SvgAssetCache(context),context.getString(R.string.settings),"settings"){}
                row.measure(View.MeasureSpec.makeMeasureSpec((320*context.resources.displayMetrics.density).toInt(),View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
                assertTrue(row.measuredHeight>=48*context.resources.displayMetrics.density)
                assertTrue(row.isFocusable);assertTrue(row.isClickable)
            }
        }
    }
    @Test fun topLevelRecordsDestinationSurvivesActivityRecreation(){
        val inst=InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            fun awaitNav(){
                repeat(80){
                    var ready=false
                    scenario.onActivity{a->ready=a.window.decorView.findViewWithTag<View>("nav_${R.string.records}")!=null}
                    if(ready)return
                    Thread.sleep(100)
                }
                fail("Home navigation did not become available")
            }
            awaitNav()
            scenario.onActivity{a->assertTrue(a.window.decorView.findViewWithTag<View>("nav_${R.string.records}").performClick())}
            scenario.recreate()
            awaitNav()
            // Startup initially displays the loading page, then restores the saved destination.
            scenario.onActivity{a->assertTrue(a.window.decorView.findViewWithTag<View>("nav_${R.string.records}").isSelected)}
        }
        inst.waitForIdleSync()
    }
    @Test fun disabledBoardThumbnailDoesNotConsumeTouch(){
        val inst=InstrumentationRegistry.getInstrumentation()
        inst.runOnMainSync{
            val board=LudoBoardView(inst.targetContext)
            val event=android.view.MotionEvent.obtain(0L,0L,android.view.MotionEvent.ACTION_DOWN,20f,20f,0)
            try{
                board.isEnabled=false;board.isClickable=false
                assertFalse(board.onTouchEvent(event))
                board.isEnabled=true;board.isClickable=true
                assertTrue(board.onTouchEvent(event))
            }finally{event.recycle()}
        }
    }
}
