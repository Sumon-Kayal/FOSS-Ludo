// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.*
import com.sumon.fofssludo.R
import com.sumon.fofssludo.ludo.LudoBoardView
import com.sumon.fofssludo.ludo.PracticeLesson
import com.sumon.fofssludo.ludo.PracticeLesson.Topic

class PracticeView(context:Context,theme:GameTheme,symbols:Boolean,preview:Boolean):LinearLayout(context){
    private val lesson=PracticeLesson()
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    private val progress=TextView(context).apply{textSize=16f;gravity=Gravity.CENTER}
    private val instruction=TextView(context).apply{textSize=16f;accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
    private val board=LudoBoardView(context,theme).apply{showSymbols=symbols;showPreview=preview;onToken={if(lesson.move(it))refresh()}}
    private val roll=Button(context).apply{isAllCaps=false;minHeight=dp(48);setOnClickListener{lesson.reveal();refresh()}}
    private val moves=LinearLayout(context).apply{orientation=VERTICAL}
    private val next=Button(context).apply{isAllCaps=false;minHeight=dp(48);setText(R.string.next_lesson);setOnClickListener{if(lesson.next())refresh()}}
    init{
        orientation=VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(8))
        addView(TextView(context).apply{setText(R.string.practice_notice);textSize=14f})
        addView(progress);addView(instruction)
        addView(board,LayoutParams(-1,dp((resources.configuration.screenWidthDp-68).coerceIn(160,400))))
        addView(roll);addView(moves);addView(next)
        addView(Button(context).apply{setText(R.string.retry_lesson);isAllCaps=false;minHeight=dp(48);setOnClickListener{lesson.reset();refresh()}})
        refresh()
    }
    private fun refresh(){
        val topic=lesson.exercise.topic
        val res=when(topic){
            Topic.ENTRY->R.string.tutorial_enter
            Topic.MOVE->R.string.tutorial_move
            Topic.CAPTURE->R.string.tutorial_capture
            Topic.SAFE->R.string.tutorial_safe
            Topic.HOME->R.string.tutorial_home
            Topic.BLOCKADE->R.string.practice_blockade
            Topic.THREE_SIXES->R.string.tutorial_three
        }
        progress.text=context.getString(R.string.lesson_progress,lesson.index+1,PracticeLesson.exercises.size)
        val last=lesson.index==PracticeLesson.exercises.lastIndex
        val outcome=if(lesson.solved)context.getString(if(last)R.string.practice_complete else R.string.practice_correct)
            else if(!lesson.revealed)context.getString(R.string.practice_roll)
            else if(lesson.canPass)context.getString(R.string.practice_no_move) else context.getString(R.string.choose_token)
        instruction.text=context.getString(res)+"\n\n"+outcome
        board.update(lesson.state,lesson.legal,lesson.face)
        roll.text=if(lesson.revealed)context.getString(R.string.dice_prefix)+lesson.face else context.getString(R.string.roll_dice)
        roll.isEnabled=!lesson.revealed&&!lesson.solved
        moves.removeAllViews()
        for(token in lesson.legal)moves.addView(Button(context).apply{
            text=context.getString(R.string.token_prefix)+(token+1);isAllCaps=false;minHeight=dp(48)
            setOnClickListener{if(lesson.move(token))refresh()}
        })
        if(lesson.canPass)moves.addView(Button(context).apply{setText(R.string.pass_turn);isAllCaps=false;minHeight=dp(48);setOnClickListener{if(lesson.pass())refresh()}})
        next.isEnabled=lesson.solved&&!last
        next.visibility=if(last)View.GONE else View.VISIBLE
    }
}
