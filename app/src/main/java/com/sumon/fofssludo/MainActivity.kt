package com.sumon.fofssludo

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import com.caverock.androidsvg.SVG
import com.sumon.fofssludo.ludo.LudoBoardView
import com.sumon.fofssludo.ludo.LudoEngine as E
import com.sumon.fofssludo.ludo.LudoSession
import com.sumon.fofssludo.ludo.LudoSave
import java.security.SecureRandom
import kotlin.random.Random

/** Native, offline match prototype; no WebView, HTML or JavaScript runtime. */
class MainActivity:Activity(){
    private val handler=Handler(Looper.getMainLooper())
    private val dice=DiceEngine()
    private val random=SecureRandom()
    private val prefs by lazy{getSharedPreferences("ludo",MODE_PRIVATE)}
    private var session:LudoSession?=null
    private var resumed=false
    private var rolling=false
    private var ioFailed=false
    private var displayFace=0
    private var message=""
    private lateinit var status:TextView
    private lateinit var board:LudoBoardView
    private lateinit var roll:Button
    private lateinit var die:ImageView
    private lateinit var moves:LinearLayout
    private lateinit var root:LinearLayout
    private lateinit var newButton:Button

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val raw=prefs.getString("match",null)
        session=raw?.let{LudoSave.decode(it)}?.let{LudoSession(it)}
        if(raw!=null&&session==null)message="Saved match is invalid. Start a new game."
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(12),dp(12),dp(12));setBackgroundColor(0xFFFAF8EF.toInt())}
        val scroll=ScrollView(this).apply{isFillViewport=true;addView(root)}
        setContentView(scroll)
        val top=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        top.addView(TextView(this).apply{text="FOSS Ludo";textSize=24f},LinearLayout.LayoutParams(0,-2,1f))
        newButton=Button(this).apply{text="New game";setOnClickListener{confirmNew()}}
        top.addView(newButton);root.addView(top)
        status=TextView(this).apply{textSize=16f;setPadding(0,dp(10),0,dp(10))}
        root.addView(status)
        board=LudoBoardView(this).apply{onToken={choose(it)}}
        val dm=resources.displayMetrics
        val side=minOf(dm.widthPixels-dp(24),dm.heightPixels-dp(145)).coerceAtLeast(dp(150))
        root.addView(board,LinearLayout.LayoutParams(-1,side))
        val bar=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        die=ImageView(this).apply{setPadding(dp(5),dp(5),dp(5),dp(5))}
        bar.addView(die,LinearLayout.LayoutParams(dp(68),dp(68)))
        roll=Button(this).apply{text="Roll dice";setOnClickListener{throwDie()}}
        bar.addView(roll,LinearLayout.LayoutParams(0,dp(58),1f));root.addView(bar)
        moves=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        root.addView(moves)
        root.addView(Button(this).apply{text="How to play";setOnClickListener{showRules()}})
        root.addView(Button(this).apply{text="About / licenses";setOnClickListener{
            AlertDialog.Builder(this@MainActivity).setTitle("FOSS Ludo").setMessage(
                "GNU GPL v3. Ludo rules and AI adapted from Chogan (copyright 2026 Chogan / choganhq). Source: github.com/Sumon-Kayal/FOSS-Ludo"
            ).setNeutralButton("MIT notice"){_,_->showLicense("Chogan-MIT.txt")}
                .setNegativeButton("GPLv3"){_,_->showLicense("GPL-3.0.txt")}.setPositiveButton("OK",null).show()
        }})
        displayFace=session?.pending?:0
        render()
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    override fun onResume(){super.onResume();resumed=true;rolling=false;displayFace=session?.pending?:0;render();schedule()}
    override fun onPause(){resumed=false;handler.removeCallbacksAndMessages(null);rolling=false;super.onPause()}
    private fun save():Boolean{
        val s=session?:return false
        val ok=prefs.edit().putString("match",LudoSave.encode(s.snapshot)).commit()
        if(!ok){ioFailed=true;message="Could not save. Play stopped to protect the committed dice result."}
        return ok
    }
    private fun render(){
        val s=session
        val playable=s!=null&&!rolling&&!ioFailed&&s.state.winner<0
        val human=playable&&s?.isBot==false
        val legal=if(human)s!!.legalMoves() else emptyList()
        status.text=if(s==null) message.ifBlank{"Start a local or computer game."} else {
            val st=s.state
            val names=st.colours.mapIndexed{i,c->c.name.lowercase().replaceFirstChar{it.uppercase()}+
                (if(s.snapshot.versusBots&&i!=0)" (AI)" else "")}
            val line=if(st.winner>=0)names[st.winner]+" wins!" else names[st.turn]+"'s turn"
            val counts=st.positions.mapIndexed{i,row->names[i]+": "+row.count{it==E.HOME}+"/"+st.tokenCount}.joinToString("   ")
            line+"\n"+counts+"\n"+message.ifBlank{when{
                rolling->"Rolling…";s.pending!=0&&s.dead()==null->"Choose a token";else->""
            }}
        }
        board.update(s?.state,legal)
        newButton.isEnabled=!rolling
        roll.isEnabled=human&&s?.pending==0
        roll.text=if(rolling)"Rolling…" else "Roll dice"
        val face=displayFace.takeIf{it in 1..6}?:1
        die.setImageDrawable(android.graphics.drawable.PictureDrawable(
            SVG.getFromAsset(assets,"svg/dice/face_"+face+".svg").renderToPicture()))
        die.contentDescription=if(rolling)"Dice rolling" else if(displayFace==0)"Dice ready" else "Dice: "+displayFace
        moves.removeAllViews()
        for(k in legal) moves.addView(Button(this).apply{
            text="Move token "+(k+1);setOnClickListener{choose(k)}
        })
        if(ioFailed)moves.addView(Button(this).apply{text="Retry save";setOnClickListener{
            ioFailed=false;if(save())message="";render();schedule()
        }})
    }
    private fun schedule(){
        handler.removeCallbacksAndMessages(null)
        val s=session?:return
        if(!resumed||rolling||ioFailed||s.state.winner>=0)return
        if(s.pending!=0){
            val dead=s.dead()
            if(dead!=null){
                message=if(dead==E.Dead.THREE_SIXES)"Three sixes: turn lost" else "No legal move"
                render()
                handler.postDelayed({
                    s.pass();if(save())message="";render();schedule()
                },650)
            }else if(s.isBot){
                handler.postDelayed({val k=s.botMove();if(k!=null)applyMove(k)},420)
            }
        }else if(s.isBot)handler.postDelayed({throwDie()},650)
    }
    private fun throwDie(){
        val s=session?:return
        if(!resumed||rolling||ioFailed||s.pending!=0||s.state.winner>=0)return
        val value=dice.roll()
        s.commitRoll(value)
        if(!save()){render();return}
        rolling=true;message="";render()
        // Secure result already persisted; previews are presentation only.
        fun frame(i:Int){
            if(!resumed)return
            if(i==12){
                displayFace=value;render()
                handler.postDelayed({rolling=false;render();schedule()},200L);return
            }
            displayFace=Random.nextInt(1,7);render()
            handler.postDelayed({frame(i+1)},if(i<10)80L else 100L)
        }
        frame(0)
    }
    private fun choose(k:Int){
        val s=session?:return
        if(!resumed||rolling||ioFailed||s.isBot||s.pending==0||s.dead()!=null)return
        if(!E.canMove(s.state,k,s.pending))return
        applyMove(k)
    }
    private fun applyMove(k:Int){
        val s=session?:return
        if(ioFailed||rolling)return
        val r=s.move(k)
        message=when{r.state.winner>=0->"All tokens home";r.captured.isNotEmpty()->"Captured "+r.captured.size+" token(s)";r.home->"Token reached home";r.again->"Roll again";else->""}
        save();render();schedule()
    }
    private fun confirmNew(){
        if(rolling)return
        handler.removeCallbacksAndMessages(null)
        if(session?.state?.winner==-1)AlertDialog.Builder(this).setMessage("Replace the current match?")
            .setNegativeButton("Cancel"){_,_->schedule()}.setPositiveButton("New game"){_,_->setup()}
            .setOnCancelListener{schedule()}.show()
        else setup()
    }
    private fun setup(){
        val fields=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),0,dp(20),0)}
        fun options(label:String,values:List<String>,selected:Int=0):Spinner{
            fields.addView(TextView(this).apply{text=label})
            val sp=Spinner(this);sp.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,values)
            fields.addView(sp);sp.setSelection(selected);return sp
        }
        val people=options("Players",listOf("2","3","4"),2)
        val pieces=options("Tokens per player",listOf("Quick — 2","Full — 4"),1)
        val mode=options("Mode",listOf("Pass and play","Against computers"))
        val difficulty=options("AI difficulty",listOf("Easy","Medium","Hard"),1)
        val rules=options("Rules",listOf("Chogan classic","FOSS classic","Traditional (blockades)"))
        handler.removeCallbacksAndMessages(null)
        AlertDialog.Builder(this).setTitle("New Ludo game").setView(fields)
            .setNegativeButton("Cancel"){_,_->schedule()}
            .setPositiveButton("Start"){_,_->
                val players=people.selectedItemPosition+2
                val count=if(pieces.selectedItemPosition==0)2 else 4
                val variant=E.Variant.entries[rules.selectedItemPosition]
                val first=if(variant==E.Variant.CHOGAN)0 else random.nextInt(players)
                session=LudoSession(LudoSession.Snapshot(E.newGame(players,count,variant,first),
                    versusBots=mode.selectedItemPosition==1,level=E.Level.entries[difficulty.selectedItemPosition]))
                rolling=false;ioFailed=false;displayFace=0;message="";save();render();schedule()
            }.setOnCancelListener{schedule()}.show()
    }
    private fun showLicense(file:String){
        val text=assets.open("licenses/"+file).bufferedReader().use{it.readText()}
        AlertDialog.Builder(this).setTitle(file).setMessage(text).setPositiveButton("OK",null).show()
    }
    private fun showRules(){
        AlertDialog.Builder(this).setTitle("How to play").setMessage(
            "Roll a six to leave the yard. Move a token by the rolled value. Land on an opponent to capture it unless the square is safe. Exact roll to finish. Three consecutive sixes end the turn. Chogan classic grants another roll after a capture or reaching home. FOSS classic grants another roll for sixes, even when no move exists. Traditional mode uses blockades: two or more same-colour tokens on an ordinary track square stop opposing tokens from passing or landing there. Safe squares are exempt. Traditional mode grants bonus rolls for usable sixes only."
        ).setPositiveButton("OK",null).show()
    }
}
