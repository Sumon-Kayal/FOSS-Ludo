package com.sumon.fossludo.ludo

import android.content.Context
import android.animation.ValueAnimator
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import com.caverock.androidsvg.SVG
import kotlin.math.hypot
import com.sumon.fossludo.ui.GameTheme
import com.sumon.fossludo.ui.PawnStyle
import com.sumon.fossludo.ui.TableBackground
import android.graphics.Color
import com.sumon.fossludo.R
import com.sumon.fossludo.ludo.LudoEngine as E

/** Renders the editable FOSS Ludo SVG artwork, with game state supplied by Kotlin. */
class LudoBoardView(context:Context,theme:GameTheme=GameTheme.LIGHT,background:TableBackground=TableBackground.AUTO):View(context) {
    var pawnStyle=PawnStyle.CLASSIC
        set(value){field=value;invalidate()}
    var quarterTurns=0
        set(value){field=value.mod(4);touch=null;invalidate()}
    var effects=true
    var precisionMagnifier=false
    private var magnifyAt:BoardGeometry.Point?=null
    private val magnifyRect=RectF()
    private var capturePoint:BoardGeometry.Point?=null
    var dimUnused=true
    private val pawnPaint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val pawnPath=android.graphics.Path()
    private val pawnColours=intArrayOf(0xFFDC393E.toInt(),0xFF24985B.toInt(),0xFFE8B523.toInt(),0xFF2876CB.toInt())
    private val board=SVG.getFromAsset(context.assets,when(theme){
        GameTheme.LIGHT->"svg/board/ludo_board.svg"
        else->"svg/board/ludo_board_"+theme.name.lowercase(java.util.Locale.ROOT)+".svg"
    }).renderToPicture()
    private val texture=SVG.getFromAsset(context.assets,"svg/"+background.path(theme)).renderToPicture()
    private val overlays=com.sumon.fossludo.ui.SvgAssetCache(context)
    private val rings=E.Colour.entries.associateWith{overlays.picture("board/overlays/"+it.name.lowercase(java.util.Locale.ROOT)+"_turn_ring.svg")}
    private val legalArt=E.Colour.entries.associateWith{overlays.picture("board/overlays/"+it.name.lowercase(java.util.Locale.ROOT)+"_legal_move.svg")}
    private val blockedArt=overlays.picture("board/overlays/blocked.svg")
    private val captureArt=overlays.picture("board/overlays/capture.svg")
    private val finished=E.Colour.entries.associateWith{
        SVG.getFromAsset(context.assets,"svg/tokens/"+it.name.lowercase(java.util.Locale.ROOT)+"_finished.svg").renderToPicture()
    }
    private val tokens=E.Colour.entries.associateWith {
        SVG.getFromAsset(context.assets,"svg/tokens/"+it.name.lowercase(java.util.Locale.ROOT)+"_flat.svg").renderToPicture()
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var state:E.State?=null
    private var spots=emptyList<BoardGeometry.Spot>()
    private val area=RectF()
    private val drawRect=RectF()
    private var blockadeCells=emptyList<Int>()
    private var lastLegal=emptyList<Int>()
    private var keyboardSelection:Int?=null
    private var lastPreview=true
    private val symbolLabels=Array(4){seat->Array(4){token->arrayOf("●","▲","■","◆")[seat]+(token+1)}}
    private var touch:BoardGeometry.Spot?=null
    private var touchX=0f
    private var touchY=0f
    var animateHints=true
    private var stackBadges:List<Pair<BoardGeometry.Point,Int>> = emptyList()
    var showSymbols=false
    var showPreview=true
    var animationScale=1f
    private var pendingFace=0
    private var destinations:List<Pair<BoardGeometry.Point,Boolean>> = emptyList()
    private var animator:ValueAnimator?=null
    private var transient:List<BoardGeometry.Spot>?=null
    private var moveTrail:List<BoardGeometry.Point> = emptyList()
    private var trailUntil=0L
    fun cancelMotion(){touch=null;magnifyAt=null;capturePoint=null;val a=animator;animator=null;a?.cancel();transient=null;moveTrail=emptyList();invalidate()}
    fun animateMove(before:E.State,token:Int,move:E.Move,done:()->Unit){
        cancelMotion()
        update(before,emptyList())
        val seat=before.turn
        val from=BoardGeometry.spots(before,emptyList()).first{it.seat==seat&&it.token==token}
        val path=listOf(from.centre)+move.steps.map{BoardGeometry.point(before.colours[seat],token,it,before.tokenCount)}
        if(effects){moveTrail=path;trailUntil=Long.MAX_VALUE;capturePoint=path.lastOrNull().takeIf{move.captured.isNotEmpty()}}
        val initial=BoardGeometry.spots(before,emptyList())
        val target=BoardGeometry.spots(move.state,emptyList())
        val duration=move.steps.size*125L
        val captureTime=if(move.captured.isEmpty())0L else 280L
        val a=ValueAnimator.ofFloat(0f,1f).apply{this.duration=((duration+captureTime)*animationScale).toLong();interpolator=android.view.animation.LinearInterpolator()}
        animator=a
        a.addUpdateListener{
            if(animator!==a)return@addUpdateListener
            val elapsed=it.animatedFraction*(duration+captureTime)
            val progress=(elapsed/duration).coerceIn(0f,1f)*move.steps.size
            val index=progress.toInt().coerceAtMost(path.size-2)
            val fraction=(progress-index).coerceIn(0f,1f)
            fun mix(p:BoardGeometry.Point,q:BoardGeometry.Point,f:Float)=BoardGeometry.Point(p.x+(q.x-p.x)*f,p.y+(q.y-p.y)*f)
            val flat=mix(path[index],path[index+1],fraction)
            val p=if(elapsed<duration)flat.copy(y=flat.y-(kotlin.math.sin(Math.PI*fraction)*.14).toFloat()) else flat
            transient=initial.map{spot->
                if(spot.seat==seat&&spot.token==token)spot.copy(centre=p,movable=false)
                else if(captureTime>0&&elapsed>=duration&&move.captured.any{c->c.seat==spot.seat&&c.token==spot.token}){
                    val end=target.first{t->t.seat==spot.seat&&t.token==spot.token}
                    spot.copy(centre=mix(spot.centre,end.centre,((elapsed-duration)/captureTime).coerceIn(0f,1f)))
                }else spot
            };invalidate()
        }
        a.addListener(object:AnimatorListenerAdapter(){override fun onAnimationEnd(animation:Animator){
            if(animator!==a)return
            animator=null;transient=null;trailUntil=android.os.SystemClock.uptimeMillis()+1000L;update(move.state,emptyList());postInvalidateDelayed(1000L);done()
        }})
        a.start()
    }
    var onToken:((Int)->Unit)?=null

    init { isClickable=true;isFocusable=true;contentDescription=context.getString(R.string.board_description) }
    override fun onFocusChanged(gainFocus:Boolean,direction:Int,previouslyFocusedRect:android.graphics.Rect?){
        super.onFocusChanged(gainFocus,direction,previouslyFocusedRect)
        if(gainFocus)keyboardSelection=BoardGeometry.keyboardToken(lastLegal,keyboardSelection)
        invalidate()
    }
    override fun onKeyDown(keyCode:Int,event:KeyEvent):Boolean{
        if(animator==null&&lastLegal.isNotEmpty()){
            when(keyCode){
                KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT->{
                    keyboardSelection=BoardGeometry.keyboardToken(lastLegal,keyboardSelection,
                        if(keyCode==KeyEvent.KEYCODE_DPAD_LEFT)-1 else 1)
                    invalidate()
                    return true
                }
                KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_DPAD_CENTER->{
                    val select=onToken?:return super.onKeyDown(keyCode,event)
                    if(event.repeatCount==0)BoardGeometry.keyboardToken(lastLegal,keyboardSelection)?.let(select)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode,event)
    }
    override fun onInitializeAccessibilityNodeInfo(info:android.view.accessibility.AccessibilityNodeInfo){
        super.onInitializeAccessibilityNodeInfo(info)
        val s=state
        if(animator==null&&s!=null&&pendingFace in 1..6)for(k in lastLegal){
            val move=E.play(s,k,pendingFace)?:continue
            val outcome=when{
                move.home->context.getString(R.string.token_home)
                move.captured.isNotEmpty()->context.getString(R.string.capture_prefix)+move.captured.size+context.getString(R.string.capture_suffix)
                else->context.getString(R.string.advance_steps,pendingFace)
            }
            val label=context.getString(R.string.token_prefix)+(k+1)+" • "+outcome
            info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(0x01ff0000+k,label))
        }
    }
    override fun performAccessibilityAction(action:Int,arguments:android.os.Bundle?):Boolean{
        val k=action-0x01ff0000
        if(k in 0..3){
            if(animator!=null||k !in lastLegal)return false
            val select=onToken?:return false
            select(k);return true
        }
        return super.performAccessibilityAction(action,arguments)
    }
    fun update(s:E.State?,legal:List<Int>,face:Int=0){
        touch=null;magnifyAt=null
        if(state==s&&lastLegal==legal&&pendingFace==face&&lastPreview==showPreview){invalidate();return}
        if(state!=s)blockadeCells=s?.let{st->st.colours.indices.flatMap{E.blockades(st,it)}}?:emptyList()
        val actionsChanged=lastLegal!=legal||(legal.isNotEmpty()&&(state!=s||pendingFace!=face))
        if(state!=s)stackBadges=s?.let{BoardGeometry.stackBadges(it)}?:emptyList()
        if(state!=s||pendingFace!=face)keyboardSelection=null
        keyboardSelection=BoardGeometry.keyboardToken(legal,keyboardSelection)
        state=s;lastLegal=legal.toList();lastPreview=showPreview
        spots=s?.let{BoardGeometry.spots(it,legal)}?:emptyList();pendingFace=face
        destinations=if(s!=null&&showPreview&&face in 1..6)legal.mapNotNull{k->
            E.play(s,k,face)?.let{r->BoardGeometry.point(s.colours[s.turn],k,r.state.positions[s.turn][k],s.tokenCount) to r.captured.isNotEmpty()}
        }.distinct() else emptyList()
        if(actionsChanged)sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        invalidate()
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val size=minOf(width,height).toFloat()
        if(size<=0)return
        val x=(width-size)/2;val y=(height-size)/2
        area.set(x,y,x+size,y+size)
        drawRect.set(0f,0f,width.toFloat(),height.toFloat());canvas.drawPicture(texture,drawRect)
        drawBoard(canvas,size,x,y)
        magnifyAt?.takeIf{precisionMagnifier}?.let{p->
            val lens=minOf(size*.42f,resources.displayMetrics.density*160f)
            if(lens>0f){
                val left=if(p.x<area.centerX())area.right-lens else area.left
                val top=if(p.y<area.centerY())area.bottom-lens else area.top
                magnifyRect.set(left,top,left+lens,top+lens)
                canvas.save();canvas.clipRect(magnifyRect);canvas.drawColor(Color.WHITE)
                canvas.translate(magnifyRect.centerX(),magnifyRect.centerY());canvas.scale(2f,2f);canvas.translate(-p.x,-p.y)
                drawBoard(canvas,size,x,y);canvas.restore()
                paint.style=Paint.Style.STROKE;paint.strokeWidth=resources.displayMetrics.density*3;paint.color=Color.BLACK;canvas.drawRect(magnifyRect,paint);paint.style=Paint.Style.FILL
            }
        }
    }
    private fun drawBoard(canvas:Canvas,size:Float,x:Float,y:Float){
        val s=state
        canvas.save()
        canvas.rotate(quarterTurns*90f,area.centerX(),area.centerY())
        canvas.drawPicture(board,area)
        if(s==null){canvas.restore();return}
        val unit=size/15
        if(dimUnused){
            paint.style=Paint.Style.FILL;paint.color=0x660F172A
            for(colour in E.Colour.entries.filter{it !in s.colours}){
                val left=if(colour==E.Colour.GREEN||colour==E.Colour.YELLOW)9 else 0
                val top=if(colour==E.Colour.YELLOW||colour==E.Colour.BLUE)9 else 0
                canvas.drawRect(x+left*unit,y+top*unit,x+(left+6)*unit,y+(top+6)*unit,paint)
            }
        }
        if(effects&&android.os.SystemClock.uptimeMillis()<trailUntil){
            paint.style=Paint.Style.STROKE
            for(i in 1 until moveTrail.size){val a=moveTrail[i-1];val b=moveTrail[i];paint.strokeWidth=unit*.16f;paint.color=0xB0000000.toInt();canvas.drawLine(x+a.x*unit,y+a.y*unit,x+b.x*unit,y+b.y*unit,paint);paint.strokeWidth=unit*.08f;paint.color=Color.WHITE;canvas.drawLine(x+a.x*unit,y+a.y*unit,x+b.x*unit,y+b.y*unit,paint)}
            capturePoint?.let{p->if(animator==null){paint.strokeWidth=unit*.09f;paint.color=0xFFDC393E.toInt();canvas.drawCircle(x+p.x*unit,y+p.y*unit,unit*.60f,paint)}}
            paint.style=Paint.Style.FILL
        }
        // Blockades use the same coordinate map as move validation.
        for(index in blockadeCells){
            val cell=E.track[index]
            blockedArt?.let{drawRect.set(x+cell.x*unit,y+cell.y*unit,x+(cell.x+1)*unit,y+(cell.y+1)*unit);canvas.drawPicture(it,drawRect)}
            paint.color=0xFF172338.toInt()
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=unit*.085f
            canvas.drawRoundRect(x+(cell.x+.07f)*unit,y+(cell.y+.07f)*unit,
                x+(cell.x+.93f)*unit,y+(cell.y+.93f)*unit,unit*.12f,unit*.12f,paint)
            paint.style=Paint.Style.FILL
        }
        for((point,capture) in destinations){
            val px=x+point.x*unit;val py=y+point.y*unit
            (if(capture)captureArt else legalArt[s.colours[s.turn]])?.let{
                drawRect.set(px-unit*.30f,py-unit*.30f,px+unit*.30f,py+unit*.30f);canvas.drawPicture(it,drawRect)
            }
            paint.style=Paint.Style.STROKE;paint.strokeWidth=unit*.07f
            paint.color=if(capture)0xFFB91C1C.toInt() else Color.WHITE
            canvas.drawCircle(px,py,unit*.36f,paint)
            paint.color=Color.BLACK;canvas.drawCircle(px,py,unit*.43f,paint)
            if(capture){canvas.drawLine(px-unit*.2f,py-unit*.2f,px+unit*.2f,py+unit*.2f,paint);canvas.drawLine(px+unit*.2f,py-unit*.2f,px-unit*.2f,py+unit*.2f,paint)}
            paint.style=Paint.Style.FILL
        }
        val pulse=animateHints&&animationScale>0f&&(android.os.Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled())&&lastLegal.isNotEmpty()&&transient==null&&hasWindowFocus()
        val halo=if(pulse)1.42f+(.14*kotlin.math.sin(android.os.SystemClock.uptimeMillis()/220.0)).toFloat() else 1.42f
        for(t in transient?:spots){
            val px=x+t.centre.x*unit;val py=y+t.centre.y*unit
            val r=t.radius*unit
            if(t.movable){
                rings[s.colours[t.seat]]?.let{drawRect.set(px-r*halo,py-r*halo,px+r*halo,py+r*halo);canvas.drawPicture(it,drawRect)}
                paint.color=0xFF172338.toInt();paint.style=Paint.Style.STROKE
                paint.strokeWidth=unit*.075f;canvas.drawCircle(px,py,r*1.36f,paint)
                paint.style=Paint.Style.FILL
            }
            val art=if(transient==null&&s.positions[t.seat][t.token]==E.HOME)finished else tokens
            drawRect.set(px-r,py-r,px+r,py+r)
            if(pawnStyle==PawnStyle.CLASSIC||(transient==null&&s.positions[t.seat][t.token]==E.HOME))canvas.drawPicture(checkNotNull(art[s.colours[t.seat]]),drawRect)
            else drawPawn(canvas,px,py,r,pawnColours[s.colours[t.seat].ordinal])
            // Optional colour-independent markings; ordinary play uses direct touch.
            if(showSymbols&&r>=5f){
                paint.style=Paint.Style.FILL;paint.color=Color.WHITE
                paint.textAlign=Paint.Align.CENTER;paint.textSize=r*.95f
                paint.typeface=android.graphics.Typeface.DEFAULT_BOLD
                paint.setShadowLayer(1.5f,0f,0f,Color.BLACK)
                val marker=symbolLabels[s.colours[t.seat].ordinal][t.token]
                canvas.save();canvas.rotate(-quarterTurns*90f,px,py);canvas.drawText(marker,px,py-(paint.ascent()+paint.descent())/2,paint);canvas.restore()
                paint.clearShadowLayer()
            }
        }
        if(isFocused&&transient==null){
            spots.firstOrNull{it.movable&&it.token==keyboardSelection}?.let{t->
                val px=x+t.centre.x*unit;val py=y+t.centre.y*unit
                val radius=t.radius*unit*1.52f
                paint.style=Paint.Style.STROKE
                paint.color=Color.BLACK;paint.strokeWidth=unit*.13f
                canvas.drawCircle(px,py,radius,paint)
                paint.color=Color.WHITE;paint.strokeWidth=unit*.065f
                canvas.drawCircle(px,py,radius,paint)
                paint.style=Paint.Style.FILL
            }
        }
        if(transient==null)for((point,count) in stackBadges){
            val px=x+(point.x+.30f)*unit;val py=y+(point.y-.36f)*unit
            paint.style=Paint.Style.FILL;paint.color=0xFF172338.toInt()
            canvas.drawRoundRect(px-unit*.29f,py-unit*.19f,px+unit*.29f,py+unit*.19f,unit*.10f,unit*.10f,paint)
            paint.color=Color.WHITE;paint.textSize=unit*.28f;paint.textAlign=Paint.Align.CENTER;paint.typeface=android.graphics.Typeface.DEFAULT_BOLD
            canvas.save();canvas.rotate(-quarterTurns*90f,px,py);canvas.drawText("×$count",px,py-(paint.ascent()+paint.descent())/2,paint);canvas.restore()
        }
        canvas.restore()
        if(pulse&&isShown)postInvalidateOnAnimation()
    }
    private fun drawPawn(c:Canvas,x:Float,y:Float,r:Float,colour:Int){
        val p=pawnPaint;p.shader=null;p.style=Paint.Style.FILL;p.color=Color.BLACK
        c.drawCircle(x,y,r,p)
        p.color=colour
        when(pawnStyle){
            PawnStyle.PIN->{pawnPath.rewind();pawnPath.moveTo(x,y+r);pawnPath.lineTo(x-r*.7f,y);pawnPath.lineTo(x+r*.7f,y);pawnPath.close();c.drawPath(pawnPath,p);c.drawCircle(x,y-r*.18f,r*.72f,p)}
            PawnStyle.GEM->{pawnPath.rewind();pawnPath.moveTo(x,y-r*.9f);pawnPath.lineTo(x+r*.9f,y);pawnPath.lineTo(x,y+r*.9f);pawnPath.lineTo(x-r*.9f,y);pawnPath.close();c.drawPath(pawnPath,p);p.color=0x88FFFFFF.toInt();c.drawLine(x,y-r*.7f,x,y+r*.7f,p)}
            PawnStyle.NEON->{p.style=Paint.Style.STROKE;p.strokeWidth=r*.30f;c.drawCircle(x,y,r*.77f,p)}
            else->{
                if(pawnStyle==PawnStyle.WOODEN)p.shader=android.graphics.LinearGradient(x-r,y-r,x+r,y+r,intArrayOf(colour,0xFF81522B.toInt(),colour),null,android.graphics.Shader.TileMode.CLAMP)
                c.drawCircle(x,y,r*.85f,p);p.shader=null
                if(pawnStyle==PawnStyle.ROYAL||pawnStyle==PawnStyle.COIN){p.color=0xFFF8D780.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=r*.14f;c.drawCircle(x,y,r*.56f,p);p.style=Paint.Style.FILL;if(pawnStyle==PawnStyle.ROYAL)c.drawRect(x-r*.32f,y-r*.15f,x+r*.32f,y+r*.30f,p)}
                if(pawnStyle==PawnStyle.WOODEN){p.color=0x66FFFFFF;p.strokeWidth=r*.12f;c.drawLine(x-r*.4f,y-r*.35f,x+r*.4f,y+r*.35f,p)}
            }
        };p.style=Paint.Style.FILL
    }
    override fun onWindowFocusChanged(hasWindowFocus:Boolean){super.onWindowFocusChanged(hasWindowFocus);invalidate()}
    private fun hit(x:Float,y:Float):BoardGeometry.Spot?{
        if(animator!=null||area.width()<=0||!area.contains(x,y))return null
        val point=BoardGeometry.unrotate(BoardGeometry.Point((x-area.left)/area.width()*15,(y-area.top)/area.height()*15),quarterTurns)
        return BoardGeometry.hit(spots,point.x,point.y)
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{touch=hit(event.x,event.y);touchX=event.x;touchY=event.y;if(precisionMagnifier&&lastLegal.isNotEmpty()&&area.contains(event.x,event.y)){magnifyAt=BoardGeometry.Point(event.x,event.y);invalidate()};return true}
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_CANCEL->{touch=null;magnifyAt=null;invalidate();return true}
            MotionEvent.ACTION_MOVE->{
                val slop=android.view.ViewConfiguration.get(context).scaledTouchSlop
                if(hypot(event.x-touchX,event.y-touchY)>slop){touch=null;magnifyAt=null;invalidate()}
                return true
            }
            MotionEvent.ACTION_UP->{
                val initial=touch;touch=null;magnifyAt=null;invalidate()
                val selected=hit(event.x,event.y)
                if(initial!=null&&initial==selected){performClick();onToken?.invoke(initial.token)}
                return true
            }
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
