// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.app.AlertDialog
import android.content.Context
import android.view.View
import android.widget.*
import com.sumon.fossludo.R
import com.sumon.fossludo.ludo.LudoEngine as E
import com.sumon.fossludo.ludo.LudoSession
import com.sumon.fossludo.ludo.LifetimeStats
import com.sumon.fossludo.ludo.PlayerAvatar
import com.sumon.fossludo.ludo.AdvancedStats
import java.security.SecureRandom

/** Builds and validates a match setup. Persistence remains with the host. */
internal class MatchSetupDialog(private val context:Context,private val cache:SvgAssetCache,
    private val random:SecureRandom,private val dialogBuilder:()->AlertDialog.Builder,
    private val showDialog:(AlertDialog.Builder)->AlertDialog,private val colourName:(E.Colour)->String){
    private fun dp(n:Int)=(n*context.resources.displayMetrics.density+.5f).toInt()
    private fun getString(id:Int)=context.getString(id)
    fun show(bots:Boolean,session:LudoSession?,lifetime:LifetimeStats,reservedProfiles:Set<String>,canStart:()->Boolean,onStart:(LudoSession)->Unit){
        val builder=dialogBuilder()
        val ctx=builder.context
        val preferences=context.getSharedPreferences("lobby",Context.MODE_PRIVATE)
        val key=if(bots)"ai_" else "local_"
        fun last(name:String,default:Int,range:IntRange)=preferences.getInt(key+name,default).coerceIn(range.first,range.last)
        val fields=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}.apply{setPadding(dp(16),dp(8),dp(16),dp(8))}
        fun choices(title:String,labels:List<String>,selected:Int):RadioGroup{
            fields.addView(TextView(ctx).apply{text=title;textSize=16f;setTypeface(null,android.graphics.Typeface.BOLD);setPadding(0,dp(12),0,dp(4));setAccessibilityHeading(true)})
            val g=RadioGroup(ctx).apply{orientation=if(labels.all{it.length<=4}&&context.resources.configuration.fontScale<=1.2f&&context.resources.configuration.screenWidthDp>=360)RadioGroup.HORIZONTAL else RadioGroup.VERTICAL}
            labels.forEachIndexed{i,value->g.addView(RadioButton(ctx).apply{id=View.generateViewId();text=value;tag=i;minHeight=dp(48)},if(g.orientation==RadioGroup.HORIZONTAL)RadioGroup.LayoutParams(0,-2,1f) else RadioGroup.LayoutParams(-1,-2))}
            g.check(g.getChildAt(selected).id);fields.addView(g);return g
        }
        fun selected(g:RadioGroup)=g.findViewById<RadioButton>(g.checkedRadioButtonId).tag as Int
        val people=choices(getString(R.string.players),listOf("2","3","4"),last("people",2,0..2))
        val mode=choices(getString(R.string.game_mode),listOf(getString(R.string.mode_classic),getString(R.string.mode_ranked),getString(R.string.mode_teams)),if(selected(people)==2)last("mode",0,0..2) else last("mode",0,0..1))
        val timer=choices(getString(R.string.turn_timer),listOf(getString(R.string.timer_off),"15 s","30 s","60 s"),last("timer",0,0..3))
        mode.setOnCheckedChangeListener{_,_->if(selected(mode)==2)people.check(people.getChildAt(2).id)}
        val pieces=choices(getString(R.string.match_length),listOf(getString(R.string.quick),getString(R.string.full)),last("pieces",1,0..1))
        val matchArt=SvgView(ctx,cache).apply{asset=if(selected(pieces)==0)"ui/illustrations/quick_match.svg" else "ui/illustrations/full_match.svg"}
        fields.addView(matchArt,LinearLayout.LayoutParams(-1,dp(96)))
        pieces.setOnCheckedChangeListener{_,_->matchArt.asset=if(selected(pieces)==0)"ui/illustrations/quick_match.svg" else "ui/illustrations/full_match.svg"}
        val difficulty=choices(getString(R.string.difficulty),listOf(getString(R.string.easy),getString(R.string.medium),getString(R.string.hard)),last("difficulty",1,0..2))
        // Difficulty also applies to optional AI seats in local matches.
        val rules=choices(getString(R.string.rules),listOf(getString(R.string.chogan),getString(R.string.foss_classic),getString(R.string.traditional)),last("rules",0,0..2))
        val colour=choices(getString(R.string.choose_colour)+" • "+getString(R.string.player_prefix)+"1",E.Colour.entries.map{colourName(it)},last("colour",session?.state?.colours?.firstOrNull()?.ordinal?:0,0..3))
        val secondTitle=TextView(ctx).apply{text=getString(R.string.choose_colour)+" • "+getString(R.string.player_prefix)+"2";textSize=16f}
        fields.addView(secondTitle)
        val second=RadioGroup(ctx).apply{orientation=RadioGroup.VERTICAL}
        E.Colour.entries.forEachIndexed{i,c->second.addView(RadioButton(ctx).apply{id=View.generateViewId();text=colourName(c);tag=i;minHeight=dp(48)})}
        val initialSecond=last("second",E.setupSecondColour(E.Colour.entries[selected(colour)],session?.state).ordinal,0..3)
        second.check(second.getChildAt(initialSecond).id);fields.addView(second)
        fun selectedSecond(n:Int)=if(n==2)E.Colour.entries[selected(second)] else null
        val expand=Button(ctx).apply{setText(R.string.advanced_rules);isAllCaps=false;minHeight=dp(48)};fields.addView(expand)
        val advanced=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;visibility=View.GONE};fields.addView(advanced)
        expand.setOnClickListener{advanced.visibility=if(advanced.visibility==View.VISIBLE)View.GONE else View.VISIBLE}
        fun check(text:Int)=CheckBox(ctx).apply{setText(text);minHeight=dp(48);advanced.addView(this)}
        val block=check(R.string.rule_block);val capture=check(R.string.rule_capture)
        val home=check(R.string.rule_home);val unusable=check(R.string.rule_unusable)
        val auto=check(R.string.auto_move)
        fun preset(){
            val r=E.HouseRules.preset(E.Variant.entries[selected(rules)])
            block.isChecked=r.blockades;capture.isChecked=r.captureBonus;home.isChecked=r.homeBonus;unusable.isChecked=r.unusableSixBonus
        }
        rules.setOnCheckedChangeListener{_,_->preset()};preset()
        block.isChecked=preferences.getBoolean(key+"block",block.isChecked);capture.isChecked=preferences.getBoolean(key+"capture",capture.isChecked)
        home.isChecked=preferences.getBoolean(key+"home",home.isChecked);unusable.isChecked=preferences.getBoolean(key+"unusable",unusable.isChecked);auto.isChecked=preferences.getBoolean(key+"auto",false)
        fields.addView(TextView(ctx).apply{text=getString(R.string.player_names);textSize=16f})
        fields.addView(TextView(ctx).apply{setText(R.string.progress_profile_hint)})
        val names=List(4){i->AutoCompleteTextView(ctx).apply{hint=getString(R.string.player_prefix)+(i+1);isSingleLine=true;minimumHeight=dp(48)
            setAdapter(ArrayAdapter(ctx,android.R.layout.simple_dropdown_item_1line,lifetime.advanced.profiles.values.map{it.name}.sortedBy{AdvancedStats.key(it)}));threshold=1
            filters=arrayOf(android.text.InputFilter.LengthFilter(40))
            setText(preferences.getString(key+"name"+i,session?.snapshot?.names?.getOrNull(i)?:"").orEmpty())
        }}
        val avatars=List(4){i->AvatarPicker(ctx,cache,i,choice(preferences.getString(key+"avatar"+i,null),session?.snapshot?.avatars?.getOrNull(i)?:PlayerAvatar.AUTO))}
        names.forEachIndexed{i,name->name.setOnItemClickListener{_,_,_,_->
            lifetime.advanced.profiles[AdvancedStats.key(name.text.toString())]?.let{avatars[i].choose(it.avatar)}
        }}
        val botsBySeat=List(3){i->Switch(ctx).apply{text=getString(R.string.player_prefix)+(i+2)+getString(R.string.computer_suffix);isChecked=preferences.getBoolean(key+"bot"+i,bots);minHeight=dp(48)}}
        val levels=List(3){i->Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,listOf(getString(R.string.easy),getString(R.string.medium),getString(R.string.hard)))
            setSelection(last("level"+i,selected(difficulty),0..2));contentDescription=getString(R.string.player_prefix)+(i+2)+" • "+getString(R.string.difficulty)
            minimumHeight=dp(48)
        }}
        val playerGroups=List(4){i->
            LinearLayout(ctx).apply{
                orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(8),dp(8),dp(8))
                addView(TextView(ctx).apply{text=getString(R.string.player_prefix)+(i+1);textSize=16f;setTypeface(null,android.graphics.Typeface.BOLD);setAccessibilityHeading(true)})
                addView(names[i]);addView(avatars[i])
                if(i>0){addView(botsBySeat[i-1]);addView(levels[i-1])}
                fields.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
            }
        }
        difficulty.setOnCheckedChangeListener{_,_->levels.forEach{it.setSelection(selected(difficulty))}}
        val seatsPreview=com.sumon.fossludo.ludo.LudoBoardView(ctx).apply{isEnabled=false;animateHints=false;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
        val seatCards=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
        fields.addView(seatCards,2)
        fields.addView(seatsPreview,3,LinearLayout.LayoutParams(-1,dp(160)))
        val summary=TextView(ctx).apply{textSize=16f};fields.addView(summary)
        val ruleSlots=Spinner(ctx).apply{adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,(1..3).map{context.getString(R.string.preset_slot,it)});minimumHeight=dp(48);contentDescription=getString(R.string.advanced_rules)};advanced.addView(ruleSlots)
        fun updateSummary(){val enabled=listOf(block,capture,home,unusable,auto).filter{it.isChecked}.joinToString(" • "){it.text};summary.text=context.getString(R.string.rules_summary, (pieces.findViewById<RadioButton>(pieces.checkedRadioButtonId)).text,(rules.findViewById<RadioButton>(rules.checkedRadioButtonId)).text,(timer.findViewById<RadioButton>(timer.checkedRadioButtonId)).text)+(if(enabled.isBlank())"" else "\n"+enabled)}
        fun ruleKey()="rulePreset"+ruleSlots.selectedItemPosition.coerceAtLeast(0)
        val toggles=listOf(block,capture,home,unusable,auto)
        advanced.addView(Button(ctx).apply{setText(R.string.save_rule_preset);isAllCaps=false;minHeight=dp(48);setOnClickListener{preferences.edit().putString(ruleKey(),selected(rules).toString()+"|"+toggles.joinToString(""){if(it.isChecked)"1" else "0"}).apply()}})
        advanced.addView(Button(ctx).apply{setText(R.string.load_rule_preset);isAllCaps=false;minHeight=dp(48);setOnClickListener{val raw=preferences.getString(ruleKey(),null)?.split("|");val variant=raw?.getOrNull(0)?.toIntOrNull();val flags=raw?.getOrNull(1);if(variant!=null&&variant in 0..2&&flags!=null&&flags.length==5&&flags.all{it in "01"}){rules.check(rules.getChildAt(variant).id);toggles.forEachIndexed{i,box->box.isChecked=flags[i]=='1'};updateSummary()}}})
        toggles.forEach{it.setOnCheckedChangeListener{_,_->updateSummary()}}
        fun seatsChanged(){
            val n=selected(people)+2
            playerGroups.forEachIndexed{i,e->e.visibility=if(i<n)View.VISIBLE else View.GONE}
            val first=E.Colour.entries[selected(colour)]
            secondTitle.visibility=if(n==2)View.VISIBLE else View.GONE
            second.visibility=secondTitle.visibility
            if(selected(second)==first.ordinal)second.check(second.getChildAt((first.ordinal+2)%4).id)
            E.Colour.entries.forEachIndexed{i,_->second.getChildAt(i).isEnabled=i!=first.ordinal}
            val previewState=E.newGame(n,2,colour=first,secondColour=selectedSecond(n));val seats=previewState.colours
            seatsPreview.update(previewState,emptyList());updateSummary()
            seatCards.removeAllViews()
            val palette=intArrayOf(0xFFDC393E.toInt(),0xFF24985B.toInt(),0xFFE8B523.toInt(),0xFF2876CB.toInt())
            val columns=if(context.resources.configuration.fontScale>1.3f||context.resources.configuration.screenWidthDp<340)1 else 2
            for(group in E.Colour.entries.chunked(columns)){
                val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
                for(c in group){
                    val seat=seats.indexOf(c)
                    val card=LinearLayout(ctx).apply{
                        orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(8),dp(10),dp(8))
                        background=PremiumArt.card(0xFF26374C.toInt(),dp(12).toFloat(),if(seat>=0)palette[c.ordinal] else null)
                    }
                    card.addView(SvgView(ctx,cache).apply{asset="tokens/"+c.name.lowercase(java.util.Locale.ROOT)+"_flat.svg"},LinearLayout.LayoutParams(dp(32),dp(32)))
                    card.addView(TextView(ctx).apply{text=colourName(c);setTextColor(android.graphics.Color.WHITE);textSize=16f})
                    card.addView(TextView(ctx).apply{
                        text=if(seat<0)"—" else getString(R.string.player_prefix)+(seat+1)+if(seat>0&&botsBySeat[seat-1].isChecked)getString(R.string.computer_suffix) else ""
                        setTextColor(0xFFD7E1EF.toInt());textSize=13f
                    })
                    line.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
                }
                seatCards.addView(line)
            }
            avatars.forEachIndexed{i,e->e.visibility=if(i<n)View.VISIBLE else View.GONE;if(i<n)e.colour=seats[i]}
            botsBySeat.forEachIndexed{i,e->e.visibility=if(i+1<n)View.VISIBLE else View.GONE}
            levels.forEachIndexed{i,e->e.visibility=if(i+1<n&&botsBySeat[i].isChecked)View.VISIBLE else View.GONE}
        }
        people.setOnCheckedChangeListener{_,_->if(selected(people)!=2&&selected(mode)==2)mode.check(mode.getChildAt(0).id);seatsChanged()};botsBySeat.forEach{it.setOnCheckedChangeListener{_,_->seatsChanged()}};colour.setOnCheckedChangeListener{_,_->seatsChanged()};second.setOnCheckedChangeListener{_,_->seatsChanged()};seatsChanged()
        pieces.setOnCheckedChangeListener{_,_->matchArt.asset=if(selected(pieces)==0)"ui/illustrations/quick_match.svg" else "ui/illustrations/full_match.svg";updateSummary()}
        rules.setOnCheckedChangeListener{_,_->preset();updateSummary()};timer.setOnCheckedChangeListener{_,_->updateSummary()}
        val sc=ScrollView(ctx).apply{isFillViewport=true;addView(fields)}
        val dialog=showDialog(builder.setTitle(if(bots)getString(R.string.play_ai) else getString(R.string.local_multi)).setView(sc)
            .setNegativeButton(getString(R.string.cancel),null).setPositiveButton(getString(R.string.start),null))
        dialog.window?.setLayout(-1,-1)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).apply{
            background=PremiumArt.card(0xFF246B4E.toInt(),dp(12).toFloat());setTextColor(android.graphics.Color.WHITE);minHeight=dp(48)
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                if(!canStart())return@setOnClickListener
                val n=selected(people)+2;val count=if(selected(pieces)==0)2 else 4
                val v=E.Variant.entries[selected(rules)]
                val ai=(1 until n).filter{botsBySeat[it-1].isChecked}.toSet()
                val chosenNames=names.take(n).map{it.text.toString().trim()}
                if(!AdvancedStats.canUse(chosenNames.filterIndexed{i,_->i !in ai},lifetime.advanced.profiles,reservedProfiles)){
                    Toast.makeText(context,R.string.progress_profile_limit,Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val candidate=LudoSession(LudoSession.Snapshot(E.newGame(n,count,v,if(v==E.Variant.CHOGAN)0 else random.nextInt(n),
                    E.Colour.entries[selected(colour)],E.HouseRules(block.isChecked,capture.isChecked,home.isChecked,unusable.isChecked),E.Mode.entries[selected(mode)],secondColour=selectedSecond(n)),versusBots=ai.isNotEmpty(),level=E.Level.entries[selected(difficulty)],
                    names=chosenNames,botSeats=ai,seatLevels=List(n){i->if(i==0)E.Level.entries[selected(difficulty)] else E.Level.entries[levels[i-1].selectedItemPosition]},autoMove=auto.isChecked,timerSeconds=listOf(0,15,30,60)[selected(timer)],avatars=avatars.take(n).map{it.selectedAvatar}))
                preferences.edit().putInt(key+"people",selected(people)).putInt(key+"mode",selected(mode)).putInt(key+"timer",selected(timer)).putInt(key+"pieces",selected(pieces)).putInt(key+"difficulty",selected(difficulty)).putInt(key+"rules",selected(rules)).putInt(key+"colour",selected(colour)).putInt(key+"second",selected(second)).putBoolean(key+"block",block.isChecked).putBoolean(key+"capture",capture.isChecked).putBoolean(key+"home",home.isChecked).putBoolean(key+"unusable",unusable.isChecked).putBoolean(key+"auto",auto.isChecked).apply()
                preferences.edit().apply{for(i in 0 until n){putString(key+"name"+i,chosenNames[i]);putString(key+"avatar"+i,avatars[i].selectedAvatar.name);if(i>0){putBoolean(key+"bot"+(i-1),botsBySeat[i-1].isChecked);putInt(key+"level"+(i-1),levels[i-1].selectedItemPosition)}}}.apply()
                dialog.dismiss()
                onStart(candidate)
            }
    }
}
