// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo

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
import com.sumon.fossludo.ludo.LudoBoardView
import com.sumon.fossludo.ludo.BoardGeometry
import com.sumon.fossludo.ludo.LudoEngine as E
import com.sumon.fossludo.ludo.LudoSession
import com.sumon.fossludo.ludo.LudoSave
import com.sumon.fossludo.ludo.ProgressBackup
import com.sumon.fossludo.ludo.AdvancedStats
import com.sumon.fossludo.ludo.LifetimeStats
import com.sumon.fossludo.ludo.MatchStore
import com.sumon.fossludo.ludo.MatchTransaction
import com.sumon.fossludo.ludo.readBounded
import com.sumon.fossludo.ui.*
import java.security.SecureRandom
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity:Activity(){
    private val handler=Handler(Looper.getMainLooper())
    // Independent of gameplay Handler cancellation; closed when this activity is destroyed.
    private val backupScope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var backupBusy=false
    private var picker=DocumentPickerState()
    private var loading=false
    private var saveTask:Deferred<Boolean>?=null
    private var saveOpensGame=false
    private var handingOffSave=false
    private val saving get()=saveTask!=null
    // Process-wide queue: a recreated activity reads after outstanding disk writes.
    private companion object {
        val diskDispatcher=Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val diskScope=CoroutineScope(SupervisorJob()+diskDispatcher)
    }
    private var destroying=false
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
    private data class Retained(val transaction:MatchTransaction,val playing:Boolean,val task:Deferred<Boolean>?,val opensGame:Boolean)
    @Suppress("DEPRECATION")
    override fun onRetainNonConfigurationInstance():Any? {
        if(transaction.pending==null)return null
        // Once handed off, only the recreated activity may acknowledge this candidate.
        handingOffSave=true
        return Retained(transaction,playing,saveTask,saveOpensGame)
    }
    private var generation=0L
    private var resumed=false
    private var rolling=false
    private var moving=false
    private var modal=false
    private var ioFailed=false
    private var playing=false
    private val turnClock=com.sumon.fossludo.ludo.TurnClock{SystemClock.elapsedRealtime()}
    private lateinit var timerLabel:TextView
    private val hudAvatars=mutableMapOf<Int,PlayerHudAvatar>()
    private var displayFace=0
    private var message=""
    private var theme=GameTheme.LIGHT
    private var pawnStyle=PawnStyle.CLASSIC
    private var diceMaterial:DiceMaterial?=null
    private var tableBackground=TableBackground.AUTO
    private var quality=RenderQuality.AUTO
    private var chrome=AppChrome.BOARD
    private val uiTheme get()=chrome.resolve(theme,resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK==Configuration.UI_MODE_NIGHT_YES)
    private val earnedThisMatch=linkedSetOf<String>()
    private var immersive=false
    private var precision=false
    private var movementEffects=true
    private var boardRotation=0
    private var soundPack=SoundPack.CLASSIC
    private var soundVolume=.7f
    private var eventMatchId:String?=null
    private val matchEvents=ArrayDeque<String>()
    private var homePage=false
    private enum class Destination { HOME, RECORDS, APPEARANCE, SETTINGS }
    private var destination=Destination.HOME
    private var modernBack:android.window.OnBackInvokedCallback?=null
    private fun flatDice()=quality.flat((getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).isLowRamDevice)
    private fun recordEvent(text:String){
        if(matchEvents.size>=60)matchEvents.removeFirst()
        matchEvents.addLast(text)
    }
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
            @Suppress("DEPRECATION")
            val rotation=windowManager.defaultDisplay.rotation
            val gx=DiceInput.screenX(v[0],v[1],rotation)/SensorManager.GRAVITY_EARTH
            val gy=DiceInput.screenY(v[0],v[1],rotation)/SensorManager.GRAVITY_EARTH
            if(tilt&&resumed&&playing){
                tiltX=tiltX*.85f+gx*.15f
                tiltY=tiltY*.85f+gy*.15f
            }
            if(!shake||!canAdvance()||session?.isBot!=false||session?.pending!=0){shakeSamples=0;return}
            val g=sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2])/SensorManager.GRAVITY_EARTH
            shakeSamples=if(g>2.5f)shakeSamples+1 else 0
            val now=SystemClock.elapsedRealtime()
            if(shakeSamples>=2&&now-lastShake>1200){lastShake=now;shakeSamples=0;val input=DiceInput.shake(g,gx,gy);throwDie(input.force,input.dx,input.dy)}
        }
    }
    private fun registerShake(){
        sensors.unregisterListener(shakeListener)
        shakeSamples=0;tiltX=0f;tiltY=0f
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
    private lateinit var seatHosts:List<FrameLayout>
    private lateinit var diceSlots:List<FrameLayout>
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
        if(Build.VERSION.SDK_INT>=33){
            modernBack=android.window.OnBackInvokedCallback{handleBack()}
            modernBack?.let{onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,it)}
        }
        theme=runCatching{GameTheme.valueOf(prefs.getString("theme","LIGHT").orEmpty())}.getOrDefault(GameTheme.LIGHT)
        pawnStyle=choice(prefs.getString("pawnStyle",null),PawnStyle.CLASSIC)
        diceMaterial=DiceMaterial.entries.firstOrNull{it.name==prefs.getString("diceMaterial",null)}
        tableBackground=choice(prefs.getString("tableBackground",null),TableBackground.AUTO)
        quality=choice(prefs.getString("renderQuality",null),RenderQuality.AUTO)
        chrome=choice(prefs.getString("appChrome",null),AppChrome.BOARD)
        eventMatchId=savedInstanceState?.getString("eventMatchId")
        savedInstanceState?.getStringArrayList("matchEvents")?.takeLast(60)?.forEach{matchEvents.addLast(it)}
        savedInstanceState?.getStringArrayList("earnedThisMatch")?.take(7)?.let{earnedThisMatch.addAll(it)}
        immersive=prefs.getBoolean("immersive",false);precision=prefs.getBoolean("precision",false)
        movementEffects=prefs.getBoolean("movementEffects",true);boardRotation=prefs.getInt("boardRotation",0).mod(4)
        soundPack=choice(prefs.getString("soundPack",null),SoundPack.CLASSIC);soundVolume=prefs.getFloat("soundVolume",.7f).coerceIn(0f,1f)
        picker=DocumentPickerState(savedInstanceState?.getInt("pickerRequest")?:0,savedInstanceState?.getString("pickerUri"))
        sound=prefs.getBoolean("sound",true);haptics=prefs.getBoolean("haptics",true);reduced=prefs.getBoolean("reduced",false);shake=prefs.getBoolean("shake",false)
        tilt=prefs.getBoolean("tilt",false);symbols=prefs.getBoolean("symbols",false);preview=prefs.getBoolean("preview",true);animationScale=prefs.getFloat("animationScale",1f).coerceIn(.65f,1.5f)
        turnClock.restore(savedInstanceState?.getString("timerKey")?:"",savedInstanceState?.getLong("timerRemaining")?:0L)
        audio=GameAudio(this)
        @Suppress("DEPRECATION")
        val retained=lastNonConfigurationInstance as? Retained
        fun finishStartup(){
            if(savedInstanceState?.getBoolean("backupInterrupted")==true&&retained?.task==null)
                Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()
            if(processPendingDocument())return
            if(!picker.busy&&(retained?.playing==true||savedInstanceState?.getBoolean("playing")==true)&&session!=null)showGame()
            else if(!picker.busy&&!saving&&!loading&&!ioFailed&&!loadFailed){
                when(choice(savedInstanceState?.getString("destination"),Destination.HOME)){
                    Destination.HOME->showHome()
                    Destination.RECORDS->showRecords()
                    Destination.APPEARANCE->showAppearance()
                    Destination.SETTINGS->showSettings()
                }
            }else showHome()
            if(savedInstanceState==null&&retained==null&&!picker.busy&&!playing&&!ioFailed&&!loadFailed&&!reduced&&destination==Destination.HOME&&
                StartupIntro.animationsEnabled(this)){
                intro=StartupIntro(this,root,cache,uiTheme,animationScale).also{it.show()}
            }
        }
        if(retained!=null){
            transaction=retained.transaction
            transaction.committed?.let{session=LudoSession(it.snapshot);lifetime=it.stats}
            saveTask=retained.task
            saveOpensGame=retained.opensGame
            ioFailed=transaction.pending!=null&&!saving
            if(ioFailed)message=getString(R.string.save_error)
            finishStartup()
            retained.task?.let{task->awaitSave(task,checkNotNull(transaction.pending)){ok->
                if(if(ok)retained.opensGame else retained.playing)showGame() else showHome()
            }}
        }else loadMatch{finishStartup()}
    }
    private fun loadMatch(done:()->Unit){
        if(loading||saving)return
        loading=true;showHome()
        val storage=store;val preferences=prefs
        backupScope.launch{
            try{
                val initial=withContext(diskDispatcher){
                    storage.read()?:run{
                        val raw=preferences.getString("match",null)
                        if(raw==null)null else {
                            val snapshot=checkNotNull(LudoSave.decode(raw))
                            val stats=LifetimeStats(preferences.getLong("stats_matches",0),preferences.getLong("stats_human",0),preferences.getLong("stats_ai",0),preferences.getLong("stats_rolls",0),preferences.getLong("stats_captures",0),
                                preferences.getInt("stats_best",0),preferences.getString("stats_last","")?:"")
                            MatchTransaction.Record(snapshot,stats)
                        }
                    }
                }
                transaction=MatchTransaction(initial)
                session=initial?.let{LudoSession(it.snapshot)}
                lifetime=initial?.stats?:LifetimeStats()
                loadFailed=false;ioFailed=false;message=""
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                // A corrupt record or storage failure must not be mistaken for a new game.
                reportFailure("Load",e);loadFailed=true;message=getString(R.string.load_error)
            }
            finally{loading=false}
            if(!destroying&&!isDestroyed&&!isFinishing)done()
        }
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putBoolean("playing",playing);outState.putString("destination",destination.name);outState.putBoolean("backupInterrupted",backupBusy);outState.putString("eventMatchId",eventMatchId);outState.putStringArrayList("matchEvents",ArrayList(matchEvents));outState.putStringArrayList("earnedThisMatch",ArrayList(earnedThisMatch));outState.putInt("pickerRequest",picker.request);outState.putString("pickerUri",picker.uri);outState.putString("timerKey",turnClock.key);outState.putLong("timerRemaining",turnClock.remaining());super.onSaveInstanceState(outState)}
    override fun onResume(){super.onResume();resumed=true;registerShake();render();schedule()}
    override fun onPause(){intro?.dismiss();intro=null;resumed=false;sensors.unregisterListener(shakeListener);stopPresentation();audio.pause();super.onPause()}
    override fun onDestroy(){if(Build.VERSION.SDK_INT>=33)modernBack?.let{onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)};modernBack=null;destroying=true;backupScope.cancel();intro?.dismiss();intro=null;handler.removeCallbacksAndMessages(null);dialog?.setOnDismissListener(null);dialog?.dismiss();audio.release();super.onDestroy()}
    private fun stopPresentation(){
        freezeTimer();generation++;handler.removeCallbacksAndMessages(null);rolling=false;moving=false
        displayFace=session?.pending?.takeIf{it!=0}?:displayFace
        if(::board.isInitialized)board.cancelMotion()
        if(::die.isInitialized)die.stop()
    }
    private fun feedback(key:String,vibrate:Boolean=false){
        if(sound&&soundPack!=SoundPack.SILENT)audio.play(key,soundVolume,soundPack==SoundPack.WOODEN)
        if(vibrate&&haptics&&::root.isInitialized)root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    private fun label(value:String,size:Float=16f,muted:Boolean=false)=TextView(this).apply{
        text=value;textSize=size;setTextColor(if(muted)uiTheme.muted else uiTheme.text)
    }
    private fun column()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun button(value:String,primary:Boolean=false,art:String?=null,action:()->Unit)=Button(this).apply{
        text=value;isAllCaps=false;minHeight=dp(48);minimumHeight=dp(48);textSize=15f
        setTextColor(if(primary)Color.WHITE else uiTheme.text)
        background=buttonBackground(if(primary)uiTheme.accent else uiTheme.surface,dp(14).toFloat())
        setPadding(dp(12),dp(4),dp(12),dp(4));art?.let{setCompoundDrawablesRelative(cache.icon("ui/icons/"+it+".svg",dp(22),if(primary)Color.WHITE else uiTheme.text),null,null,null);compoundDrawablePadding=dp(8)};setOnClickListener{action()}
    }
    private fun add(parent:LinearLayout,v:View,h:Int=-2){parent.addView(v,LinearLayout.LayoutParams(-1,h).apply{bottomMargin=dp(6)})}
    private fun icon(path:String,w:Int,h:Int)=SvgView(this,cache).apply{asset=path;layoutParams=LinearLayout.LayoutParams(dp(w),dp(h))}
    private fun screen(scroll:Boolean):LinearLayout{
        intro?.dismiss();intro=null
        homePage=false
        root=column().apply{setBackgroundColor(uiTheme.background)}
        val content=column().apply{setPadding(dp(12),dp(8),dp(12),dp(8))}
        if(scroll)root.addView(ScrollView(this).apply{isFillViewport=true;addView(content)},LinearLayout.LayoutParams(-1,0,1f))
        else root.addView(content,LinearLayout.LayoutParams(-1,0,1f))
        // Initialize PhoneWindow decor before obtaining its insets controller (API 30).
        setContentView(root)
        configureWindowInsets();applyImmersive();root.requestApplyInsets()
        return content
    }
    /** Android 9–10 require legacy flags; Android 11–14 still require explicit edge-to-edge.
     * Android 15 enforces edge-to-edge for target 35. Deprecated APIs are confined here. */
    @Suppress("DEPRECATION")
    private fun configureWindowInsets(){
        if(Build.VERSION.SDK_INT in 30..34)window.setDecorFitsSystemWindows(false)
        else if(Build.VERSION.SDK_INT<30)window.decorView.systemUiVisibility=
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        root.setOnApplyWindowInsetsListener{v,insets->
            if(Build.VERSION.SDK_INT>=30){
                val safe=insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom)
            }else v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        val light=Color.luminance(uiTheme.background)>.45f
        if(Build.VERSION.SDK_INT>=30){
            val mask=android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if(light)mask else 0,mask)
        }else{
            val mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility=(window.decorView.systemUiVisibility and mask.inv()) or (if(light)mask else 0)
        }
        if(Build.VERSION.SDK_INT<35){
            window.statusBarColor=Color.TRANSPARENT
            window.navigationBarColor=Color.TRANSPARENT
        }
    }
    @Suppress("DEPRECATION")
    private fun applyImmersive(){
        val full=playing&&immersive
        if(Build.VERSION.SDK_INT>=30){
            window.insetsController?.let{controller->
                controller.systemBarsBehavior=android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if(full)controller.hide(android.view.WindowInsets.Type.systemBars()) else controller.show(android.view.WindowInsets.Type.systemBars())
            }
        }else{
            val flags=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            val old=window.decorView.systemUiVisibility
            window.decorView.systemUiVisibility=if(full)old or flags else old and flags.inv()
        }
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)applyImmersive()}
    private fun header(parent:LinearLayout,title:String,back:()->Unit,action:String?=null,onAction:()->Unit={}){
        val bar=row()
        bar.addView(button(getString(R.string.back),art="back",action=back),LinearLayout.LayoutParams(-2,dp(48)))
        bar.addView(label(title,20f).apply{gravity=Gravity.CENTER;setTypeface(null,android.graphics.Typeface.BOLD)},LinearLayout.LayoutParams(0,-2,1f))
        if(action!=null)bar.addView(button(action,action=onAction),LinearLayout.LayoutParams(-2,dp(48)))
        add(parent,bar)
    }
    private fun showHome(){
        destination=Destination.HOME
        stopPresentation();playing=false;registerShake()
        val c=screen(true);homePage=true;c.gravity=Gravity.CENTER_HORIZONTAL
        val appBar=row().apply{minimumHeight=dp(56);setPadding(dp(16),dp(4),dp(16),dp(4))}
        appBar.addView(icon("branding/app_icon.svg",40,40))
        val titleGroup=column().apply{setPadding(dp(12),0,0,0)}
        titleGroup.addView(label(getString(R.string.app_name),22f).apply{setTypeface(null,android.graphics.Typeface.BOLD)})
        titleGroup.addView(label(getString(R.string.tagline),13f,true))
        appBar.addView(titleGroup,LinearLayout.LayoutParams(0,-2,1f))
        root.addView(appBar,0,LinearLayout.LayoutParams(-1,-2))
        root.addView(androidSeparator(this,uiTheme.text),1,LinearLayout.LayoutParams(-1,dp(1)))
        if(backupBusy||picker.busy||saving||loading){
            add(c,label(getString(if(backupBusy||picker.busy)R.string.progress_working else R.string.save_working),16f).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE})
            c.addView(ProgressBar(this),LinearLayout.LayoutParams(dp(48),dp(48)))
            return
        }
        if(loadFailed||ioFailed){
            add(c,label(message,15f,true))
            add(c,button(getString(R.string.retry_save),true){
                if(loadFailed){loadMatch{if(!processPendingDocument())showHome()}}else retryWrite()
            })
            if(loadFailed&&!ioFailed)add(c,button(getString(R.string.progress_import)){confirmImport()})
            return
        }
        session?.let{s->add(c,modeCard(if(s.state.winner>=0)getString(R.string.last_match) else getString(R.string.continue_game),
            getString(R.string.players)+": "+s.state.colours.size+" • "+getString(if(s.state.tokenCount==2)R.string.quick else R.string.full),
            "ui/illustrations/saved_match.svg",fill=0xFF246B4E.toInt()){showGame()})}
        val wide=resources.configuration.screenWidthDp>=340&&resources.configuration.fontScale<=1.2f
        fun pair(first:View,second:View){
            if(!wide){add(c,first);add(c,second);return}
            val r=row();r.addView(first,LinearLayout.LayoutParams(0,-2,1f))
            r.addView(second,LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(8)});add(c,r)
        }
        pair(modeCard(getString(R.string.local_multi),getString(R.string.pass_play),"ui/illustrations/pass_and_play.svg",wide,0xFF27476B.toInt()){confirmNew(false)},
            modeCard(getString(R.string.play_ai),getString(R.string.difficulty_summary),"ui/illustrations/computer_match.svg",wide,0xFF49365F.toInt()){confirmNew(true)})
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.practice),"play",getString(R.string.how_to_play)){showPractice()})
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.saved_games),"menu",getString(R.string.continue_game)){
                if(transaction.committed?.saved?.isNotEmpty()==true)showSavedGames() else if(session!=null)showGame()
                else Toast.makeText(this,R.string.no_saved_matches,Toast.LENGTH_SHORT).show()
            })
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.how_to_play),"help"){showRules()})
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.about),"info"){showAbout()})
        homeNavigation()
        if(message.isNotBlank())add(c,label(message,13f,true))
    }
    private fun destinationHeader(title:Int){
        root.addView(label(getString(title),24f).apply{
            minimumHeight=dp(56);gravity=Gravity.CENTER_VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))
            setTypeface(null,android.graphics.Typeface.BOLD);setAccessibilityHeading(true)
        },0,LinearLayout.LayoutParams(-1,-2))
        root.addView(androidSeparator(this,uiTheme.text),1,LinearLayout.LayoutParams(-1,dp(1)))
    }
    private fun homeNavigation(selected:Int=R.string.home){
        val nav=row().apply{background=rounded(uiTheme.surface,dp(16).toFloat());setPadding(dp(2),dp(2),dp(2),dp(2))}
        val items=listOf(R.string.home to {if(selected!=R.string.home)showHome()},R.string.appearance to {if(selected!=R.string.appearance)showAppearance()},
            R.string.records to {if(selected!=R.string.records)showRecords()},R.string.settings to {if(selected!=R.string.settings)showSettings()})
        if(resources.configuration.fontScale>1.3f||resources.configuration.screenWidthDp<340){
            val panel=column()
            for(group in items.chunked(2)){
                val line=row()
                for((id,action) in group)line.addView(button(getString(id),id==selected,action=action).apply{isSelected=id==selected;tag="nav_$id"},LinearLayout.LayoutParams(0,-2,1f))
                panel.addView(line)
            }
            root.addView(panel,LinearLayout.LayoutParams(-1,-2))
        }else{
            for((id,action) in items){
                val art=when(id){R.string.home->"home";R.string.appearance->"sun";R.string.records->"trophy";else->"settings"}
                nav.addView(button(getString(id),id==selected,action=action).apply{
                    textSize=12f;minHeight=dp(56);tag="nav_$id";setPadding(dp(2),dp(6),dp(2),dp(4))
                    setCompoundDrawablesRelative(null,cache.icon("ui/icons/"+art+".svg",dp(22),if(id==selected)Color.WHITE else uiTheme.text),null,null)
                    compoundDrawablePadding=dp(4);isSelected=id==selected
                },LinearLayout.LayoutParams(0,-2,1f))
            }
            root.addView(nav,LinearLayout.LayoutParams(-1,-2))
        }
    }
    private fun showRecords(){
        if(loading||saving||backupBusy||picker.busy)return
        stopPresentation();playing=false
        val c=screen(true)
        destination=Destination.RECORDS
        destinationHeader(R.string.records)
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.statistics),"clock"){showStatistics()})
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.achievements),"trophy"){showAchievements()})
        add(c,androidListAction(this,uiTheme,cache,getString(R.string.saved_games),"menu"){if(transaction.committed?.saved?.isNotEmpty()==true)showSavedGames() else Toast.makeText(this,R.string.no_saved_matches,Toast.LENGTH_SHORT).show()})
        homeNavigation(R.string.records)
    }
    private fun modeCard(title:String,subtitle:String,path:String,stacked:Boolean=false,fill:Int=uiTheme.surface,action:()->Unit):View=(if(stacked)column() else row()).apply{
        gravity=Gravity.CENTER_VERTICAL
        val dark=relativeLuminance(fill)<.35
        background=PremiumArt.card(fill,dp(16).toFloat())
        setPadding(dp(12),dp(10),dp(12),dp(10));minimumHeight=dp(88)
        addView(icon(path,if(stacked)76 else 88,64).apply{if(stacked)(layoutParams as LinearLayout.LayoutParams).gravity=Gravity.CENTER_HORIZONTAL})
        val t=column()
        t.addView(label(title,if(stacked)17f else 19f).apply{setTypeface(null,android.graphics.Typeface.BOLD);setTextColor(if(dark)Color.WHITE else uiTheme.text)})
        t.addView(label(subtitle,13f,true).apply{setTextColor(if(dark)0xFFE0E8F1.toInt() else uiTheme.muted)})
        addView(t,if(stacked)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(0,-2,1f))
        isClickable=true;isFocusable=true;contentDescription=title+". "+subtitle
        importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
        t.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        setOnClickListener{feedback("click");action()}
    }
    private fun showGame(){
        val current=session?:run{showHome();return}
        if(!saving&&!ioFailed&&current.state.winner<0&&AdvancedStats.overflowSeats(current.snapshot,lifetime.advanced.profiles).isNotEmpty()){
            showHome()
            confirmProfileCapacity(current.snapshot){candidate->
                if(session?.snapshot==current.snapshot)writeCandidate(LudoSession(candidate),opensGame=true){ok->if(ok)showGame() else showHome()} else showHome()
            }
            return
        }
        stopPresentation();playing=true;registerShake();lastCards="";lastMoves=""
        val config=resources.configuration
        val landscape=config.orientation==Configuration.ORIENTATION_LANDSCAPE
        val wide=config.screenWidthDp>=720&&config.screenHeightDp>=480
        val split=landscape||wide
        val metrics=MatchLayout.plan(config.screenWidthDp,config.screenHeightDp,config.fontScale,split,wide,precision)
        val c=screen(!split)
        c.setPadding(dp(6),dp(4),dp(6),dp(4))
        val matchHeader=row()
        matchHeader.addView(label(getString(R.string.app_name),20f).apply{setTypeface(null,android.graphics.Typeface.BOLD)},LinearLayout.LayoutParams(0,-2,1f))
        matchHeader.addView(button(getString(R.string.pause),art="pause"){pauseMenu()},LinearLayout.LayoutParams(-2,dp(48)))
        add(c,matchHeader)
        val body=if(split)row() else column()
        c.addView(body,if(!split)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(-1,0,1f))
        val controls=column()
        cards=row().apply{layoutDirection=View.LAYOUT_DIRECTION_LTR}
        bottomCards=row().apply{layoutDirection=View.LAYOUT_DIRECTION_LTR}
        seatHosts=List(4){FrameLayout(this)}
        diceSlots=List(2){FrameLayout(this)}
        status=label("",15f).apply{gravity=Gravity.CENTER;accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE;setPadding(0,dp(3),0,dp(3))}
        timerLabel=label("",14f).apply{gravity=Gravity.CENTER;visibility=View.INVISIBLE;setCompoundDrawablesRelative(cache.icon("ui/icons/timer.svg",dp(18),uiTheme.text),null,null,null);compoundDrawablePadding=dp(6)}
        board=LudoBoardView(this,theme,tableBackground).apply{onToken={choose(it)};showSymbols=symbols||theme==GameTheme.CONTRAST;showPreview=preview;animateHints=!reduced&&quality!=RenderQuality.ECONOMY;effects=movementEffects;precisionMagnifier=precision;quarterTurns=boardRotation;animationScale=this@MainActivity.animationScale}
        die=DiceMotionView(this,cache).apply{dark=theme.darkUi;material=diceMaterial;flat=flatDice();enhancedLighting=quality==RenderQuality.HIGH;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES;onThrow={if(roll.isEnabled)throwDie(it.force,it.dx,it.dy)};animationScale=this@MainActivity.animationScale}
        board.pawnStyle=pawnStyle
        board.materialEffects=quality!=RenderQuality.ECONOMY&&!flatDice()
        val trayWidth=dp(metrics.trayWidth)
        val trayHeight=dp(metrics.hudHeight)
        // Both rows reserve identical tray space, so turn changes never resize the board.
        for((index,line) in listOf(cards,bottomCards).withIndex()){
            line.minimumHeight=trayHeight
            line.addView(seatHosts[index*2],LinearLayout.LayoutParams(0,trayHeight,1f))
            line.addView(diceSlots[index],LinearLayout.LayoutParams(trayWidth,trayHeight))
            line.addView(seatHosts[index*2+1],LinearLayout.LayoutParams(0,trayHeight,1f))
        }
        roll=button(getString(R.string.roll_dice),true,art="dice"){throwDie()}.apply{tag="match_roll"}
        moves=column()
        result=button(getString(R.string.view_results),true,art="trophy"){showResults()}
        // Player HUDs follow the board corners; secondary actions live in the pause menu.
        // Wide windows reserve a separate control column.
        val table=column().apply{gravity=Gravity.CENTER_HORIZONTAL}
        table.addView(cards,LinearLayout.LayoutParams(-1,-2))
        board.tag="match_board"
        val boardLayer=if(quality==RenderQuality.HIGH&&!flatDice()) GdxBoardLayer(this,board,theme,tableBackground) else board
        table.addView(boardLayer,LinearLayout.LayoutParams(-1,dp(metrics.boardSize)))
        table.addView(bottomCards,LinearLayout.LayoutParams(-1,-2))
        if(split){
            val pane=ScrollView(this).apply{isFillViewport=false;addView(table)}
            body.addView(pane,LinearLayout.LayoutParams(0,-1,if(wide)1.65f else 1.2f))
            body.addView(ScrollView(this).apply{addView(controls)},LinearLayout.LayoutParams(0,-1,1f).apply{leftMargin=dp(10)})
        }else{
            body.addView(table,LinearLayout.LayoutParams(-1,-2))
            body.addView(controls,LinearLayout.LayoutParams(-1,-2))
        }
        val turnBanner=row().apply{
            background=rounded(uiTheme.surface,dp(12).toFloat())
            setPadding(dp(6),dp(2),dp(6),dp(2))
        }
        turnBanner.addView(status,LinearLayout.LayoutParams(0,-2,1f))
        // Keep a fixed timer width even while the clock is stopped.
        turnBanner.addView(timerLabel,LinearLayout.LayoutParams(dp(metrics.timerWidth),-2))
        if(split)add(controls,turnBanner) else c.addView(turnBanner,1,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(4)})
        add(controls,roll,dp(48));add(controls,moves);add(controls,result)
        if(eventMatchId!=current.snapshot.matchId){eventMatchId=current.snapshot.matchId;matchEvents.clear();earnedThisMatch.clear()}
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
        val active=resumed&&!modal&&!rolling&&!moving&&!ioFailed&&!backupBusy&&!saving&&!loading&&!picker.busy&&st.winner<0
        val legal=if(active&&!s.isBot)s.legalMoves() else emptyList()
        val cardKey=st.turn.toString()+":"+st.winner+":"+st.positions+":"+theme+":"+boardRotation+":"+s.snapshot.avatars
        if(lastCards!=cardKey){
            lastCards=cardKey;seatHosts.forEach{it.removeAllViews()};hudAvatars.clear()
            fun corner(host:FrameLayout,colour:E.Colour){
                val i=st.colours.indexOf(colour)
                val params=FrameLayout.LayoutParams(-1,-1).apply{setMargins(dp(2),dp(2),dp(2),dp(2))}
                if(i<0)return
                val col=colours[colour.ordinal]
                val card=row().apply{
                    background=rounded(uiTheme.surface,dp(12).toFloat(),if(i==st.turn&&st.winner<0)col else null)
                    setPadding(dp(4),dp(4),dp(4),dp(4))
                    minimumHeight=dp(52)
                }
                val avatarSize=if(resources.configuration.screenWidthDp<420)22 else 30
                val avatar=PlayerHudAvatar(this,col).apply{
                    addView(icon(s.snapshot.avatars[i].asset(colour),avatarSize,avatarSize),
                        FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
                }
                hudAvatars[i]=avatar
                card.addView(avatar,LinearLayout.LayoutParams(dp(avatarSize+8),dp(avatarSize+8)))
                val t=column()
                val shortName=s.snapshot.names[i].ifBlank{colourName(colour)}
                val place=if(st.mode==E.Mode.RANKED&&i in st.order)" • "+getString(R.string.place_number,st.order.indexOf(i)+1) else ""
                val progress=st.positions[i].count{it==E.HOME}.toString()+"/"+st.tokenCount+getString(R.string.home_suffix)
                val turn=if(i==st.turn&&st.winner<0)getString(R.string.turn_suffix) else ""
                val level=if(s.isBotSeat(i))getString(when(s.snapshot.seatLevels[i]){
                    E.Level.EASY->R.string.easy;E.Level.MEDIUM->R.string.medium;E.Level.HARD->R.string.hard
                }) else ""
                t.addView(label(shortName,13f).apply{setTypeface(null,android.graphics.Typeface.BOLD);maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
                t.addView(label(progress,12f,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
                card.contentDescription=listOf(playerName(s,i),progress+turn+place,level).filter{it.isNotBlank()}.joinToString(". ")
                card.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
                t.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                val dots=row().apply{importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS}
                repeat(st.tokenCount){k->
                    val filled=k<st.positions[i].count{it==E.HOME}
                    dots.addView(View(this).apply{background=rounded(if(filled)col else uiTheme.surface,dp(4).toFloat(),col)},
                        LinearLayout.LayoutParams(dp(8),dp(8)).apply{rightMargin=dp(4)})
                }
                t.addView(dots)
                if(level.isNotBlank()||place.isNotBlank())t.addView(label((level+place).trim(),11f,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
                card.addView(t,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(4)})
                host.addView(card,params)
            }
            val corners=BoardGeometry.rotatedCorners(boardRotation)
            corners.forEachIndexed{index,colour->corner(seatHosts[index],colour)}
        }
        // A single interactive die follows the active row. Rebuilding a seat card does
        // not detach it, which would otherwise cancel its current throw animation.
        val activeSlot=diceSlots[BoardGeometry.activeDiceRow(st.colours[st.turn],boardRotation)]
        if(die.parent!==activeSlot){
            (die.parent as? android.view.ViewGroup)?.removeView(die)
            activeSlot.addView(die,FrameLayout.LayoutParams(-1,-1))
        }
        val title=if(st.winner>=0)E.winners(st).joinToString(" & "){playerName(s,it)}+getString(R.string.wins_suffix) else playerName(s,st.turn)+getString(R.string.turn_name_suffix)
        val hint=when{saving->getString(R.string.save_working);ioFailed->message;rolling->getString(R.string.rolling);moving->getString(R.string.moving);s.pending!=0&&s.dead()!=null->getString(R.string.no_move_explanation);s.pending!=0&&!s.isBot->getString(R.string.choose_token);message.isNotBlank()->message;s.isBot->getString(R.string.thinking);else->getString(R.string.roll_hint)}
        val line=title+"\n"+hint+if(!rolling&&s.pending!=0)" • "+getString(R.string.dice_prefix)+s.pending else ""
        if(status.text.toString()!=line)status.text=line
        if(!moving)board.update(st,legal,s.pending)
        if(!rolling&&s.pending!=0)displayFace=s.pending
        roll.isEnabled=active&&!s.isBot&&s.pending==0
        roll.alpha=if(roll.isEnabled)1f else .55f
        roll.visibility=if(st.winner>=0)View.GONE else View.VISIBLE
        roll.text=if(rolling)getString(R.string.rolling) else getString(R.string.roll_dice)
        val face=displayFace.takeIf{it in 1..6}?:1
        if(!rolling)die.showFace(face)
        die.trayColour=colours[st.colours[st.turn].ordinal]
        die.isEnabled=roll.isEnabled
        die.contentDescription=if(rolling)getString(R.string.dice_rolling) else if(displayFace==0)getString(R.string.dice_ready) else getString(R.string.dice_prefix)+displayFace
        result.visibility=if(st.winner>=0&&!moving&&!ioFailed&&!saving)View.VISIBLE else View.GONE
        val moveKey=legal.toString()+":"+ioFailed+":"+precision
        if(lastMoves!=moveKey){
            lastMoves=moveKey;moves.removeAllViews()
            if(ioFailed)moves.addView(button(getString(R.string.retry_save),true){retryWrite()},LinearLayout.LayoutParams(-1,dp(48)))
            else if(precision){
                val config=resources.configuration
                val wide=config.screenWidthDp>=720&&config.screenHeightDp>=480
                val split=config.orientation==Configuration.ORIENTATION_LANDSCAPE||wide
                val count=MatchLayout.precisionColumns(config.screenWidthDp,config.fontScale,split,wide)
                for(group in legal.chunked(count)){
                    val line=row()
                    for(token in group)line.addView(button(getString(R.string.token_prefix)+(token+1)){choose(token)},LinearLayout.LayoutParams(0,-2,1f))
                    moves.addView(line,LinearLayout.LayoutParams(-1,-2))
                }
            }
        }
        moves.visibility=if(ioFailed||(precision&&legal.isNotEmpty()))View.VISIBLE else View.GONE
    }
    private fun publish(operation:MatchTransaction.Operation){
        val record=checkNotNull(transaction.committed)
        val previous=session
        val next=record.snapshot
        if(operation==MatchTransaction.Operation.REPLACE||eventMatchId!=next.matchId){eventMatchId=next.matchId;matchEvents.clear();earnedThisMatch.clear()}
        if(operation==MatchTransaction.Operation.RESET)earnedThisMatch.clear()
        if(operation==MatchTransaction.Operation.SUBMIT&&previous?.snapshot?.matchId==next.matchId){
            val old=previous.snapshot
            if(old.pending==0&&next.pending in 1..6&&old.seatRolls!=next.seatRolls)
                recordEvent(getString(R.string.event_roll,playerName(previous,old.state.turn),next.pending))
            else if(old.pending>0&&next.pending==0&&old.state.positions!=next.state.positions){
                val seat=old.state.turn
                val moved=old.state.positions[seat].indices.firstOrNull{old.state.positions[seat][it]!=next.state.positions[seat][it]}
                if(moved!=null){
                    val captures=(next.captures[seat]-old.captures[seat]).coerceAtLeast(0)
                    val extra=when{
                        captures>0->getString(R.string.capture_prefix)+captures+getString(R.string.capture_suffix)
                        next.state.positions[seat][moved]==E.HOME->getString(R.string.token_home)
                        next.state.winner>=0->getString(R.string.match_complete)
                        next.state.turn==seat->getString(R.string.roll_again)
                        else->""
                    }
                    recordEvent(getString(R.string.event_move,playerName(previous,seat),moved+1)+(if(extra.isBlank())"" else " • "+extra))
                }
            }
            earnedThisMatch.addAll(record.stats.unlocked-lifetime.unlocked)
        }
        turnClock.afterCommit(previous?.snapshot,next)
        session=LudoSession(record.snapshot)
        lifetime=record.stats
        ioFailed=false
    }
    private fun writeCandidate(candidate:LudoSession,opensGame:Boolean=playing,done:(Boolean)->Unit){
        if(backupBusy||picker.busy||loading||saving||ioFailed||loadFailed||transaction.pending!=null){done(false);return}
        transaction.stageSubmit(candidate.snapshot,lifetime)
        startSave(opensGame,done)
    }
    private fun startSave(opensGame:Boolean=playing,done:(Boolean)->Unit){
        check(!saving)
        saveOpensGame=opensGame
        val candidate=checkNotNull(transaction.pending)
        val storage=store
        freezeTimer();handler.removeCallbacksAndMessages(null)
        val task=diskScope.async{
            try{storage.write(candidate)}catch(e:CancellationException){throw e}
            catch(e:Exception){reportFailure("Save",e);false}
        }
        saveTask=task
        if(playing)render() else showHome()
        awaitSave(task,candidate,done)
    }
    private fun awaitSave(task:Deferred<Boolean>,candidate:MatchTransaction.Record,done:(Boolean)->Unit){
        backupScope.launch{
            val ok=task.await()
            if(handingOffSave||destroying||isDestroyed||isFinishing)return@launch
            check(saveTask===task)
            saveTask=null
            if(ok){
                val operation=checkNotNull(transaction.pendingOperation)
                transaction.acknowledge(candidate);publish(operation)
            }
            else{ioFailed=true;message=getString(R.string.save_error)}
            done(ok)
        }
    }
    private fun retryWrite(){
        if(!ioFailed||saving||transaction.pending==null)return
        startSave(saveOpensGame){ok->
            if(ok){message="";displayFace=session?.pending?:0}
            if(if(ok)saveOpensGame else playing)showGame() else showHome()
        }
    }
    private fun canAdvance()=playing&&resumed&&!modal&&!rolling&&!moving&&!ioFailed&&!backupBusy&&!saving&&!loading&&!picker.busy
    private fun freezeTimer(){turnClock.pause();hudAvatars.values.forEach{it.fraction=-1f}}
    private fun timerPhase(s:LudoSession)=s.snapshot.matchId+":"+s.state.rolls+":"+s.state.turn+":"+s.pending
    private fun startTimer(s:LudoSession,ticket:Long){
        if(!::timerLabel.isInitialized)return
        val seconds=s.snapshot.timerSeconds
        if(seconds==0||s.isBot||s.dead()!=null||(s.pending!=0&&s.snapshot.autoMove&&s.legalMoves().size==1)){
            freezeTimer();timerLabel.visibility=View.INVISIBLE;return
        }
        turnClock.start(timerPhase(s),seconds)
        timerLabel.visibility=View.VISIBLE
        fun tick(){
            if(!canAdvance()||session!==s||ticket!=generation)return
            val left=turnClock.remaining()
            timerLabel.text=getString(R.string.time_left,(left+999)/1000)
            hudAvatars[s.state.turn]?.fraction=left/(seconds*1000f)
            if(left>0){handler.postDelayed({tick()},minOf(left,250L));return}
            freezeTimer()
            // A timed-out unrolled phase forfeits the turn. A committed die must
            // still be played legally; choose a deterministic valid token.
            if(s.pending==0){
                val candidate=LudoSession(s.snapshot);candidate.skipUnrolled()
                writeCandidate(candidate){ok->if(ok)message=getString(R.string.time_expired);render();schedule()}
            }else s.legalMoves().firstOrNull()?.let{applyMove(it)}
        }
        tick()
    }
    private fun schedule(){
        handler.removeCallbacksAndMessages(null)
        freezeTimer()
        if(::timerLabel.isInitialized)timerLabel.visibility=View.INVISIBLE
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
                    writeCandidate(candidate){ok->if(ok)message="";render();schedule()}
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
        if(::timerLabel.isInitialized)timerLabel.visibility=View.INVISIBLE
        val value=dice.roll()
        val candidate=LudoSession(s.snapshot);candidate.commitRoll(value)
        writeCandidate(candidate){ok->
            if(!ok){render();return@writeCandidate}
            val committed=session
            val ticket=generation
            if(!playing||!resumed||modal){displayFace=value;message="";render();schedule();return@writeCandidate}
            rolling=true;message="";feedback("roll",true);render()
            fun finish(){displayFace=value;rolling=false;die.showFace(value);feedback("land",true);render();schedule()}
            if(reduced||(Build.VERSION.SDK_INT>=26&&!android.animation.ValueAnimator.areAnimatorsEnabled())){finish();return@writeCandidate}
            die.tiltX=if(tilt)tiltX else 0f;die.tiltY=if(tilt)tiltY else 0f
            die.rollTo(value,TrayPhysics.Throw(force,dx,dy)){if(playing&&resumed&&!modal&&session===committed&&ticket==generation)finish()}
        }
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
        if(::timerLabel.isInitialized)timerLabel.visibility=View.INVISIBLE
        val before=s.state
        val candidate=LudoSession(s.snapshot)
        val r=candidate.move(k)
        message=when{r.state.winner>=0->getString(R.string.all_home);r.captured.isNotEmpty()->getString(R.string.capture_prefix)+r.captured.size+getString(R.string.capture_suffix);r.home->getString(R.string.token_home);r.again->getString(R.string.roll_again);else->""}
        writeCandidate(candidate){ok->
            if(!ok){render();return@writeCandidate}
            val committed=session
            val ticket=generation
            fun done(){
                moving=false
                feedback(if(r.state.winner>=0)"win" else if(r.captured.isNotEmpty())"capture" else "step",true)
                render();schedule()
            }
            if(!playing||!resumed||modal){render();schedule();return@writeCandidate}
            if(reduced||!movementEffects||(Build.VERSION.SDK_INT>=26&&!android.animation.ValueAnimator.areAnimatorsEnabled())){done();return@writeCandidate}
            moving=true;render()
            board.animateMove(before,k,r){if(playing&&resumed&&!modal&&session===committed&&ticket==generation)done()}
        }
    }
    private fun showMatchEvents(){
        if(rolling||moving||saving||loading||ioFailed)return
        showDialog(dialogBuilder().setTitle(R.string.match_events)
            .setMessage(matchEvents.joinToString("\n\n").ifBlank{getString(R.string.event_empty)})
            .setPositiveButton(R.string.done,null))
    }
    private fun dialogBuilder()=AlertDialog.Builder(this,when{
        uiTheme.darkUi->R.style.GameDialogDark
        uiTheme==GameTheme.WOOD||uiTheme==GameTheme.ROSEWOOD->R.style.GameDialogWood
        uiTheme==GameTheme.FELT||uiTheme==GameTheme.CASINO->R.style.GameDialogFelt
        else->R.style.GameDialogLight
    })
    private fun showDialog(builder:AlertDialog.Builder):AlertDialog{
        stopPresentation();modal=true;render()
        dialog?.setOnDismissListener(null);dialog?.dismiss()
        val d=builder.create();dialog=d
        d.setOnDismissListener{if(dialog===d){dialog=null;modal=false;render();schedule()}}
        d.show()
        d.window?.setBackgroundDrawable(android.graphics.drawable.InsetDrawable(rounded(uiTheme.surface,dp(18).toFloat()),dp(12)))
        return d
    }
    private fun pauseMenu(){
        if(ioFailed||saving||loading)return
        val builder=dialogBuilder();val ctx=builder.context
        val panel=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(8))}
        fun action(id:Int,art:String,run:()->Unit){
            panel.addView(androidListAction(ctx,uiTheme,cache,getString(id),art){
                dialog?.dismiss()
                run()
            },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(4)})
        }
        action(R.string.settings,"settings",::showSettings)
        action(R.string.appearance,"sun",::showAppearance)
        action(R.string.rotate_board,"restart"){
            if(!rolling&&!moving&&!saving){
                boardRotation=(boardRotation+1)%4;prefs.edit().putInt("boardRotation",boardRotation).apply()
                board.quarterTurns=boardRotation;render()
            }
        }
        action(R.string.match_events,"clock",::showMatchEvents)
        action(R.string.how_to_play,"help",::showRules)
        action(R.string.restart,"restart"){confirmNew(session?.snapshot?.versusBots==true)}
        action(R.string.home_keep,"home",::showHome)
        showDialog(builder.setTitle(R.string.paused).setView(ScrollView(ctx).apply{addView(panel)}).setPositiveButton(R.string.resume,null))
    }
    /** Legacy saves may already exceed the profile cap. Never discard a named
     * player's record silently: cancellation leaves the entire slot unchanged.
     */
    private fun confirmProfileCapacity(target:LudoSession.Snapshot,onContinue:(LudoSession.Snapshot)->Unit){
        val overflow=AdvancedStats.overflowSeats(target,lifetime.advanced.profiles)
        if(overflow.isEmpty()){onContinue(target);return}
        val names=overflow.map{target.names[it]}.distinct().joinToString(", ")
        showDialog(dialogBuilder().setTitle(R.string.progress_profiles)
            .setMessage(getString(R.string.progress_profile_overflow,names))
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.progress_continue_guests){_,_->
                if(!backupBusy&&!ioFailed&&!loadFailed&&transaction.pending==null){
                    onContinue(AdvancedStats.withOverflowGuests(target,lifetime.advanced.profiles))
                }
            })
    }
    private fun showSavedGames(){
        if(ioFailed||loadFailed)return
        val saved=transaction.committed?.saved.orEmpty()
        if(saved.isEmpty())return
        val labels=saved.map{snap->
            val names=snap.names.mapIndexed{i,n->n.ifBlank{colourName(snap.state.colours[i])}}
            names.joinToString(" / ")+" • "+getString(R.string.players)+": "+snap.state.colours.size+" • "+snap.state.rolls
        }.toTypedArray()
        fun openSaved(index:Int){
            val target=saved[index]
            showDialog(dialogBuilder().setTitle(labels[index])
                .setPositiveButton(R.string.continue_game){_,_->
                    if(!ioFailed&&!loadFailed&&transaction.committed?.saved?.any{it.matchId==target.matchId}==true){
                        confirmProfileCapacity(target){candidate->
                            if(transaction.committed?.saved?.any{it==target}==true)writeCandidate(LudoSession(candidate),opensGame=true){ok->if(ok){displayFace=candidate.pending;message="";showGame()}else showHome()}else showHome()
                        }
                    }
                }.setNegativeButton(R.string.cancel,null).setNeutralButton(R.string.delete_game){_,_->
                    showDialog(dialogBuilder().setTitle(R.string.delete_game).setMessage(R.string.delete_game_confirm)
                        .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete_game){_,_->
                            if(!ioFailed&&!loadFailed&&transaction.pending==null){
                                transaction.stageDelete(target.matchId)
                                 startSave(false){showHome()}
                            }
                        })
                })
        }
        val builder=dialogBuilder();val ctx=builder.context
        val list=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
        for((index,snap) in saved.withIndex()){
            val card=LinearLayout(ctx).apply{
                orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
                background=buttonBackground(uiTheme.surface,dp(12).toFloat());setPadding(dp(8),dp(8),dp(8),dp(8))
                minimumHeight=dp(88);isClickable=true;isFocusable=true;contentDescription=labels[index]
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
                setOnClickListener{openSaved(index)}
            }
            card.addView(LudoBoardView(ctx,theme,tableBackground).apply{
                pawnStyle=this@MainActivity.pawnStyle;quarterTurns=boardRotation;animateHints=false
                isEnabled=false;isClickable=false;isFocusable=false;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
                update(snap.state,emptyList())
            },LinearLayout.LayoutParams(dp(76),dp(76)))
            card.addView(label(labels[index],15f).apply{importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},
                LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(12)})
            list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        }
        showDialog(builder.setTitle(R.string.saved_games).setView(ScrollView(ctx).apply{addView(list)})
            .setNegativeButton(R.string.cancel,null))
    }
    private fun confirmNew(bots:Boolean){
        if(ioFailed||loadFailed)return
        if(session?.state?.winner==-1&&transaction.committed?.saved.orEmpty().size>=7){
            showDialog(dialogBuilder().setMessage(R.string.slots_full).setPositiveButton(R.string.ok,null));return
        }
        setup(bots)
    }
    private val matchSetup by lazy{MatchSetupDialog(this,cache,random,::dialogBuilder,
        {builder->showDialog(builder);checkNotNull(dialog)},::colourName)}
    private fun setup(bots:Boolean){
        matchSetup.show(bots,session,lifetime,transaction.committed?.reservedProfileKeys().orEmpty(),{!ioFailed&&!loadFailed&&transaction.pending==null}){candidate->
            writeCandidate(candidate,opensGame=true){ok->if(ok){displayFace=0;message="";showGame()} else if(playing)render() else showHome()}
        }
    }
    private fun showSettings(){
        if(saving||loading||backupBusy||picker.busy||ioFailed||loadFailed)return
        val inMatch=playing
        val builder=dialogBuilder()
        val ctx=builder.context
        val fields=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}.apply{setPadding(dp(16),dp(8),dp(16),dp(8))}
        fun section(id:Int){androidSection(fields,id,uiTheme)}
        fun toggle(id:Int,checked:Boolean)=Switch(ctx).apply{
            setText(id);isChecked=checked;minHeight=dp(48);setPadding(0,dp(6),0,dp(6))
            switchPadding=dp(12)
        }
        fun optionLabel(id:Int){fields.addView(TextView(ctx).apply{setText(id);textSize=14f;setPadding(0,dp(8),0,0)})}
        section(R.string.appearance)
        fields.addView(androidListAction(ctx,uiTheme,cache,getString(R.string.appearance),"sun"){showAppearance()})
        val chromePicker=Spinner(ctx).apply{adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,AppChrome.entries.map{getString(it.labelRes)});setSelection(chrome.ordinal);contentDescription=getString(R.string.app_chrome)}
        optionLabel(R.string.app_chrome);chromePicker.minimumHeight=dp(48);fields.addView(chromePicker)
        optionLabel(R.string.app_language)
        val language=Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,listOf(getString(R.string.system_language),"English","বাংলা","हिन्दी"))
            setSelection(AppLanguage.tags.indexOf(AppLanguage.current(this@MainActivity)).coerceAtLeast(0))
            contentDescription=getString(R.string.app_language)
        }
        language.minimumHeight=dp(48);fields.addView(language)
        val s=toggle(R.string.sound,sound)
        val h=toggle(R.string.haptics,haptics)
        val m=toggle(R.string.reduce_motion,reduced)
        val sh=toggle(R.string.shake_roll,shake).apply{isEnabled=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)!=null}
        val ti=toggle(R.string.tilt_tray,tilt).apply{isEnabled=sh.isEnabled}
        val sy=toggle(R.string.symbols,symbols)
        val pr=toggle(R.string.preview,preview)
        val speed=Spinner(ctx).apply{
            adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,listOf(getString(R.string.fast_motion),getString(R.string.normal_motion),getString(R.string.slow_motion)))
            setSelection(if(animationScale<.9f)0 else if(animationScale>1.1f)2 else 1)
            contentDescription=getString(R.string.motion_speed)
        }
        section(R.string.settings_audio)
        fields.addView(s);fields.addView(h)
        val pack=Spinner(ctx).apply{adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,SoundPack.entries.map{getString(it.labelRes)});setSelection(soundPack.ordinal);contentDescription=getString(R.string.sound_pack)}
        optionLabel(R.string.sound_pack);pack.minimumHeight=dp(48);fields.addView(pack)
        optionLabel(R.string.sound_volume)
        val volume=SeekBar(ctx).apply{max=100;progress=(soundVolume*100).toInt();contentDescription=getString(R.string.sound_volume)};fields.addView(volume)
        section(R.string.settings_display)
        val full=toggle(R.string.immersive,immersive)
        val precise=toggle(R.string.precision_controls,precision)
        val fx=toggle(R.string.layout_effects,movementEffects)
        fields.addView(full);fields.addView(precise);fields.addView(fx)
        fields.addView(m);fields.addView(sh);fields.addView(ti);fields.addView(sy);fields.addView(pr)
        optionLabel(R.string.motion_speed);speed.minimumHeight=dp(48);fields.addView(speed)
        section(R.string.render_quality)
        val rendering=Spinner(ctx).apply{adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,RenderQuality.entries.map{getString(it.labelRes)});setSelection(quality.ordinal);contentDescription=getString(R.string.render_quality)}
        rendering.minimumHeight=dp(48);fields.addView(rendering)
        fun saveSettings(){
            chrome=AppChrome.entries[chromePicker.selectedItemPosition]
            immersive=full.isChecked;precision=precise.isChecked;movementEffects=fx.isChecked;quality=RenderQuality.entries[rendering.selectedItemPosition]
            soundPack=SoundPack.entries[pack.selectedItemPosition];soundVolume=volume.progress/100f
            sound=s.isChecked;haptics=h.isChecked;reduced=m.isChecked;shake=sh.isChecked&&sh.isEnabled;tilt=ti.isChecked&&ti.isEnabled;symbols=sy.isChecked;preview=pr.isChecked;animationScale=listOf(.65f,1f,1.5f)[speed.selectedItemPosition]
            prefs.edit().putString("theme",theme.name).putBoolean("sound",sound).putBoolean("haptics",haptics).putBoolean("reduced",reduced).putBoolean("shake",shake).putBoolean("tilt",tilt).putBoolean("symbols",symbols).putBoolean("preview",preview).putFloat("animationScale",animationScale).putBoolean("immersive",immersive).putBoolean("precision",precision).putBoolean("movementEffects",movementEffects).putString("renderQuality",quality.name).putString("soundPack",soundPack.name).putFloat("soundVolume",soundVolume).putString("appChrome",chrome.name).apply()
            val chosen=AppLanguage.tags[language.selectedItemPosition]
            if(chosen!=AppLanguage.current(this)){
                stopPresentation()
                AppLanguage.select(this,chosen)
            }else if(inMatch)showGame() else showSettings()
        }
        if(inMatch){
            val settingsDialog=showDialog(builder.setTitle(getString(R.string.settings)).setView(ScrollView(ctx).apply{addView(fields)})
                .setNegativeButton(getString(R.string.cancel),null).setPositiveButton(getString(R.string.save)){_,_->saveSettings()})
            settingsDialog.window?.setLayout(-1,-1)
        }else{
            stopPresentation();playing=false;destination=Destination.SETTINGS
            val c=screen(true);c.setPadding(0,0,0,0)
            destinationHeader(R.string.settings);c.addView(fields,LinearLayout.LayoutParams(-1,-2))
            pageActions(::showHome,::saveSettings)
            homeNavigation(R.string.settings)
        }
    }
    private fun pageActions(cancel:()->Unit,save:()->Unit){
        val actions=row().apply{setPadding(dp(12),dp(4),dp(12),dp(4))}
        actions.addView(button(getString(R.string.cancel),action=cancel),LinearLayout.LayoutParams(0,-2,1f))
        actions.addView(button(getString(R.string.save),true,action=save),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(8)})
        root.addView(actions,LinearLayout.LayoutParams(-1,-2))
    }
    private fun showAppearance(){
        if(saving||loading||backupBusy||picker.busy||ioFailed||loadFailed)return
        val wasPlaying=playing
        val current=AppearanceSelection(theme,pawnStyle,diceMaterial?:if(theme.darkUi)DiceMaterial.EBONY else DiceMaterial.IVORY,tableBackground)
        val page:((LinearLayout,LinearLayout?,()->Unit)->Unit)?=if(wasPlaying)null else {fields,pinned,save->
            stopPresentation();playing=false;destination=Destination.APPEARANCE
            val c=screen(true);c.setPadding(0,0,0,0)
            destinationHeader(R.string.appearance)
            pinned?.let{root.addView(it,2,LinearLayout.LayoutParams(-1,-2))}
            c.addView(fields,LinearLayout.LayoutParams(-1,-2))
            pageActions(::showHome,save);homeNavigation(R.string.appearance)
        }
        AppearanceStudio(this,cache,prefs,::dialogBuilder,::showDialog).show(current,page){chosen->
            theme=chosen.theme;pawnStyle=chosen.pawn;diceMaterial=chosen.dice;tableBackground=chosen.background
            prefs.edit().putString("theme",theme.name).putString("pawnStyle",pawnStyle.name).putString("diceMaterial",chosen.dice.name).putString("tableBackground",tableBackground.name).apply()
            if(wasPlaying)showGame() else showAppearance()
        }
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
    private val progressDialogs by lazy{ProgressDialogs(this,cache,{uiTheme},::dialogBuilder,::showDialog,::playerName,::colourName)}
    private fun showStatistics(){
        val ready=transaction.pending==null&&!ioFailed&&!loadFailed&&transaction.committed!=null
        progressDialogs.showStatistics(lifetime,session,ready,!ioFailed&&transaction.pending==null,
            {launchBackup(false)},::confirmImport,::confirmResetStats)
    }
    private fun confirmResetStats(){
        showDialog(dialogBuilder().setTitle(R.string.progress_reset).setMessage(R.string.progress_reset_confirm)
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.progress_reset){_,_->
                if(!ioFailed&&!loadFailed&&transaction.pending==null&&transaction.committed!=null){
                    transaction.stageReset()
                     startSave(false){ok->if(ok)Toast.makeText(this,R.string.progress_done,Toast.LENGTH_SHORT).show();showHome()}
                }
            })
    }
    private fun confirmImport(){
        if(backupBusy||picker.busy||loading||saving||ioFailed||transaction.pending!=null)return
        showDialog(dialogBuilder().setTitle(R.string.progress_import).setMessage(R.string.progress_import_confirm)
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.progress_import){_,_->launchBackup(true)})
    }
    private fun launchBackup(importing:Boolean){
        if(backupBusy||picker.busy||loading||saving||ioFailed||transaction.pending!=null)return
        if(!importing&&(loadFailed||transaction.committed==null))return
        val intent=android.content.Intent(if(importing)android.content.Intent.ACTION_OPEN_DOCUMENT else android.content.Intent.ACTION_CREATE_DOCUMENT).apply{
            addCategory(android.content.Intent.CATEGORY_OPENABLE);type="application/json"
            if(!importing)putExtra(android.content.Intent.EXTRA_TITLE,"FOSS-Ludo-progress.json")
        }
        val code=if(importing)DocumentPickerState.IMPORT else DocumentPickerState.EXPORT
        picker.begin(code)
        try{
            startActivityForResult(intent,code)
            showHome()
        }catch(e:android.content.ActivityNotFoundException){
            picker.clear();reportFailure("Picker",e)
            Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()
        }catch(e:SecurityException){
            picker.clear();reportFailure("Picker",e)
            Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()
        }
    }
    @Deprecated("Activity result callback for the system document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:android.content.Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(destroying||isFinishing||isDestroyed)return
        val selected=data?.data?.takeIf{resultCode==RESULT_OK&&it.scheme=="content"&&!it.authority.isNullOrBlank()}
        if(!picker.receive(requestCode,selected?.toString()))return
        if(resultCode==RESULT_OK&&selected==null)
            Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()
        if(!processPendingDocument()&&!loading&&!saving&&!backupBusy)showHome()
    }
    /** Called from both result delivery and startup completion. */
    private fun processPendingDocument():Boolean{
        val selected=picker.takeIfReady(!loading&&!saving&&!backupBusy)?:return false
        val uri=android.net.Uri.parse(selected.uri)
        val exporting=selected.request==DocumentPickerState.EXPORT
        val exportRecord=transaction.committed
        if(ioFailed||transaction.pending!=null||(exporting&&(loadFailed||exportRecord==null))||
            uri.scheme!="content"||uri.authority.isNullOrBlank()){
            Toast.makeText(this,R.string.progress_file_error,Toast.LENGTH_LONG).show()
            showHome()
            return true
        }
        backupBusy=true
        stopPresentation()
        dialog?.setOnDismissListener(null);dialog?.dismiss();dialog=null;modal=false
        showHome()
        // The worker receives only an immutable record and application resolver.
        // No provider call or backup JSON encoding/decoding runs on the UI thread.
        val resolver=applicationContext.contentResolver
        backupScope.launch{
            try{
                if(exporting){
                    withContext(Dispatchers.IO){
                        var verified=false
                        try{
                            val bytes=ProgressBackup.encode(checkNotNull(exportRecord))
                            ensureActive()
                            checkNotNull(resolver.openOutputStream(uri,"wt")).use{it.write(bytes)}
                            ensureActive()
                            checkNotNull(resolver.openInputStream(uri)).use{ProgressBackup.verifyExport(it,bytes)}
                            verified=true
                        }finally{
                            // ACTION_CREATE_DOCUMENT creates a new document; cleanup is best effort.
                            if(!verified)runCatching{android.provider.DocumentsContract.deleteDocument(resolver,uri)}
                        }
                    }
                }else{
                    val candidate=withContext(Dispatchers.IO){
                        checkNotNull(resolver.openInputStream(uri)).use{ProgressBackup.read(it)}
                    }
                    // On Main, stage exactly one validated record. Clear the old
                    // countdown before staging so a failed write and retry also
                    // start the imported phase fresh. The private atomic commit
                    // stays serialized with all other MatchTransaction mutations.
                    turnClock.clear()
                    transaction.stageReplace(candidate)
                     loadFailed=false
                     startSave(false){ok->
                         if(ok){message="";displayFace=session?.pending?:0;Toast.makeText(this@MainActivity,R.string.progress_done,Toast.LENGTH_SHORT).show()}
                         showHome()
                     }
                     return@launch
                }
                if(!destroying&&!isDestroyed&&!isFinishing)
                    Toast.makeText(this@MainActivity,R.string.progress_done,Toast.LENGTH_SHORT).show()
            }catch(e:CancellationException){
                throw e
            }catch(e:Exception){
                reportFailure("Backup",e)
                if(!destroying&&!isDestroyed&&!isFinishing)
                    Toast.makeText(this@MainActivity,R.string.progress_file_error,Toast.LENGTH_LONG).show()
            }finally{
                backupBusy=false
                if(!destroying&&!isDestroyed&&!isFinishing)showHome()
            }
        }
        return true
    }
    private fun showAchievements(){progressDialogs.showAchievements(lifetime,session)}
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
        val animateConfetti=!reduced&&android.animation.ValueAnimator.areAnimatorsEnabled()
        val confetti=if(quality==RenderQuality.HIGH&&!flatDice()) GdxVictoryLayer(ctx,animateConfetti,animationScale)
            else VictoryParticles(ctx,animate=animateConfetti,scale=animationScale)
        celebration.addView(confetti,FrameLayout.LayoutParams(-1,-1))
        val trophy=SvgView(ctx,cache).apply{asset="results/trophy.svg"}
        celebration.addView(trophy,FrameLayout.LayoutParams(dp(112),dp(112),Gravity.CENTER))
        c.addView(celebration,LinearLayout.LayoutParams(-1,dp(150)))
        c.addView(label(E.winners(s.state).joinToString(" & "){playerName(s,it)}+getString(R.string.wins_suffix),24f).apply{
            gravity=Gravity.CENTER;setTypeface(null,android.graphics.Typeface.BOLD);setAccessibilityHeading(true)
        })
        if(s.state.mode!=E.Mode.RANKED)c.addView(icon("results/medal_1.svg",52,52))
        if(s.snapshot.startedAt>0&&s.snapshot.finishedAt>=s.snapshot.startedAt){
            val elapsed=(s.snapshot.finishedAt-s.snapshot.startedAt)/1000L
            c.addView(label(getString(R.string.victory_duration,elapsed/60,elapsed%60),16f))
        }
        val totals=listOf(getString(R.string.total_rolls).trimStart()+s.state.rolls,
            getString(R.string.victory_sixes,s.snapshot.faces[5]),
            getString(R.string.victory_captures,s.snapshot.captures.sumOf{it.toLong()}))
        for(value in totals)c.addView(label(value,16f).apply{
            gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(8))
            background=PremiumArt.card(uiTheme.surface,dp(10).toFloat());setTypeface(null,android.graphics.Typeface.BOLD)
        },LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(5)})
        // Only ranked mode has an actual complete finishing order.
        if(s.state.mode==E.Mode.RANKED&&s.state.order.size>=3&&resources.configuration.fontScale<=1.3f){
            val podium=row().apply{gravity=Gravity.BOTTOM}
            for(rank in listOf(1,0,2)){
                val seat=s.state.order[rank]
                val block=column().apply{gravity=Gravity.CENTER_HORIZONTAL}
                block.addView(icon(s.snapshot.avatars[seat].asset(s.state.colours[seat]),38,38))
                block.addView(label(playerName(s,seat),13f).apply{gravity=Gravity.CENTER})
                block.addView(label((rank+1).toString(),24f).apply{
                    gravity=Gravity.CENTER;setTextColor(Color.WHITE);background=rounded(listOf(0xFF8A651C.toInt(),0xFF546779.toInt(),0xFF895334.toInt())[rank],dp(8).toFloat())
                },LinearLayout.LayoutParams(-1,dp(listOf(72,54,40)[rank])))
                podium.addView(block,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),0,dp(3),0)})
            }
            c.addView(podium,LinearLayout.LayoutParams(-1,-2))
        }
        if(s.state.mode==E.Mode.RANKED)s.state.order.forEachIndexed{i,seat->
            val line=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            if(i<3)line.addView(icon("results/medal_"+(i+1)+".svg",40,40)) else line.addView(icon("results/finish_flag.svg",40,40))
            line.addView(TextView(ctx).apply{text=getString(R.string.rank_number,i+1,playerName(s,seat));textSize=16f},LinearLayout.LayoutParams(0,-2,1f))
            c.addView(line)
        }
        val standings=if(s.state.mode==E.Mode.RANKED)s.state.order else (E.winners(s.state)+s.state.colours.indices).distinct()
        for(seat in standings){
            val details=column().apply{
                background=rounded(uiTheme.surface,dp(12).toFloat(),colours[s.state.colours[seat].ordinal])
                setPadding(dp(10),dp(8),dp(10),dp(8))
            }
            val heading=row()
            heading.addView(icon(s.snapshot.avatars[seat].asset(s.state.colours[seat]),32,32))
            heading.addView(label(playerName(s,seat),16f).apply{setTypeface(null,android.graphics.Typeface.BOLD)},
                LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(8)})
            details.addView(heading)
            details.addView(label(s.state.positions[seat].count{it==E.HOME}.toString()+"/"+s.state.tokenCount+
                getString(R.string.home_bullet)+s.snapshot.seatRolls[seat]+getString(R.string.rolls_bullet)+
                s.snapshot.captures[seat]+getString(R.string.captures_suffix),14f,true))
            c.addView(details,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)})
        }
        if(eventMatchId==s.snapshot.matchId&&earnedThisMatch.isNotEmpty()){
            val labels=mapOf("first_roll" to R.string.first_roll,"first_home" to R.string.first_home,"first_capture" to R.string.first_capture,"match_completed" to R.string.match_completed,"ten_matches" to R.string.ten_matches,"hundred_captures" to R.string.hundred_captures,"human_victory" to R.string.human_victory)
            c.addView(label(getString(R.string.achievements),18f))
            earnedThisMatch.mapNotNull{labels[it]}.forEach{c.addView(label(getString(R.string.unlocked)+getString(it),14f))}
        }
        c.addView(Button(ctx).apply{setText(R.string.share_result);isAllCaps=false;minHeight=dp(48);setOnClickListener{shareResult(s)}},LinearLayout.LayoutParams(-1,-2))
        showDialog(builder.setTitle(getString(R.string.match_complete)).setView(ScrollView(ctx).apply{addView(c)}).setPositiveButton(getString(R.string.rematch)){_,_->
            if(ioFailed||loadFailed||transaction.pending!=null||session!==s)return@setPositiveButton
            val old=s.snapshot;val st=old.state
            val candidate=LudoSession(LudoSession.Snapshot(E.newGame(st.colours.size,st.tokenCount,st.variant,if(st.variant==E.Variant.CHOGAN)0 else random.nextInt(st.colours.size),st.colours.first(),st.rules,st.mode,secondColour=st.colours.getOrNull(1).takeIf{st.colours.size==2}),versusBots=old.versusBots,level=old.level,names=old.names,botSeats=old.botSeats,seatLevels=old.seatLevels,autoMove=old.autoMove,timerSeconds=old.timerSeconds,avatars=old.avatars))
            if(!AdvancedStats.canUse(candidate.snapshot.names.filterIndexed{i,_->i !in candidate.snapshot.botSeats},lifetime.advanced.profiles,transaction.committed?.reservedProfileKeys().orEmpty())){
                Toast.makeText(this,R.string.progress_profile_limit,Toast.LENGTH_LONG).show()
                setup(old.versusBots)
            }else writeCandidate(candidate,opensGame=true){ok->if(ok){displayFace=0;message="";showGame()}else render()}
        }.setNegativeButton(getString(R.string.home)){_,_->showHome()}.setNeutralButton(getString(R.string.close),null))
    }
    private fun showAbout(){
        val builder=dialogBuilder();val ctx=builder.context
        val content=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(12))}
        val branding=row()
        branding.addView(icon("branding/app_icon.svg",56,56))
        val copy=column().apply{setPaddingRelative(dp(12),0,0,0)}
        copy.addView(label(getString(R.string.app_name),22f).apply{setTypeface(null,android.graphics.Typeface.BOLD)})
        @Suppress("DEPRECATION")
        val version=packageManager.getPackageInfo(packageName,0).versionName.orEmpty()
        copy.addView(label(version,14f,true))
        branding.addView(copy,LinearLayout.LayoutParams(0,-2,1f));content.addView(branding)
        content.addView(label(getString(R.string.about_body),16f).apply{setPadding(0,dp(16),0,dp(8))})
        androidSection(content,R.string.licenses,uiTheme)
        for((title,file) in listOf("GPLv3" to "GPL-3.0.txt","Chogan MIT" to "Chogan-MIT.txt","Apache-2.0" to "Apache-2.0.txt","libGDX" to "LibGDX.txt")){
            content.addView(androidListAction(ctx,uiTheme,cache,title,"info"){showLicense(file)})
        }
        showDialog(builder.setTitle(R.string.about).setView(ScrollView(ctx).apply{addView(content)}).setPositiveButton(R.string.ok,null))
    }
    private fun showLicense(file:String){
        require(file in setOf("GPL-3.0.txt","Chogan-MIT.txt","Apache-2.0.txt","LibGDX.txt"))
        try{
            val license=assets.open("licenses/"+file).use{readBounded(it,64*1024)}.toString(Charsets.UTF_8)
            showDialog(dialogBuilder().setTitle(file).setMessage(license).setPositiveButton(getString(R.string.ok),null))
        }catch(e:java.io.IOException){
            reportFailure("License",e)
            Toast.makeText(this,R.string.license_read_error,Toast.LENGTH_LONG).show()
        }
    }
    // Log the failure category without exposing backup paths, names or document URIs.
    private fun reportFailure(operation:String,error:Exception){android.util.Log.w("FOSSLudo","$operation failed: ${error.javaClass.simpleName}")}
    @Deprecated("Legacy back navigation for API 24 compatibility")
    // Activity's legacy back callback is retained for API 28–32 and the existing modal/picker routing.
    @Suppress("DEPRECATION")
    override fun onBackPressed(){handleBack()}
    private fun handleBack(){
        if(backupBusy||saving||loading)return
        if(picker.busy){picker.clear();showHome();return}
        if(intro?.visible==true){intro?.dismiss();intro=null;return}
        if(ioFailed&&playing)showHome() else if(playing)pauseMenu() else if(!homePage)showHome()
        else if(Build.VERSION.SDK_INT>=31&&isTaskRoot)moveTaskToBack(false) else finishAfterTransition()
    }
}
