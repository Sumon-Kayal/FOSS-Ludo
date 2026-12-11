// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.content.res.Configuration
import android.graphics.Color
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.*
import com.sumon.fofssludo.ludo.LudoBoardView
import com.sumon.fofssludo.ludo.LudoEngine as E
import com.sumon.fofssludo.ludo.PlayerAvatar
import com.sumon.fofssludo.ludo.LudoSession
import com.sumon.fofssludo.ludo.LudoSave
import com.sumon.fofssludo.ludo.AdvancedStats
import com.sumon.fofssludo.ludo.ProgressBackup
import com.sumon.fofssludo.ludo.RecordCounts
import com.sumon.fofssludo.ludo.LifetimeStats
import com.sumon.fofssludo.ludo.MatchStore
import com.sumon.fofssludo.ludo.MatchTransaction
import com.sumon.fofssludo.ui.*
import java.security.SecureRandom
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

class MainActivity:Activity(){
    private val handler=Handler(Looper.getMainLooper())
    private val dice=DiceEngine()
    private val random=SecureRandom()
    private val prefs by lazy{getSharedPreferences("ludo",MODE_PRIVATE)}
    private val cache by lazy{SvgAssetCache(this)}
    private lateinit var audio:GameAudio
    private var session:LudoSession?=null
    private var lifetime=LifetimeStats()
    private val store by lazy{MatchStore(java.io.File(filesDir,"match-state.json"))}
    private var transaction=MatchTransaction()
    private var loadFailed=false
    private data class Retained(val transaction:MatchTransaction,val playing:Boolean)
    @Suppress("DEPRECATION")
    override fun onRetainNonConfigurationInstance():Any? =
        if(transaction.pending!=null)Retained(transaction,playing) else null
    private var generation=0L
    private var resumed=false
    private var rolling=false
    private var moving=false
    private var modal=false
    private var ioFailed=false
    private var playing=false
    private var timerKey=""
    private var timerRemaining=0L
    private var timerStarted=0L
    private lateinit var timerLabel:TextView
    private var displayFace=0
    private var message=""
    private var theme=GameTheme.LIGHT
    private var sound=true
    private var haptics=true
    private var reduced=false
    private var shake=false
    private var tilt=false
    private var symbols=false
    private var preview=true
    private var animationScale=1f
    private var tiltX=0f
    private var tiltY=0f
    private val sensors by lazy{getSystemService(SENSOR_SERVICE) as SensorManager}
    private var lastShake=0L
    private var shakeSamples=0
    private val shakeListener=object:SensorEventListener{
        override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
        override fun onSensorChanged(event:SensorEvent){
            val v=event.values
            if(tilt&&resumed&&playing){
                tiltX=tiltX*.85f-v[0]/SensorManager.GRAVITY_EARTH*.15f
                tiltY=tiltY*.85f+v[1]/SensorManager.GRAVITY_EARTH*.15f
            }
            if(!shake||!canAdvance()||session?.isBot!=false||session?.pending!=0){shakeSamples=0;return}
            val g=sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2])/SensorManager.GRAVITY_EARTH
            shakeSamples=if(g>2.5f)shakeSamples+1 else 0
            val now=SystemClock.elapsedRealtime()
            if(shakeSamples>=2&&now-lastShake>1200){lastShake=now;shakeSamples=0;throwDie(g.coerceIn(.6f,1.5f))}
        }
    }
    private fun registerShake(){
        sensors.unregisterListener(shakeListener)
        if((shake||tilt)&&resumed&&playing)sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let{
            sensors.registerListener(shakeListener,it,SensorManager.SENSOR_DELAY_GAME)
        }
    }
    private var intro:StartupIntro?=null
    private var dialog:AlertDialog?=null
    private lateinit var root:LinearLayout
    private lateinit var status:TextView
    private lateinit var board:LudoBoardView
    private lateinit var roll:Button
    private lateinit var die:DiceMotionView
    private lateinit var moves:LinearLayout
    private lateinit var cards:LinearLayout
    private lateinit var bottomCards:LinearLayout
    private lateinit var result:Button
    private var lastCards=""
    private var lastMoves=""
    private val colours=intArrayOf(0xFFDC393E.toInt(),0xFF24985B.toInt(),0xFFE8B523.toInt(),0xFF2876CB.toInt())
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    override fun attachBaseContext(base:android.content.Context){
        super.attachBaseContext(AppLanguage.wrap(base))
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        theme=runCatching{GameTheme.valueOf(prefs.getString("theme","LIGHT")!!)}.getOrDefault(GameTheme.LIGHT)
        sound=prefs.getBoolean("sound",true);haptics=prefs.getBoolean("haptics",true);reduced=prefs.getBoolean("reduced",false);shake=prefs.getBoolean("shake",false)
        tilt=prefs.getBoolean("tilt",false);symbols=prefs.getBoolean("symbols",false);preview=prefs.getBoolean("preview",true);animationScale=prefs.getFloat("animationScale",1f).coerceIn(.65f,1.5f)
        timerKey=savedInstanceState?.getString("timerKey")?:""
        timerRemaining=savedInstanceState?.getLong("timerRemaining")?:0L
        audio=GameAudio(this)
        @Suppress("DEPRECATION")
        val retained=lastNonConfigurationInstance as? Retained
        if(retained!=null){
            transaction=retained.transaction
            transaction.committed?.let{session=LudoSession(it.snapshot);lifetime=it.stats}
            ioFailed=transaction.pending!=null
            if(ioFailed)message=getString(R.string.save_error)
        }else loadMatch()
        if((retained?.playing==true||savedInstanceState?.getBoolean("playing")==true)&&session!=null)showGame() else showHome()
        if(savedInstanceState==null&&retained==null&&!playing&&!ioFailed&&!loadFailed&&!reduced&&
            (Build.VERSION.SDK_INT<26||android.animation.ValueAnimator.areAnimatorsEnabled())){
            intro=StartupIntro(this,root,cache,theme,animationScale).also{it.show()}
        }
    }
    private fun loadMatch(){
        try{
            val existing=store.read()
            val initial=existing?:run{
                val raw=prefs.getString("match",null)
                if(raw==null)null else {
                    val snapshot=checkNotNull(LudoSave.decode(raw))
                    val stats=LifetimeStats(prefs.getLong("stats_matches",0),prefs.getLong("stats_human",0),
                        prefs.getLong("stats_ai",0),prefs.getLong("stats_rolls",0),prefs.getLong("stats_captures",0),
                        prefs.getInt("stats_best",0),prefs.getString("stats_last","")?:"")
                    MatchTransaction.Record(snapshot,stats)
                }
            }
            transaction=MatchTransaction(initial)
            session=initial?.let{LudoSession(it.snapshot)}
            lifetime=initial?.stats?:LifetimeStats()
            loadFailed=false;ioFailed=false;message=""
        }catch(e:Exception){
            // Do not overwrite an unreadable save with a new match.
            loadFailed=true;message=getString(R.string.load_error)
        }
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putBoolean("playing",playing);outState.putString("timerKey",timerKey);outState.putLong("timerRemaining",remainingTime());super.onSaveInstanceState(outState)}
    override fun onResume(){super.onResume();resumed=true;registerShake();render();schedule()}
    override fun onPause(){intro?.dismiss();intro=null;resumed=false;sensors.unregisterListener(shakeListener);stopPresentation();audio.pause();super.onPause()}
    override fun onDestroy(){intro?.dismiss();intro=null;handler.removeCallbacksAndMessages(null);dialog?.setOnDismissListener(null);dialog?.dismiss();audio.release();super.onDestroy()}
    private fun stopPresentation(){
        freezeTimer();generation++;handler.removeCallbacksAndMessages(null);rolling=false;moving=false
        displayFace=session?.pending?.takeIf{it!=0}?:displayFace
        if(::board.isInitialized)board.cancelMotion()
        if(::die.isInitialized)die.stop()
    }
    private fun feedback(key:String,vibrate:Boolean=false){
        if(sound)audio.play(key)
        if(vibrate&&haptics&&::root.isInitialized)root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    private fun label(value:String,size:Float=16f,muted:Boolean=false)=TextView(this).apply{
        text=value;textSize=size;setTextColor(if(muted)theme.muted else theme.text)
    }
    private fun column()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun button(value:String,primary:Boolean=false,art:String?=null,action:()->Unit)=Button(this).apply{
        text=value;isAllCaps=false;minHeight=dp(48);minimumHeight=dp(48);textSize=15f
        setTextColor(if(primary)Color.WHITE else theme.text)
        background=buttonBackground(if(primary)theme.accent else theme.surface,dp(14).toFloat())
        setPadding(dp(12),dp(4),dp(12),dp(4));art?.let{setCompoundDrawablesRelative(cache.icon("ui/icons/"+it+".svg",dp(22),if(primary)Color.WHITE else theme.text),null,null,null);compoundDrawablePadding=dp(8)};setOnClickListener{action()}
    }
    private fun add(parent:LinearLayout,v:View,h:Int=-2){parent.addView(v,LinearLayout.LayoutParams(-1,h).apply{bottomMargin=dp(6)})}
    private fun icon(path:String,w:Int,h:Int)=SvgView(this,cache).apply{asset=path;layoutParams=LinearLayout.LayoutParams(dp(w),dp(h))}
    private fun screen(scroll:Boolean):LinearLayout{
        intro?.dismiss();intro=null
        root=column().apply{setBackgroundColor(theme.background)}
        val content=column().apply{setPadding(dp(12),dp(8),dp(12),dp(8))}
        if(scroll)root.addView(ScrollView(this).apply{isFillViewport=true;addView(content)},LinearLayout.LayoutParams(-1,-1))
        else root.addView(content,LinearLayout.LayoutParams(-1,-1))
        // Native WindowInsets are available on all supported API levels.
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false)
        else window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        root.setOnApplyWindowInsetsListener{v,i->
            if(Build.VERSION.SDK_INT>=30){
                val safe=i.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom)
            }else{
                @Suppress("DEPRECATION")
                v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            }
            i
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=window.decorView.systemUiVisibility and (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR).inv()
        if(theme!=GameTheme.DARK){
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility=window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if(Build.VERSION.SDK_INT>=26)window.decorView.systemUiVisibility=window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.statusBarColor=Color.TRANSPARENT;window.navigationBarColor=if(Build.VERSION.SDK_INT<26)0xFF172338.toInt() else Color.TRANSPARENT
        setContentView(root);root.requestApplyInsets()
        return content
    }
    private fun header(parent:LinearLayout,title:String,back:()->Unit,action:String?=null,onAction:()->Unit={}){
        val bar=row()
        bar.addView(button(getString(R.string.back),art="back",action=back),LinearLayout.LayoutParams(-2,dp(48)))
        bar.addView(label(title,20f).apply{gravity=Gravity.CENTER;setTypeface(null,android.graphics.Typeface.BOLD)},LinearLayout.LayoutParams(0,-2,1f))
        if(action!=null)bar.addView(button(action,action=onAction),LinearLayout.LayoutParams(-2,dp(48)))
        add(parent,bar)
    }
    private fun showHome(){
        stopPresentation();playing=false;registerShake()
        val c=screen(true);c.gravity=Gravity.CENTER_HORIZONTAL
        c.addView(icon("branding/app_icon.svg",92,92))
        add(c,label(getString(R.string.app_name),32f).apply{gravity=Gravity.CENTER;setTypeface(null,android.graphics.Typeface.BOLD)})
        add(c,label(getString(R.string.tagline),14f,true).apply{gravity=Gravity.CENTER})
        if(loadFailed||ioFailed){
            add(c,label(message,15f,true))
            add(c,button(getString(R.string.retry_save),true){
                if(loadFailed){loadMatch();showHome()}else retryWrite()
            })
            if(loadFailed&&!ioFailed)add(c,button(getString(R.string.progress_import)){confirmImport()})
            return
        }
        session?.let{s->add(c,modeCard(if(s.state.winner>=0)getString(R.string.last_match) else getString(R.string.continue_game),
            getString(R.string.players)+": "+s.state.colours.size+" • "+getString(if(s.state.tokenCount==2)R.string.quick else R.string.full),
            "ui/illustrations/saved_match.svg"){showGame()})}
        if(transaction.committed?.saved?.isNotEmpty()==true)add(c,button(getString(R.string.saved_games),art="menu"){showSavedGames()})
        add(c,modeCard(getString(R.string.local_multi),getString(R.string.pass_play),"ui/illustrations/pass_and_play.svg"){confirmNew(false)})
        add(c,modeCard(getString(R.string.play_ai),getString(R.string.difficulty_summary),"ui/illustrations/computer_match.svg"){confirmNew(true)})
        add(c,button(getString(R.string.statistics),art="clock"){showStatistics()})
        add(c,button(getString(R.string.achievements),art="trophy"){showAchievements()})
        add(c,button(getString(R.string.settings),art="settings"){showSettings()})
        add(c,button(getString(R.string.how_to_play),art="help"){showRules()})
        add(c,button(getString(R.string.practice),art="dice"){showPractice()})
        add(c,button(getString(R.string.about),art="info"){showAbout()})
        if(message.isNotBlank())add(c,label(message,13f,true))
    }
    private fun modeCard(title:String,subtitle:String,path:String,action:()->Unit):View=row().apply{
        background=rounded(theme.surface,dp(16).toFloat());setPadding(dp(10),dp(8),dp(10),dp(8))
        addView(icon(path,88,64))
        val t=column();t.addView(label(title,19f));t.addView(label(subtitle,13f,true))
        addView(t,LinearLayout.LayoutParams(0,-2,1f));isClickable=true;isFocusable=true
        contentDescription=title+". "+subtitle;setOnClickListener{feedback("click");action()}
    }
    private fun showGame(){
        if(session==null){showHome();return}
        stopPresentation();playing=true;registerShake();lastCards="";lastMoves=""
        val compact=resources.configuration.screenHeightDp<480 || resources.configuration.fontScale>1.3f||symbols
        val config=resources.configuration
        val landscape=config.orientation==Configuration.ORIENTATION_LANDSCAPE
        val wide=config.screenWidthDp>=720&&config.screenHeightDp>=480
        val split=landscape||wide
        val c=screen(compact&&!split)
        header(c,getString(R.string.app_name),{pauseMenu()},getString(R.string.pause)){pauseMenu()}
        val body=if(split)row() else column()
        c.addView(body,if(compact&&!split)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(-1,0,1f))
        val controls=column()
        cards=row();bottomCards=row()
        status=label("",15f).apply{gravity=Gravity.CENTER;accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE;setPadding(0,dp(3),0,dp(3))}
        timerLabel=label("",14f).apply{gravity=Gravity.CENTER;visibility=View.GONE;setCompoundDrawablesRelative(cache.icon("ui/icons/timer.svg",dp(18),theme.text),null,null,null);compoundDrawablePadding=dp(6)}
        board=LudoBoardView(this,theme).apply{onToken={choose(it)};showSymbols=symbols;showPreview=preview;animationScale=this@MainActivity.animationScale}
        val bar=row()
        die=DiceMotionView(this,cache).apply{dark=theme==GameTheme.DARK;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES;onThrow={if(roll.isEnabled)throwDie(it.force,it.dx,it.dy)};animationScale=this@MainActivity.animationScale}
        bar.addView(die,LinearLayout.LayoutParams(dp(if(wide)140 else 94),dp(if(wide)112 else 76)))
        roll=button(getString(R.string.roll_dice),true,art="dice"){throwDie()}
        bar.addView(roll,LinearLayout.LayoutParams(0,dp(54),1f).apply{leftMargin=dp(8)})
        moves=row()
        result=button(getString(R.string.view_results),true,art="trophy"){showResults()}
        // Keep the actual red/green homes above the board and blue/yellow below.
        // On wide windows the controls get their own scrollable column.
        val table=column().apply{gravity=Gravity.CENTER_HORIZONTAL}
        add(table,cards)
        val fixedBoard=if(split&&compact)(config.screenWidthDp*.55f-24).toInt().coerceIn(160,620)
            else if(!split&&compact)(config.screenWidthDp-24).coerceIn(160,680) else null
        table.addView(board,if(fixedBoard!=null)LinearLayout.LayoutParams(-1,dp(fixedBoard)) else LinearLayout.LayoutParams(-1,0,1f))
        add(table,bottomCards)
        if(split){
            val pane=if(compact)ScrollView(this).apply{isFillViewport=true;addView(table)} else table
            body.addView(pane,LinearLayout.LayoutParams(0,-1,if(wide)1.65f else 1.2f))
            body.addView(ScrollView(this).apply{addView(controls)},LinearLayout.LayoutParams(0,-1,1f).apply{leftMargin=dp(10)})
        }else{
            body.addView(table,if(compact)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(-1,0,1f))
            body.addView(controls,LinearLayout.LayoutParams(-1,-2))
        }
        add(controls,status);add(controls,timerLabel);add(controls,bar);add(controls,moves);add(controls,result)
        displayFace=session?.pending?.takeIf{it!=0}?:displayFace
        render();schedule()
    }
    private fun colourName(c:E.Colour)=getString(when(c){E.Colour.RED->R.string.colour_red;E.Colour.GREEN->R.string.colour_green;E.Colour.YELLOW->R.string.colour_yellow;E.Colour.BLUE->R.string.colour_blue})
    private fun playerName(s:LudoSession,i:Int):String {
        val colour=colourName(s.state.colours[i])
        val custom=s.snapshot.names[i].let{if(it.isBlank())colour else it+" ("+colour+")"}
        return custom+(if(s.isBotSeat(i))getString(R.string.ai_suffix) else "")+(if(s.state.mode==E.Mode.TEAMS)" • "+getString(R.string.team_number,i%2+1) else "")
    }
    private fun render(){
        if(!playing||!::board.isInitialized)return
        val s=session?:return
        val st=s.state
        val active=resumed&&!modal&&!rolling&&!moving&&!ioFailed&&st.winner<0
        val legal=if(active&&!s.isBot)s.legalMoves() else emptyList()
        val cardKey=st.turn.toString()+":"+st.winner+":"+st.positions+":"+theme+":"+s.snapshot.avatars
        if(lastCards!=cardKey){
            lastCards=cardKey;cards.removeAllViews();bottomCards.removeAllViews()
            fun corner(line:LinearLayout,colour:E.Colour){
                val i=st.colours.indexOf(colour)
                val params=LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(2),dp(2),dp(2),dp(2))}
                if(i<0){line.addView(View(this),LinearLayout.LayoutParams(0,1,1f));return}
                val col=colours[colour.ordinal]
                val card=row().apply{
                    background=rounded(theme.surface,dp(12).toFloat(),if(i==st.turn&&st.winner<0)col else null)
                    setPadding(dp(6),dp(4),dp(6),dp(4))
                }
                val avatarSize=if(resources.configuration.fontScale>1.3f||resources.configuration.screenWidthDp<360)24 else 32
                card.addView(icon(s.snapshot.avatars[i].asset(colour),avatarSize,avatarSize))
                val t=column()
                t.addView(label(playerName(s,i),14f).apply{setTypeface(null,android.graphics.Typeface.BOLD);maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END;contentDescription=playerName(s,i)})
                val place=if(st.mode==E.Mode.RANKED&&i in st.order)" • "+getString(R.string.place_number,st.order.indexOf(i)+1) else ""
                t.addView(label(st.positions[i].count{it==E.HOME}.toString()+"/"+st.tokenCount+getString(R.string.home_suffix)+if(i==st.turn&&st.winner<0)getString(R.string.turn_suffix)+place else place,12f,true))
                card.addView(t,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(4)})
                line.addView(card,params)
            }
            corner(cards,E.Colour.RED);corner(cards,E.Colour.GREEN)
            corner(bottomCards,E.Colour.BLUE);corner(bottomCards,E.Colour.YELLOW)
        }
        val title=if(st.winner>=0)E.winners(st).joinToString(" & "){playerName(s,it)}+getString(R.string.wins_suffix) else playerName(s,st.turn)+getString(R.string.turn_name_suffix)
        val hint=when{ioFailed->message;rolling->getString(R.string.rolling);moving->getString(R.string.moving);s.pending!=0&&s.dead()==null&&!s.isBot->getString(R.string.choose_token);message.isNotBlank()->message;s.isBot->getString(R.string.thinking);else->getString(R.string.roll_hint)}
        val line=title+"\n"+hint+if(!rolling&&s.pending!=0)" • "+getString(R.string.dice_prefix)+s.pending else ""
        if(status.text.toString()!=line)status.text=line
        if(!moving)board.update(st,legal,s.pending)
        if(!rolling&&s.pending!=0)displayFace=s.pending
        roll.isEnabled=active&&!s.isBot&&s.pending==0
        roll.alpha=if(roll.isEnabled)1f else .55f
        roll.text=if(rolling)getString(R.string.rolling) else getString(R.string.roll_dice)
        val face=displayFace.takeIf{it in 1..6}?:1
        if(!rolling)die.showFace(face)
        die.isEnabled=roll.isEnabled
        die.contentDescription=if(rolling)getString(R.string.dice_rolling) else if(displayFace==0)getString(R.string.dice_ready) else getString(R.string.dice_prefix)+displayFace
        result.visibility=if(st.winner>=0&&!moving&&!ioFailed)View.VISIBLE else View.GONE
        val moveKey=legal.toString()+":"+ioFailed
        if(lastMoves!=moveKey){
            lastMoves=moveKey;moves.removeAllViews()
            for(k in legal){
                val move=E.play(st,k,s.pending)
                val description=getString(R.string.token_prefix)+(k+1)+" • "+playerName(s,st.turn)+" • "+
                    (if(move?.home==true)getString(R.string.token_home) else if(move?.captured?.isNotEmpty()==true)getString(R.string.capture_prefix)+move.captured.size+getString(R.string.capture_suffix) else getString(R.string.advance_steps,s.pending))
                moves.addView(button(getString(R.string.token_prefix)+(k+1)){choose(k)}.apply{contentDescription=description;isFocusable=true},LinearLayout.LayoutParams(0,dp(48),1f).apply{setMargins(dp(2),0,dp(2),0)})
            }
            if(ioFailed)moves.addView(button(getString(R.string.retry_save),true){retryWrite()},LinearLayout.LayoutParams(-1,dp(48)))
        }
        moves.visibility=if(legal.isEmpty()&&!ioFailed)View.GONE else View.VISIBLE
    }
    private fun publish(){
        val record=checkNotNull(transaction.committed)
        session=LudoSession(record.snapshot)
        lifetime=record.stats
        ioFailed=false
    }
    private fun writeCandidate(candidate:LudoSession):Boolean{
        if(ioFailed||loadFailed||transaction.pending!=null)return false
        val ok=transaction.submit(candidate.snapshot,lifetime){store.write(it)}
        if(ok)publish() else {ioFailed=true;message=getString(R.string.save_error)}
        return ok
    }
    private fun retryWrite(){
        if(!ioFailed)return
        if(transaction.retry{store.write(it)}){
            publish();message="";displayFace=session?.pending?:0
            if(playing)showGame() else showHome()
        }else{message=getString(R.string.save_error);if(playing)render() else showHome()}
    }
    private fun canAdvance()=playing&&resumed&&!modal&&!rolling&&!moving&&!ioFailed
    private fun remainingTime()=if(timerStarted==0L)timerRemaining else (timerRemaining-(SystemClock.elapsedRealtime()-timerStarted)).coerceAtLeast(0L)
    private fun freezeTimer(){timerRemaining=remainingTime();timerStarted=0L}
    private fun timerPhase(s:LudoSession)=s.snapshot.matchId+":"+s.state.rolls+":"+s.state.turn+":"+s.pending
    private fun startTimer(s:LudoSession,ticket:Long){
        if(!::timerLabel.isInitialized)return
        val seconds=s.snapshot.timerSeconds
        if(seconds==0||s.isBot||s.dead()!=null||(s.pending!=0&&s.snapshot.autoMove&&s.legalMoves().size==1)){
            freezeTimer();timerLabel.visibility=View.GONE;return
        }
        val key=timerPhase(s)
        if(key!=timerKey){timerKey=key;timerRemaining=seconds*1000L;timerStarted=0L}
        if(timerStarted==0L)timerStarted=SystemClock.elapsedRealtime()
        timerLabel.visibility=View.VISIBLE
        fun tick(){
            if(!canAdvance()||session!==s||ticket!=generation)return
            val left=remainingTime()
            timerLabel.text=getString(R.string.time_left,(left+999)/1000)
            if(left>0){handler.postDelayed({tick()},minOf(left,250L));return}
            freezeTimer()
            // A timed-out unrolled phase forfeits the turn. A committed die must
            // still be played legally; choose a deterministic valid token.
            if(s.pending==0){
                val candidate=LudoSession(s.snapshot);candidate.skipUnrolled()
                if(writeCandidate(candidate))message=getString(R.string.time_expired)
                render();schedule()
            }else s.legalMoves().firstOrNull()?.let{applyMove(it)}
        }
        tick()
    }
    private fun schedule(){
        handler.removeCallbacksAndMessages(null)
        freezeTimer()
        if(::timerLabel.isInitialized)timerLabel.visibility=View.GONE
        val s=session?:return
        if(!canAdvance()||s.state.winner>=0)return
        val ticket=generation
        startTimer(s,ticket)
        if(s.pending!=0){
            val dead=s.dead()
            if(dead!=null){
                message=if(dead==E.Dead.THREE_SIXES)getString(R.string.three_sixes_lost) else getString(R.string.no_move)
                render();handler.postDelayed({if(canAdvance()&&session===s&&ticket==generation){
                    val candidate=LudoSession(s.snapshot);candidate.pass()
                    if(writeCandidate(candidate))message=""
                    render();schedule()
                }},650)
            }else if(s.isBot)handler.postDelayed({if(canAdvance()&&session===s&&ticket==generation)s.botMove()?.let{applyMove(it)}},420)
            else if(s.snapshot.autoMove&&s.legalMoves().size==1)handler.postDelayed({
                if(canAdvance()&&session===s&&ticket==generation)s.legalMoves().singleOrNull()?.let{choose(it)}
            },450)
        }else if(s.isBot)handler.postDelayed({if(canAdvance()&&session===s&&ticket==generation)throwDie()},650)
    }
    private fun throwDie(force:Float=1f,dx:Float=.7f,dy:Float=-.35f){
        val s=session?:return
        if(!canAdvance()||s.pending!=0||s.state.winner>=0)return
        freezeTimer();handler.removeCallbacksAndMessages(null)
        if(::timerLabel.isInitialized)timerLabel.visibility=View.GONE
        val value=dice.roll()
        val candidate=LudoSession(s.snapshot);candidate.commitRoll(value)
        if(!writeCandidate(candidate)){render();return}
        val committed=session
        val ticket=generation
        rolling=true;message="";feedback("roll",true);render()
        fun finish(){displayFace=value;rolling=false;die.showFace(value);feedback("land",true);render();schedule()}
        if(reduced||(Build.VERSION.SDK_INT>=26&&!android.animation.ValueAnimator.areAnimatorsEnabled())){finish();return}
        die.tiltX=if(tilt)tiltX else 0f;die.tiltY=if(tilt)tiltY else 0f
        die.rollTo(value,TrayPhysics.Throw(force,dx,dy)){if(playing&&resumed&&!modal&&session===committed&&ticket==generation)finish()}
    }
    private fun choose(k:Int){
        val s=session?:return
        if(!canAdvance()||s.isBot||s.pending==0||s.dead()!=null||!E.canMove(s.state,k,s.pending))return
        applyMove(k)
    }
    private fun applyMove(k:Int){
        val s=session?:return
        if(!canAdvance()||s.pending==0||!E.canMove(s.state,k,s.pending))return
        freezeTimer();handler.removeCallbacksAndMessages(null)
        if(::timerLabel.isInitialized)timerLabel.visibility=View.GONE
        val before=s.state
        val candidate=LudoSession(s.snapshot)
        val r=candidate.move(k)
        message=when{r.state.winner>=0->getString(R.string.all_home);r.captured.isNotEmpty()->getString(R.string.capture_prefix)+r.captured.size+getString(R.string.capture_suffix);r.home->getString(R.string.token_home);r.again->getString(R.string.roll_again);else->""}
        if(!writeCandidate(candidate)){render();return}
        val committed=session
        val ticket=generation
        fun done(){
            moving=false
            feedback(if(r.state.winner>=0)"win" else if(r.captured.isNotEmpty())"capture" else "step",true)
            render();schedule()
        }
        if(reduced||(Build.VERSION.SDK_INT>=26&&!android.animation.ValueAnimator.areAnimatorsEnabled())){done();return}
        moving=true;render()
        board.animateMove(before,k,r){if(playing&&resumed&&!modal&&session===committed&&ticket==generation)done()}
    }
    private fun dialogBuilder()=AlertDialog.Builder(this,when(theme){
        GameTheme.DARK->R.style.GameDialogDark
        GameTheme.WOOD->R.style.GameDialogWood
        GameTheme.FELT->R.style.GameDialogFelt
        GameTheme.LIGHT->R.style.GameDialogLight
    })
    private fun showDialog(builder:AlertDialog.Builder){
        stopPresentation();modal=true;render()
        dialog?.setOnDismissListener(null);dialog?.dismiss()
        val d=builder.create();dialog=d
        d.setOnDismissListener{if(dialog===d){dialog=null;modal=false;render();schedule()}}
        d.show()
        d.window?.setBackgroundDrawable(android.graphics.drawable.InsetDrawable(rounded(theme.surface,dp(18).toFloat()),dp(12)))
    }
    private fun pauseMenu(){
        if(ioFailed)return
        showDialog(dialogBuilder().setTitle(getString(R.string.paused)).setItems(arrayOf(getString(R.string.resume),getString(R.string.settings),getString(R.string.how_to_play),getString(R.string.restart),getString(R.string.home_keep))){_,which->
            when(which){1->showSettings();2->showRules();3->confirmNew(session?.snapshot?.versusBots==true);4->showHome()}
        }.setNegativeButton(getString(R.string.resume),null))
    }
    private fun showSavedGames(){
        if(ioFailed||loadFailed)return
        val saved=transaction.committed?.saved.orEmpty()
        if(saved.isEmpty())return
        val labels=saved.map{snap->
            val names=snap.names.mapIndexed{i,n->n.ifBlank{colourName(snap.state.colours[i])}}
            names.joinToString(" / ")+" • "+getString(R.string.players)+": "+snap.state.colours.size+" • "+snap.state.rolls
        }.toTypedArray()
        showDialog(dialogBuilder().setTitle(R.string.saved_games).setItems(labels){_,index->
            val target=saved[index]
            showDialog(dialogBuilder().setTitle(labels[index])
                .setPositiveButton(R.string.continue_game){_,_->
                    if(!ioFailed&&!loadFailed&&transaction.committed?.saved?.any{it.matchId==target.matchId}==true){
                        if(writeCandidate(LudoSession(target))){displayFace=target.pending;message="";showGame()}else showHome()
                    }
                }.setNegativeButton(R.string.cancel,null).setNeutralButton(R.string.delete_game){_,_->
                    showDialog(dialogBuilder().setTitle(R.string.delete_game).setMessage(R.string.delete_game_confirm)
                        .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete_game){_,_->
                            if(!ioFailed&&!loadFailed&&transaction.pending==null){
                                if(transaction.deleteSaved(target.matchId){store.write(it)})publish()
                                else {ioFailed=true;message=getString(R.string.save_error)}
                                showHome()
                            }
                        })
                })
        }.setNegativeButton(R.string.cancel,null))
    }
    private fun confirmNew(bots:Boolean){
        if(ioFailed||loadFailed)return
        if(session?.state?.winner==-1&&transaction.committed?.saved.orEmpty().size>=7){
            showDialog(dialogBuilder().setMessage(R.string.slots_full).setPositiveButton(R.string.ok,null));return
        }
        setup(bots)
    }
    private fun setup(bots:Boolean){
        val builder=dialogBuilder()
        val ctx=builder.context
        val fields=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}.apply{setPadding(dp(16),dp(8),dp(16),dp(8))}
        fun choices(title:String,labels:List<String>,selected:Int):RadioGroup{
            fields.addView(TextView(ctx).apply{text=title;textSize=16f})
            val g=RadioGroup(ctx).apply{orientation=RadioGroup.VERTICAL}
            labels.forEachIndexed{i,value->g.addView(RadioButton(ctx).apply{id=View.generateViewId();text=value;tag=i;minHeight=dp(48)})}
            g.check(g.getChildAt(selected).id);fields.addView(g);return g
        }
        fun selected(g:RadioGroup)=g.findViewById<RadioButton>(g.checkedRadioButtonId).tag as Int
        val people=choices(getString(R.string.players),listOf("2","3","4"),2)
        val mode=choices(getString(R.string.game_mode),listOf(getString(R.string.mode_classic),getString(R.string.mode_ranked),getString(R.string.mode_teams)),0)
        val timer=choices(getString(R.string.turn_timer),listOf(getString(R.string.timer_off),"15 s","30 s","60 s"),0)
        mode.setOnCheckedChangeListener{_,_->if(selected(mode)==2)people.check(people.getChildAt(2).id)}
        val pieces=choices(getString(R.string.match_length),listOf(getString(R.string.quick),getString(R.string.full)),1)
        val matchArt=SvgView(ctx,cache).apply{asset="ui/illustrations/full_match.svg"}
        fields.addView(matchArt,LinearLayout.LayoutParams(-1,dp(96)))
        pieces.setOnCheckedChangeListener{_,_->matchArt.asset=if(selected(pieces)==0)"ui/illustrations/quick_match.svg" else "ui/illustrations/full_match.svg"}
        val difficulty=choices(getString(R.string.difficulty),listOf(getString(R.string.easy),getString(R.string.medium),getString(R.string.hard)),1)
        // Difficulty also applies to optional AI seats in local matches.
        val rules=choices(getString(R.string.rules),listOf(getString(R.string.chogan),getString(R.string.foss_classic),getString(R.string.traditional)),0)
        val colour=choices(getString(R.string.choose_colour),E.Colour.entries.map{colourName(it)},0)
        fun check(text:Int)=CheckBox(ctx).apply{setText(text);fields.addView(this)}
        val block=check(R.string.rule_block);val capture=check(R.string.rule_capture)
        val home=check(R.string.rule_home);val unusable=check(R.string.rule_unusable)
        val auto=check(R.string.auto_move)
        fun preset(){
            val r=E.HouseRules.preset(E.Variant.entries[selected(rules)])
            block.isChecked=r.blockades;capture.isChecked=r.captureBonus;home.isChecked=r.homeBonus;unusable.isChecked=r.unusableSixBonus
        }
        rules.setOnCheckedChangeListener{_,_->preset()};preset()
        fields.addView(TextView(ctx).apply{text=getString(R.string.player_names);textSize=16f})
        fields.addView(TextView(ctx).apply{setText(R.string.progress_profile_hint)})
        val names=List(4){i->AutoCompleteTextView(ctx).apply{hint=getString(R.string.player_prefix)+(i+1);isSingleLine=true
            setAdapter(ArrayAdapter(ctx,android.R.layout.simple_dropdown_item_1line,lifetime.advanced.profiles.values.map{it.name}.sortedBy{AdvancedStats.key(it)}));threshold=1
            filters=arrayOf(android.text.InputFilter.LengthFilter(40))
            setText(session?.snapshot?.names?.getOrNull(i)?:"")
            fields.addView(this)}}
        val avatars=List(4){i->AvatarPicker(ctx,cache,i,session?.snapshot?.avatars?.getOrNull(i)?:PlayerAvatar.AUTO).also{fields.addView(it)}}
        names.forEachIndexed{i,name->name.setOnItemClickListener{_,_,_,_->
            lifetime.advanced.profiles[AdvancedStats.key(name.text.toString())]?.let{avatars[i].choose(it.avatar)}
        }}
        val botsBySeat=List(3){i->CheckBox(ctx).apply{text=getString(R.string.player_prefix)+(i+2)+getString(R.string.computer_suffix);isChecked=bots;fields.addView(this)}}
        val levels=List(3){i->Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,listOf(getString(R.string.easy),getString(R.string.medium),getString(R.string.hard)))
            setSelection(1);contentDescription=getString(R.string.player_prefix)+(i+2)+" • "+getString(R.string.difficulty)
            fields.addView(this)
        }}
        difficulty.setOnCheckedChangeListener{_,_->levels.forEach{it.setSelection(selected(difficulty))}}
        fun seatsChanged(){
            val n=selected(people)+2
            names.forEachIndexed{i,e->e.visibility=if(i<n)View.VISIBLE else View.GONE}
            val first=E.Colour.entries[selected(colour)]
            val seats=E.newGame(n,2,colour=first).colours
            avatars.forEachIndexed{i,e->e.visibility=if(i<n)View.VISIBLE else View.GONE;if(i<n)e.colour=seats[i]}
            botsBySeat.forEachIndexed{i,e->e.visibility=if(i+1<n)View.VISIBLE else View.GONE}
            levels.forEachIndexed{i,e->e.visibility=if(i+1<n&&botsBySeat[i].isChecked)View.VISIBLE else View.GONE}
        }
        people.setOnCheckedChangeListener{_,_->if(selected(people)!=2&&selected(mode)==2)mode.check(mode.getChildAt(0).id);seatsChanged()};botsBySeat.forEach{it.setOnCheckedChangeListener{_,_->seatsChanged()}};colour.setOnCheckedChangeListener{_,_->seatsChanged()};seatsChanged()
        val sc=ScrollView(ctx).apply{addView(fields)}
        showDialog(builder.setTitle(if(bots)getString(R.string.play_ai) else getString(R.string.local_multi)).setView(sc)
            .setNegativeButton(getString(R.string.cancel),null).setPositiveButton(getString(R.string.start),null))
        dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener{
                if(ioFailed||loadFailed||transaction.pending!=null)return@setOnClickListener
                val n=selected(people)+2;val count=if(selected(pieces)==0)2 else 4
                val v=E.Variant.entries[selected(rules)]
                val ai=(1 until n).filter{botsBySeat[it-1].isChecked}.toSet()
                val chosenNames=names.take(n).map{it.text.toString().trim()}
                if(!AdvancedStats.canUse(chosenNames.filterIndexed{i,_->i !in ai},lifetime.advanced.profiles)){
                    Toast.makeText(this,R.string.progress_profile_limit,Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val candidate=LudoSession(LudoSession.Snapshot(E.newGame(n,count,v,if(v==E.Variant.CHOGAN)0 else random.nextInt(n),
                    E.Colour.entries[selected(colour)],E.HouseRules(block.isChecked,capture.isChecked,home.isChecked,unusable.isChecked),E.Mode.entries[selected(mode)]),versusBots=ai.isNotEmpty(),level=E.Level.entries[selected(difficulty)],
                    names=chosenNames,botSeats=ai,seatLevels=List(n){i->if(i==0)E.Level.entries[selected(difficulty)] else E.Level.entries[levels[i-1].selectedItemPosition]},autoMove=auto.isChecked,timerSeconds=listOf(0,15,30,60)[selected(timer)],avatars=avatars.take(n).map{it.selectedAvatar}))
                dialog?.dismiss()
                if(writeCandidate(candidate)){displayFace=0;message="";showGame()}
                else if(playing)render() else showHome()
            }
    }
    private fun showSettings(){
        val builder=dialogBuilder()
        val ctx=builder.context
        val fields=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}.apply{setPadding(dp(16),dp(8),dp(16),dp(8))}
        val group=RadioGroup(ctx)
        GameTheme.entries.forEach{t->group.addView(RadioButton(ctx).apply{id=View.generateViewId();text=getString(t.labelRes);tag=t;minHeight=dp(48)})}
        group.check(group.getChildAt(theme.ordinal).id)
        fields.addView(group)
        val themeArt=SvgView(ctx,cache).apply{asset=theme.boardAsset()}
        fields.addView(themeArt,LinearLayout.LayoutParams(-1,dp(180)))
        group.setOnCheckedChangeListener{g,id->
            (g.findViewById<RadioButton>(id)?.tag as? GameTheme)?.let{themeArt.asset=it.boardAsset()}
        }
        fields.addView(TextView(ctx).apply{text=getString(R.string.app_language);textSize=16f})
        val language=Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,listOf(getString(R.string.system_language),"English","বাংলা","हिन्दी"))
            setSelection(AppLanguage.tags.indexOf(AppLanguage.current(this@MainActivity)).coerceAtLeast(0))
            contentDescription=getString(R.string.app_language)
        }
        fields.addView(language)
        val s=CheckBox(ctx).apply{text=getString(R.string.sound);isChecked=sound}
        val h=CheckBox(ctx).apply{text=getString(R.string.haptics);isChecked=haptics}
        val m=CheckBox(ctx).apply{text=getString(R.string.reduce_motion);isChecked=reduced}
        val sh=CheckBox(ctx).apply{text=getString(R.string.shake_roll);isChecked=shake;isEnabled=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)!=null}
        val ti=CheckBox(ctx).apply{setText(R.string.tilt_tray);isChecked=tilt;isEnabled=sh.isEnabled}
        val sy=CheckBox(ctx).apply{setText(R.string.symbols);isChecked=symbols}
        val pr=CheckBox(ctx).apply{setText(R.string.preview);isChecked=preview}
        val speed=Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,listOf(getString(R.string.fast_motion),getString(R.string.normal_motion),getString(R.string.slow_motion)))
            setSelection(if(animationScale<.9f)0 else if(animationScale>1.1f)2 else 1)
            contentDescription=getString(R.string.motion_speed)
        }
        fields.addView(s);fields.addView(h);fields.addView(m);fields.addView(sh);fields.addView(ti);fields.addView(sy);fields.addView(pr);fields.addView(speed)
        showDialog(builder.setTitle(getString(R.string.settings)).setView(ScrollView(ctx).apply{addView(fields)}).setNegativeButton(getString(R.string.cancel),null).setPositiveButton(getString(R.string.save)){_,_->
            theme=group.findViewById<RadioButton>(group.checkedRadioButtonId)?.tag as? GameTheme?:theme
            sound=s.isChecked;haptics=h.isChecked;reduced=m.isChecked;shake=sh.isChecked&&sh.isEnabled;tilt=ti.isChecked&&ti.isEnabled;symbols=sy.isChecked;preview=pr.isChecked;animationScale=listOf(.65f,1f,1.5f)[speed.selectedItemPosition]
            prefs.edit().putString("theme",theme.name).putBoolean("sound",sound).putBoolean("haptics",haptics).putBoolean("reduced",reduced).putBoolean("shake",shake).putBoolean("tilt",tilt).putBoolean("symbols",symbols).putBoolean("preview",preview).putFloat("animationScale",animationScale).apply()
            val chosen=AppLanguage.tags[language.selectedItemPosition]
            if(chosen!=AppLanguage.current(this)){
                stopPresentation()
                AppLanguage.select(this,chosen)
            }else if(playing)showGame() else showHome()
        })
    }
    private fun showRules(){
        val builder=dialogBuilder()
        val ctx=builder.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}.apply{setPadding(dp(12),0,dp(12),0)}
        val steps=listOf("tutorial_enter" to getString(R.string.tutorial_enter),"tutorial_move" to getString(R.string.tutorial_move),"tutorial_capture" to getString(R.string.tutorial_capture),"tutorial_safe" to getString(R.string.tutorial_safe),"tutorial_home" to getString(R.string.tutorial_home),"extra_turn" to getString(R.string.tutorial_extra),"three_sixes" to getString(R.string.tutorial_three))
        val gesture=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        gesture.addView(icon("ui/gesture_hint.svg",92,76))
        gesture.addView(TextView(ctx).apply{text=getString(R.string.roll_hint);textSize=14f},LinearLayout.LayoutParams(0,-2,1f))
        content.addView(gesture)
        for((art,copy) in steps){
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL};line.addView(icon("ui/illustrations/"+art+".svg",92,76));line.addView(TextView(ctx).apply{text=copy;textSize=14f},LinearLayout.LayoutParams(0,-2,1f));content.addView(line)
        }
        showDialog(builder.setTitle(getString(R.string.how_to_play)).setView(ScrollView(ctx).apply{addView(content)}).setNeutralButton(R.string.practice){_,_->showPractice()}.setPositiveButton(getString(R.string.done),null))
    }
    private fun showPractice(){
        if(ioFailed||loadFailed)return
        // The practice controller owns a separate, ephemeral engine state.
        // No MatchTransaction, DiceEngine, achievements or lifetime counters are used.
        val builder=dialogBuilder()
        val practice=PracticeView(builder.context,theme,symbols,preview)
        showDialog(builder.setTitle(R.string.practice).setView(ScrollView(builder.context).apply{addView(practice)}).setPositiveButton(R.string.done,null))
    }
    private fun duration(ms:Long)=if(ms<=0)"—" else getString(R.string.progress_duration,ms/60000,(ms/1000)%60)
    private fun modeName(mode:E.Mode)=getString(when(mode){E.Mode.CLASSIC->R.string.mode_classic;E.Mode.RANKED->R.string.mode_ranked;E.Mode.TEAMS->R.string.mode_teams})
    private fun difficultyName(group:String)=getString(when(group){
        "EASY"->R.string.easy;"MEDIUM"->R.string.medium;"HARD"->R.string.hard;"MIXED"->R.string.progress_mixed;else->R.string.progress_local})
    private fun countText(c:RecordCounts)=getString(R.string.progress_record,c.wins,c.played,duration(c.fastestMillis))
    private fun showStatistics(){
        val s=session
        val text=buildString{
            append(getString(R.string.completed_prefix)+lifetime.matches+getString(R.string.human_winners)+lifetime.humanWins+getString(R.string.ai_winners)+lifetime.aiWins+getString(R.string.total_rolls)+lifetime.rolls+getString(R.string.recorded_captures)+lifetime.captures+getString(R.string.best_rolls)+(if(lifetime.bestRolls>0)lifetime.bestRolls.toString() else "—"))
            appendLine();appendLine(getString(R.string.progress_fastest,duration(lifetime.advanced.fastestHumanMillis)))
            appendLine(getString(R.string.face_counts));appendLine(lifetime.faces.mapIndexed{i,n->"${i+1}: $n"}.joinToString(" • "))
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
        content.addView(TextView(ctx).apply{this.text=text;textSize=16f})
        fun action(id:Int,enabled:Boolean=true,run:()->Unit){
            content.addView(Button(ctx).apply{setText(id);isAllCaps=false;minHeight=dp(48);isEnabled=enabled;setOnClickListener{run()}})
        }
        action(R.string.history){showHistory()}
        action(R.string.progress_profiles){showProfiles()}
        val ready=transaction.pending==null&&!ioFailed&&!loadFailed&&transaction.committed!=null
        action(R.string.progress_export,ready){launchBackup(false)}
        action(R.string.progress_import,!ioFailed&&transaction.pending==null){confirmImport()}
        action(R.string.progress_reset,ready){confirmResetStats()}
        showDialog(builder.setTitle(R.string.match_stats).setView(ScrollView(ctx).apply{addView(content)}).setPositiveButton(R.string.ok,null))
    }
    private fun showProfiles(){
        val builder=dialogBuilder();val ctx=builder.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        content.addView(TextView(ctx).apply{setText(R.string.progress_profile_hint)})
        for(profile in lifetime.advanced.profiles.values.sortedBy{AdvancedStats.key(it.name)}){
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(56)}
            line.addView(SvgView(ctx,cache).apply{asset=profile.avatar.asset(E.Colour.RED)},LinearLayout.LayoutParams(dp(44),dp(44)))
            line.addView(TextView(ctx).apply{text=profile.name+"\n"+countText(profile.record);textSize=16f},LinearLayout.LayoutParams(0,-2,1f))
            content.addView(line)
        }
        showDialog(builder.setTitle(R.string.progress_profiles).setView(ScrollView(ctx).apply{addView(content)}).setPositiveButton(R.string.ok,null))
    }
    private fun confirmResetStats(){
        showDialog(dialogBuilder().setTitle(R.string.progress_reset).setMessage(R.string.progress_reset_confirm)
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.progress_reset){_,_->
                if(!ioFailed&&!loadFailed&&transaction.pending==null&&transaction.committed!=null){
                    if(transaction.resetStatistics{store.write(it)}){publish();Toast.makeText(this,R.string.progress_done,Toast.LENGTH_SHORT).show()}
                    else{ioFailed=true;message=getString(R.string.save_error)}
                    showHome()
                }
            })
    }
    private fun confirmImport(){
        if(ioFailed||transaction.pending!=null)return
        showDialog(dialogBuilder().setTitle(R.string.progress_import).setMessage(R.string.progress_import_confirm)
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.progress_import){_,_->launchBackup(true)})
    }
    private fun launchBackup(importing:Boolean){
        if(ioFailed||transaction.pending!=null)return
        val intent=android.content.Intent(if(importing)android.content.Intent.ACTION_OPEN_DOCUMENT else android.content.Intent.ACTION_CREATE_DOCUMENT).apply{
            addCategory(android.content.Intent.CATEGORY_OPENABLE);type="application/json"
            if(!importing)putExtra(android.content.Intent.EXTRA_TITLE,"FOSS-Ludo-progress.json")
        }
        try{startActivityForResult(intent,if(importing)802 else 801)}
        catch(_:android.content.ActivityNotFoundException){Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()}
    }
    @Deprecated("Activity result callback for the system document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:android.content.Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode !in 801..802||resultCode!=RESULT_OK||ioFailed||transaction.pending!=null)return
        val uri=data?.data?:return
        try{
            if(requestCode==801){
                val current=checkNotNull(transaction.committed)
                val bytes=ProgressBackup.encode(current)
                checkNotNull(contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}
            }else{
                val candidate=checkNotNull(contentResolver.openInputStream(uri)).use{ProgressBackup.read(it)}
                stopPresentation()
                if(!transaction.replace(candidate){store.write(it)}){
                    loadFailed=false;ioFailed=true;message=getString(R.string.save_error);showHome();return
                }
                publish();loadFailed=false;message="";displayFace=session?.pending?:0;timerKey="";timerRemaining=0;timerStarted=0
                showHome()
            }
            Toast.makeText(this,R.string.progress_done,Toast.LENGTH_SHORT).show()
        }catch(_:Exception){Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()}
    }
    private fun showHistory(){
        val fmt=java.text.DateFormat.getDateTimeInstance()
        val text=lifetime.history.joinToString("\n\n"){h->
            val name=h.winner.ifBlank{h.winnerColour?.let{colourName(it)}?:"—"}
            val date=if(h.finishedAt>0)fmt.format(java.util.Date(h.finishedAt)) else "—"
            val duration=duration(h.elapsedMillis)
            "$date\n$name"+getString(R.string.wins_suffix)+(if(h.ai)getString(R.string.ai_suffix) else "")+
                "\n"+getString(R.string.players)+": "+h.players+" • "+getString(R.string.dice_prefix)+h.rolls+" • "+duration+"\n"+listOfNotNull(h.mode?.let{modeName(it)},h.difficulty?.let{difficultyName(it)},getString(R.string.progress_history_captures,h.captures)).joinToString(" • ")
        }
        showDialog(dialogBuilder().setTitle(getString(R.string.history)).setMessage(text.ifBlank{getString(R.string.no_history)}).setPositiveButton(getString(R.string.ok),null))
    }
    private fun showAchievements(){
        val s=session
        val items=listOf(getString(R.string.first_roll) to ("first_roll" in lifetime.unlocked||lifetime.rolls>0||(s?.state?.rolls?:0)>0),getString(R.string.first_home) to ("first_home" in lifetime.unlocked||lifetime.matches>0||s?.state?.positions?.any{E.HOME in it}==true),getString(R.string.first_capture) to ("first_capture" in lifetime.unlocked||lifetime.captures>0),getString(R.string.match_completed) to ("match_completed" in lifetime.unlocked||lifetime.matches>0),getString(R.string.ten_matches) to ("ten_matches" in lifetime.unlocked||lifetime.matches>=10),getString(R.string.hundred_captures) to ("hundred_captures" in lifetime.unlocked||lifetime.captures>=100),getString(R.string.human_victory) to ("human_victory" in lifetime.unlocked||lifetime.humanWins>0))
        val builder=dialogBuilder();val ctx=builder.context
        val list=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        for((name,done) in items){
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(48)}
            // Tint the monochrome icon for the current dialog palette.
            val picture=ImageView(ctx).apply{setImageDrawable(cache.icon(if(done)"ui/icons/unlock.svg" else "ui/icons/lock.svg",dp(24),theme.text));importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
            line.addView(picture,LinearLayout.LayoutParams(dp(32),dp(32)))
            line.addView(TextView(ctx).apply{text=(if(done)getString(R.string.unlocked) else getString(R.string.locked))+name;textSize=16f},LinearLayout.LayoutParams(0,-2,1f))
            list.addView(line)
        }
        showDialog(builder.setTitle(getString(R.string.achievements)).setView(ScrollView(ctx).apply{addView(list)}).setPositiveButton(getString(R.string.ok),null))
    }
    private fun shareResult(s:LudoSession){
        if(s.state.winner<0)return
        val text=buildString{
            appendLine(getString(R.string.app_name))
            appendLine(getString(when(s.state.mode){E.Mode.CLASSIC->R.string.mode_classic;E.Mode.RANKED->R.string.mode_ranked;E.Mode.TEAMS->R.string.mode_teams}))
            appendLine(E.winners(s.state).joinToString(" & "){playerName(s,it)}+getString(R.string.winner_rolls)+s.state.rolls)
            if(s.state.mode==E.Mode.RANKED)s.state.order.forEachIndexed{i,seat->appendLine(getString(R.string.rank_number,i+1,playerName(s,seat)))}
            if(s.snapshot.startedAt>0&&s.snapshot.finishedAt>=s.snapshot.startedAt)appendLine(getString(R.string.match_duration,(s.snapshot.finishedAt-s.snapshot.startedAt)/1000))
            appendLine(getString(R.string.players)+": "+s.state.colours.size)
        }.trim()
        val intent=android.content.Intent(android.content.Intent.ACTION_SEND).apply{
            type="text/plain";putExtra(android.content.Intent.EXTRA_TEXT,text)
        }
        try{startActivity(android.content.Intent.createChooser(intent,getString(R.string.share_result)))}
        catch(_:android.content.ActivityNotFoundException){
            val clipboard=getSystemService(android.content.ClipboardManager::class.java)
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(getString(R.string.share_result),text))
            Toast.makeText(this,R.string.result_copied,Toast.LENGTH_SHORT).show()
        }
    }
    private fun showResults(){
        val builder=dialogBuilder()
        val ctx=builder.context
        val s=session?:return
        if(s.state.winner<0)return
        val c=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}.apply{gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(12),dp(8),dp(12),dp(8))}
        val celebration=FrameLayout(ctx)
        val confetti=SvgView(ctx,cache).apply{asset="results/confetti.svg"}
        celebration.addView(confetti,FrameLayout.LayoutParams(-1,-1))
        val trophy=SvgView(ctx,cache).apply{asset="results/trophy.svg"}
        celebration.addView(trophy,FrameLayout.LayoutParams(dp(112),dp(112),Gravity.CENTER))
        c.addView(celebration,LinearLayout.LayoutParams(-1,dp(150)))
        if(s.state.mode!=E.Mode.RANKED)c.addView(icon("results/medal_1.svg",52,52))
        if(!reduced&&(Build.VERSION.SDK_INT<26||android.animation.ValueAnimator.areAnimatorsEnabled())){
            confetti.alpha=0f;confetti.translationY=-dp(18).toFloat()
            confetti.animate().alpha(1f).translationY(0f).setDuration((550*animationScale).toLong()).start()
        }
        c.addView(TextView(ctx).apply{text=E.winners(s.state).joinToString(" & "){playerName(s,it)}+getString(R.string.winner_rolls)+s.state.rolls;textSize=20f;gravity=Gravity.CENTER})
        if(s.state.mode==E.Mode.RANKED)s.state.order.forEachIndexed{i,seat->
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            if(i<3)line.addView(icon("results/medal_"+(i+1)+".svg",40,40)) else line.addView(icon("results/finish_flag.svg",40,40))
            line.addView(TextView(ctx).apply{text=getString(R.string.rank_number,i+1,playerName(s,seat));textSize=16f},LinearLayout.LayoutParams(0,-2,1f))
            c.addView(line)
        }
        c.addView(Button(ctx).apply{setText(R.string.share_result);isAllCaps=false;minHeight=dp(48);setOnClickListener{shareResult(s)}},LinearLayout.LayoutParams(-1,-2))
        showDialog(builder.setTitle(getString(R.string.match_complete)).setView(ScrollView(ctx).apply{addView(c)}).setPositiveButton(getString(R.string.rematch)){_,_->
            if(ioFailed||loadFailed||transaction.pending!=null||session!==s)return@setPositiveButton
            val old=s.snapshot;val st=old.state
            val candidate=LudoSession(LudoSession.Snapshot(E.newGame(st.colours.size,st.tokenCount,st.variant,if(st.variant==E.Variant.CHOGAN)0 else random.nextInt(st.colours.size),st.colours.first(),st.rules,st.mode),versusBots=old.versusBots,level=old.level,names=old.names,botSeats=old.botSeats,seatLevels=old.seatLevels,autoMove=old.autoMove,timerSeconds=old.timerSeconds,avatars=old.avatars))
            if(writeCandidate(candidate)){displayFace=0;message="";showGame()}else render()
        }.setNegativeButton(getString(R.string.home)){_,_->showHome()}.setNeutralButton(getString(R.string.close),null))
    }
    private fun showAbout(){
        showDialog(dialogBuilder().setTitle(getString(R.string.app_name)).setMessage(getString(R.string.about_body)).setNeutralButton(getString(R.string.licenses)){_,_->showDialog(dialogBuilder().setTitle(R.string.about).setItems(arrayOf("Chogan MIT","Apache-2.0")){_,which->showLicense(if(which==0)"Chogan-MIT.txt" else "Apache-2.0.txt")})}.setNegativeButton("GPLv3"){_,_->showLicense("GPL-3.0.txt")}.setPositiveButton(getString(R.string.ok),null))
    }
    private fun showLicense(file:String){
        showDialog(dialogBuilder().setTitle(file).setMessage(assets.open("licenses/"+file).bufferedReader().use{it.readText()}).setPositiveButton(getString(R.string.ok),null))
    }
    @Deprecated("Legacy back navigation for API 24 compatibility")
    override fun onBackPressed(){if(intro?.visible==true){intro?.dismiss();intro=null;return};if(ioFailed&&playing)showHome() else if(playing)pauseMenu() else super.onBackPressed()}
}
