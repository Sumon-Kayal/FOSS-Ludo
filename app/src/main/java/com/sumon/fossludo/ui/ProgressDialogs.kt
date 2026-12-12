// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.app.AlertDialog
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.*
import com.sumon.fossludo.R
import com.sumon.fossludo.ludo.AdvancedStats
import com.sumon.fossludo.ludo.LifetimeStats
import com.sumon.fossludo.ludo.LudoSession
import com.sumon.fossludo.ludo.RecordCounts
import com.sumon.fossludo.ludo.PlayerAvatar
import com.sumon.fossludo.ludo.LudoEngine as E

/** Read-only progress presentation. All writes remain owned by the activity. */
internal class ProgressDialogs(private val context:Context,private val cache:SvgAssetCache,
    private val theme:()->GameTheme,private val dialogBuilder:()->AlertDialog.Builder,
    private val showDialog:(AlertDialog.Builder)->Unit,
    private val playerName:(LudoSession,Int)->String,private val colourName:(E.Colour)->String){
    private fun dp(n:Int)=(n*context.resources.displayMetrics.density+.5f).toInt()
    private fun getString(id:Int,vararg args:Any):String=context.getString(id,*args)
    private fun duration(ms:Long)=if(ms<=0)"—" else getString(R.string.progress_duration,ms/60000,(ms/1000)%60)
    private fun modeName(mode:E.Mode)=getString(when(mode){E.Mode.CLASSIC->R.string.mode_classic;E.Mode.RANKED->R.string.mode_ranked;E.Mode.TEAMS->R.string.mode_teams})
    private fun difficultyName(group:String)=getString(when(group){
        "EASY"->R.string.easy;"MEDIUM"->R.string.medium;"HARD"->R.string.hard;"MIXED"->R.string.progress_mixed;else->R.string.progress_local})
    private fun countText(c:RecordCounts)=getString(R.string.progress_record,c.wins,c.played,duration(c.fastestMillis))
    fun showStatistics(lifetime:LifetimeStats,s:LudoSession?,ready:Boolean,canImport:Boolean,export:()->Unit,import:()->Unit,reset:()->Unit){
        val text=buildString{
            append(getString(R.string.completed_prefix)+lifetime.matches+getString(R.string.human_winners)+lifetime.humanWins+getString(R.string.ai_winners)+lifetime.aiWins+getString(R.string.total_rolls)+lifetime.rolls+getString(R.string.recorded_captures)+lifetime.captures+getString(R.string.best_rolls)+(if(lifetime.bestRolls>0)lifetime.bestRolls.toString() else "—"))
            appendLine();appendLine(getString(R.string.progress_fastest,duration(lifetime.advanced.fastestHumanMillis)))
            appendLine(getString(R.string.best_streak)+lifetime.bestHumanStreak)
            appendLine();appendLine(getString(R.string.progress_modes))
            E.Mode.entries.forEach{appendLine(modeName(it)+": "+countText(lifetime.advanced.modes[it]?:RecordCounts()))}
            appendLine();appendLine(getString(R.string.progress_difficulties))
            AdvancedStats.DIFFICULTIES.forEach{appendLine(difficultyName(it)+": "+countText(lifetime.advanced.difficulty[it]?:RecordCounts()))}
            appendLine(getString(R.string.progress_legacy_note))
            if(s!=null){appendLine();appendLine(getString(R.string.current_match));append(s.state.colours.indices.joinToString("\n"){i->playerName(s,i)+": "+s.state.positions[i].count{it==E.HOME}+"/"+s.state.tokenCount+getString(R.string.home_bullet)+s.snapshot.seatRolls[i]+getString(R.string.rolls_bullet)+s.snapshot.captures[i]+getString(R.string.captures_suffix)})}
        }
        val builder=dialogBuilder();val ctx=builder.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        for(part in text.split("\n\n").filter{it.isNotBlank()}){
            content.addView(TextView(ctx).apply{
                this.text=part.trim();textSize=16f;setTextColor(theme().text)
                setPadding(dp(12),dp(10),dp(12),dp(10));background=rounded(theme().surface,dp(12).toFloat())
            },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        }
        androidSection(content,R.string.face_counts,theme())
        val maxFace=lifetime.faces.maxOrNull()?.coerceAtLeast(1L)?:1L
        for((i,count) in lifetime.faces.withIndex()){
            val row=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(40)}
            row.addView(TextView(ctx).apply{this.text=(i+1).toString();setTextColor(theme().text);textSize=16f},LinearLayout.LayoutParams(dp(32),-2))
            row.addView(ProgressBar(ctx,null,android.R.attr.progressBarStyleHorizontal).apply{
                max=1000;progress=(count.toDouble()/maxFace*1000).toInt()
                progressTintList=android.content.res.ColorStateList.valueOf(theme().accent)
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },LinearLayout.LayoutParams(0,dp(12),1f))
            row.addView(TextView(ctx).apply{this.text=count.toString();setTextColor(theme().text);setPadding(dp(8),0,0,0)},LinearLayout.LayoutParams(-2,-2))
            row.contentDescription="${i+1}: $count";row.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
            content.addView(row)
        }
        fun action(id:Int,enabled:Boolean=true,run:()->Unit){
            val art=when(id){R.string.history->"clock";R.string.progress_profiles->"person";R.string.progress_export->"share";R.string.progress_import->"forward";else->"restart"}
            content.addView(androidListAction(ctx,theme(),cache,getString(id),art,enabled=enabled,action=run),
                LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(4)})
        }
        action(R.string.history){showHistory(lifetime)}
        action(R.string.progress_profiles){showProfiles(lifetime)}
        action(R.string.progress_export,ready,export)
        action(R.string.progress_import,canImport,import)
        action(R.string.progress_reset,ready,reset)
        showDialog(builder.setTitle(R.string.match_stats).setView(ScrollView(ctx).apply{addView(content)}).setPositiveButton(R.string.ok,null))
    }
    private fun showProfiles(lifetime:LifetimeStats){
        val builder=dialogBuilder();val ctx=builder.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        content.addView(TextView(ctx).apply{setText(R.string.progress_profile_hint)})
        for(profile in lifetime.advanced.profiles.values.sortedBy{AdvancedStats.key(it.name)}){
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(56)}
            // AUTO belongs to the selected seat only during a match. A
            // reusable profile has no colour assignment.
            val picture=if(profile.avatar==PlayerAvatar.AUTO)ImageView(ctx).apply{
                setImageDrawable(cache.icon("ui/icons/person.svg",dp(32),theme().text))
                scaleType=ImageView.ScaleType.CENTER_INSIDE
            }else SvgView(ctx,cache).apply{asset=profile.avatar.asset(E.Colour.RED)}
            picture.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            line.addView(picture,LinearLayout.LayoutParams(dp(44),dp(44)))
            line.addView(TextView(ctx).apply{text=profile.name+"\n"+countText(profile.record);textSize=16f},LinearLayout.LayoutParams(0,-2,1f))
            content.addView(line)
        }
        showDialog(builder.setTitle(R.string.progress_profiles).setView(ScrollView(ctx).apply{addView(content)}).setPositiveButton(R.string.ok,null))
    }
    private fun showHistory(lifetime:LifetimeStats){
        val fmt=java.text.DateFormat.getDateTimeInstance()
        val builder=dialogBuilder();val ctx=builder.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        val filters=listOf(context.getString(R.string.history),context.getString(R.string.mode_classic),context.getString(R.string.mode_ranked),context.getString(R.string.mode_teams))
        val filter=Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,filters);minimumHeight=dp(48)
            contentDescription=getString(R.string.game_mode)
        }
        val rows=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
        content.addView(filter);content.addView(rows)
        fun refresh(index:Int){
            rows.removeAllViews()
            val entries=lifetime.history.filter{index==0||it.mode==E.Mode.entries.getOrNull(index-1)}
            if(entries.isEmpty())rows.addView(TextView(ctx).apply{setText(R.string.no_history);setTextColor(theme().text)})
            for(h in entries){
                val name=h.winner.ifBlank{h.winnerColour?.let{colourName(it)}?:"—"}
                val date=if(h.finishedAt>0)fmt.format(java.util.Date(h.finishedAt)) else "—"
                val details="$date\n$name"+getString(R.string.wins_suffix)+(if(h.ai)getString(R.string.ai_suffix) else "")+
                    "\n"+getString(R.string.players)+": "+h.players+" • "+getString(R.string.dice_prefix)+h.rolls+" • "+duration(h.elapsedMillis)+"\n"+listOfNotNull(h.mode?.let{modeName(it)},h.difficulty?.let{difficultyName(it)},getString(R.string.progress_history_captures,h.captures)).joinToString(" • ")
                rows.addView(TextView(ctx).apply{
                    text=details;textSize=16f;setTextColor(theme().text);setPadding(dp(12),dp(12),dp(12),dp(12))
                    background=rounded(theme().surface,dp(10).toFloat())
                },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
            }
        }
        filter.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){refresh(0)}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){refresh(position)}
        }
        refresh(0)
        showDialog(builder.setTitle(R.string.history).setView(ScrollView(ctx).apply{addView(content)}).setPositiveButton(R.string.ok,null))
    }
    fun showAchievements(lifetime:LifetimeStats,s:LudoSession?){
        val items=listOf(getString(R.string.first_roll) to ("first_roll" in lifetime.unlocked||lifetime.rolls>0||(s?.state?.rolls?:0)>0),getString(R.string.first_home) to ("first_home" in lifetime.unlocked||lifetime.matches>0||s?.state?.positions?.any{E.HOME in it}==true),getString(R.string.first_capture) to ("first_capture" in lifetime.unlocked||lifetime.captures>0),getString(R.string.match_completed) to ("match_completed" in lifetime.unlocked||lifetime.matches>0),getString(R.string.ten_matches) to ("ten_matches" in lifetime.unlocked||lifetime.matches>=10),getString(R.string.hundred_captures) to ("hundred_captures" in lifetime.unlocked||lifetime.captures>=100),getString(R.string.human_victory) to ("human_victory" in lifetime.unlocked||lifetime.humanWins>0))
        val builder=dialogBuilder();val ctx=builder.context
        val list=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        for((name,done) in items){
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(48)}
            // Tint the monochrome icon for the current dialog palette.
            val picture=ImageView(ctx).apply{setImageDrawable(cache.icon(if(done)"ui/icons/unlock.svg" else "ui/icons/lock.svg",dp(24),theme().text));importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
            line.addView(picture,LinearLayout.LayoutParams(dp(32),dp(32)))
            val details=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(6),0,dp(6))}
            details.addView(TextView(ctx).apply{text=(if(done)getString(R.string.unlocked) else getString(R.string.locked))+name;textSize=16f})
            val goal=when(name){getString(R.string.ten_matches)->10L;getString(R.string.hundred_captures)->100L;else->1L}
            val current=if(done)goal else when(name){getString(R.string.ten_matches)->lifetime.matches.coerceIn(0,goal);getString(R.string.hundred_captures)->lifetime.captures.coerceIn(0,goal);else->0L}
            details.addView(TextView(ctx).apply{text="$current / $goal";textSize=13f;setTextColor(theme().muted)})
            details.addView(ProgressBar(ctx,null,android.R.attr.progressBarStyleHorizontal).apply{
                max=goal.toInt();progress=current.toInt();progressTintList=android.content.res.ColorStateList.valueOf(theme().accent)
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },LinearLayout.LayoutParams(-1,dp(12)))
            line.addView(details,LinearLayout.LayoutParams(0,-2,1f))
            list.addView(line,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        }
        showDialog(builder.setTitle(getString(R.string.achievements)).setView(ScrollView(ctx).apply{addView(list)}).setPositiveButton(getString(R.string.ok),null))
    }
}
