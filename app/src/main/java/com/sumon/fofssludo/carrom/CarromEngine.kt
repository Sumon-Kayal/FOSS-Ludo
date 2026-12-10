/*
 * Adapted from Chogan Carrom and shared cue physics.
 * Copyright (c) 2026 Chogan (choganhq).
 * Original MIT notice: see third-party/chogan-MIT.txt.
 * FOSS Ludo modifications are distributed under GPLv3.
 */
package com.sumon.fofssludo.carrom

import kotlin.math.*

object CarromEngine {
    const val SIZE = 100.0
    const val COIN_RADIUS = 2.4
    const val STRIKER_RADIUS = 3.2
    const val POCKET_RADIUS = 3.7
    const val BASE = 14.0
    const val MIN_X = 20.0
    const val MAX_X = 80.0
    const val STEP = 1.0 / 300.0
    const val MAX_TICKS = 12000
    const val MAX_SHOTS = 200
    private const val ROLL_A = 26.0
    private const val ROLL_B = 1.4

    data class Point(val x: Double, val y: Double)
    val pockets = listOf(Point(4.0,4.0), Point(96.0,4.0), Point(4.0,96.0), Point(96.0,96.0))
    data class Body(val id: Int, var x: Double, var y: Double,
                    var vx: Double = 0.0, var vy: Double = 0.0, var inPlay: Boolean = true) {
        val radius get() = if (id == 0) STRIKER_RADIUS else COIN_RADIUS
        val mass get() = if (id == 0) 2.4 else 1.0
        val moving get() = vx != 0.0 || vy != 0.0
    }
    data class Board(var bodies: MutableList<Body>, var turn: Int = 0, var shots: Int = 0,
                     var queenBy: Int = -1, var pending: Int = -1,
                     val debt: IntArray = intArrayOf(0,0),
                     val strikerX: DoubleArray = doubleArrayOf(50.0,50.0),
                     var winner: Int = -1, var over: Boolean = false, var draw: Boolean = false) {
        fun deepCopy() = copy(bodies = bodies.map { it.copy() }.toMutableList(),
            debt = debt.copyOf(), strikerX = strikerX.copyOf())
    }
    data class Aim(val x: Double, val angle: Double, val power: Double)
    data class Drop(val id: Int, val pocket: Int, val x: Double, val y: Double)
    class Shot internal constructor(internal val owner: Board, val by: Int,
                                    internal val shotNumber: Int, val bodies: MutableList<Body>) {
        val potted = mutableListOf<Int>()
        val drops = mutableListOf<Drop>()
        var hits = 0; internal set
        var cushions = 0; internal set
        var ticks = 0; internal set
        var moving = true; internal set
        internal var resolved = false
    }
    data class Event(val by: Int, val potted: List<Int>, val mine: Int, val theirs: Int,
                     val queen: Boolean, var foul: Boolean = false, var striker: Boolean = false,
                     var early: Boolean = false, var earlyOp: Boolean = false,
                     var covered: Boolean = false, var queenBack: Boolean = false,
                     var owe: Boolean = false, var paid: Int = 0, var again: Boolean = false,
                     var win: Int = -1, var points: Int = 0, var draw: Boolean = false)

    fun sideOf(id: Int) = when (id) { in 2..10 -> 0; in 11..19 -> 1; else -> -1 }
    fun baseY(side: Int) = if (side == 0) SIZE - BASE else BASE
    fun left(m: Board, side: Int) = m.bodies.count { it.inPlay && sideOf(it.id) == side }
    fun points(m: Board, side: Int) = left(m,1-side) + if (m.queenBy == side) 3 else 0

    fun board(): Board {
        val b = mutableListOf(Body(0,50.0,baseY(0)), Body(1,50.0,50.0))
        val d = 2 * COIN_RADIUS + 0.04
        var white = 2
        var black = 11
        fun ring(radius: Double, offset: Double, evenWhite: Boolean) {
            for (i in 0..5) {
                val a = PI/2 + offset + i*PI/3
                val id = if ((i%2 == 0) == evenWhite) white++ else black++
                b.add(Body(id,50+cos(a)*radius,50+sin(a)*radius))
            }
        }
        ring(d,0.0,true); ring(2*d,0.0,false); ring(d*sqrt(3.0),PI/6,true)
        return Board(b.sortedBy { it.id }.toMutableList())
    }

    fun canPlace(m: Board, x: Double): Boolean =
        x.isFinite() && x in MIN_X..MAX_X &&
            m.bodies.drop(1).none { it.inPlay && hypot(it.x-x,it.y-baseY(m.turn)) < STRIKER_RADIUS+COIN_RADIUS }

    fun freeX(m: Board, desired: Double): Double? {
        if (!desired.isFinite()) return null
        val x = desired.coerceIn(MIN_X,MAX_X)
        for (i in 0..240) {
            val d = i*0.25
            if (canPlace(m,x-d)) return x-d
            if (canPlace(m,x+d)) return x+d
        }
        return null
    }

    fun place(m: Board, x: Double): Boolean {
        if (!canPlace(m,x)) return false
        m.bodies[0].apply { this.x=x; y=baseY(m.turn); vx=0.0; vy=0.0; inPlay=true }
        m.strikerX[m.turn]=x
        return true
    }
    fun powerOf(pull: Double) = if (pull.isFinite()) (pull/30).coerceIn(0.0,1.0) else 0.0
    fun speedOf(power: Double) = 15+325*power.coerceIn(0.0,1.0)
    fun slide(v: Double) = v/ROLL_B - ROLL_A/(ROLL_B*ROLL_B)*ln(1+ROLL_B*v/ROLL_A)
    fun powerFor(distance: Double): Double {
        var lo=0.0; var hi=1.0
        repeat(30) { val mid=(lo+hi)/2; if (slide(speedOf(mid))<distance) lo=mid else hi=mid }
        return hi
    }

    fun shoot(m: Board, aim: Aim): Shot? {
        if (m.over || !aim.angle.isFinite() || !aim.power.isFinite() ||
            aim.power <= 0 || aim.power > 1 || !place(m,aim.x)) return null
        val b=m.bodies.map { it.copy() }.toMutableList()
        val v=speedOf(aim.power)
        b[0].vx=cos(aim.angle)*v; b[0].vy=sin(aim.angle)*v
        return Shot(m,m.turn,m.shots,b)
    }

    /** A fixed 1/300 s step. UI frame rate must not alter the physics. */
    fun step(s: Shot): Boolean {
        if (!s.moving) return false
        s.hits=0; s.cushions=0; s.drops.clear()
        val b=s.bodies
        for (p in b) if (p.inPlay && p.moving) { p.x+=p.vx*STEP; p.y+=p.vy*STEP }
        for (i in b.indices) {
            val p=b[i]
            if (!p.inPlay) continue
            var pm=p.moving
            for (j in i+1 until b.size) {
                val q=b[j]
                if (!q.inPlay || (!pm && !q.moving)) continue
                val rr=p.radius+q.radius
                val dx=q.x-p.x; val dy=q.y-p.y
                val dd=dx*dx+dy*dy
                if (dd>=rr*rr) continue
                val d=sqrt(dd)
                val nx=if(d>1e-9) dx/d else 1.0
                val ny=if(d>1e-9) dy/d else 0.0
                val vn=(p.vx-q.vx)*nx+(p.vy-q.vy)*ny
                if(vn>0) {
                    val impulse=vn*1.9/(1/p.mass+1/q.mass)
                    p.vx-=impulse/p.mass*nx; p.vy-=impulse/p.mass*ny
                    q.vx+=impulse/q.mass*nx; q.vy+=impulse/q.mass*ny
                    pm=true; s.hits++
                }
                val overlap=rr-d
                val a=overlap*q.mass/(p.mass+q.mass)
                val c=overlap*p.mass/(p.mass+q.mass)
                p.x-=nx*a; p.y-=ny*a; q.x+=nx*c; q.y+=ny*c
            }
        }
        // Axis-aligned solid cushions, equivalent to Chogan's four straight segments.
        for(p in b) if(p.inPlay) {
            val r=p.radius
            if(p.x<r) { p.x=r; if(p.vx<0){p.vx=-p.vx*.72;p.vy*=.96;s.cushions++} }
            else if(p.x>SIZE-r){p.x=SIZE-r;if(p.vx>0){p.vx=-p.vx*.72;p.vy*=.96;s.cushions++}}
            if(p.y<r){p.y=r;if(p.vy<0){p.vy=-p.vy*.72;p.vx*=.96;s.cushions++}}
            else if(p.y>SIZE-r){p.y=SIZE-r;if(p.vy>0){p.vy=-p.vy*.72;p.vx*=.96;s.cushions++}}
            if(p.moving) {
                val v=hypot(p.vx,p.vy); val next=v-(ROLL_A+ROLL_B*v)*STEP
                if(next<2){p.vx=0.0;p.vy=0.0}else{p.vx*=next/v;p.vy*=next/v}
            }
            for((k,h) in pockets.withIndex()) if(hypot(p.x-h.x,p.y-h.y)<POCKET_RADIUS){
                s.drops.add(Drop(p.id,k,p.x,p.y));s.potted.add(p.id)
                p.inPlay=false;p.vx=0.0;p.vy=0.0;break
            }
        }
        s.ticks++
        s.moving=s.ticks<MAX_TICKS && b.any{it.inPlay&&it.moving}
        if(!s.moving) b.forEach{it.vx=0.0;it.vy=0.0}
        return s.moving
    }
    fun run(s: Shot): Shot { while(step(s)) Unit; return s }

    private fun spot(m: Board,id:Int) {
        for(ring in 0 until 40) {
            val n=max(1,ring*8)
            for(j in 0 until n) {
                val a=j*2*PI/n;val x=50+cos(a)*ring*1.2;val y=50+sin(a)*ring*1.2
                if(x !in COIN_RADIUS..(SIZE-COIN_RADIUS) || y !in COIN_RADIUS..(SIZE-COIN_RADIUS)) continue
                if(m.bodies.drop(1).none{it.id!=id&&it.inPlay&&hypot(it.x-x,it.y-y)<2*COIN_RADIUS*sqrt(1.0001)}){
                    m.bodies[id].apply{this.x=x;this.y=y;vx=0.0;vy=0.0;inPlay=true};return
                }
            }
        }
        error("No free respot position")
    }

    fun resolve(m: Board,s: Shot): Event {
        check(!m.over && !s.moving && !s.resolved && s.owner===m && s.by==m.turn && s.shotNumber==m.shots)
        s.resolved=true
        val me=m.turn;val op=1-me;val p=s.potted.toList()
        val mine=p.filter{sideOf(it)==me};val theirs=p.filter{sideOf(it)==op}
        val q=1 in p
        val e=Event(me,p,mine.size,theirs.size,q,striker=0 in p)
        m.shots++;m.bodies=s.bodies.map{it.copy(vx=0.0,vy=0.0)}.toMutableList()
        var foul=e.striker
        if(!foul){
            if(m.pending==me){
                m.pending=-1
                if(mine.isNotEmpty()){m.queenBy=me;e.covered=true}else{spot(m,1);e.queenBack=true}
            }
            if(q){if(mine.isNotEmpty()){m.queenBy=me;e.covered=true}else m.pending=me}
            if(left(m,me)==0&&m.queenBy<0){foul=true;e.early=true}
            else if(left(m,op)==0&&m.queenBy<0){foul=true;e.earlyOp=true}
        }
        if(foul){
            mine.forEach{spot(m,it)}
            if(e.earlyOp)theirs.forEach{spot(m,it)}
            if(e.covered){m.queenBy=-1;e.covered=false}
            if(!m.bodies[1].inPlay&&m.queenBy<0){spot(m,1);e.queenBack=true}
            m.pending=-1
            val back=m.bodies.firstOrNull{sideOf(it.id)==me&&!it.inPlay}
            if(back!=null)spot(m,back.id)else{m.debt[me]++;e.owe=true}
            m.turn=op
        }else{
            while(m.debt[me]>0&&mine.size>e.paid){spot(m,mine[e.paid]);e.paid++;m.debt[me]--}
            e.again=mine.isNotEmpty()||m.pending==me
            if(!e.again)m.turn=op
        }
        e.foul=foul
        for(t in 0..1)if(left(m,t)==0&&m.queenBy>=0){m.winner=t;m.over=true}
        if(!m.over&&m.shots>=MAX_SHOTS){
            val a=left(m,0);val b=left(m,1);m.over=true
            if(a!=b)m.winner=if(a<b)0 else 1 else if(m.queenBy>=0)m.winner=m.queenBy else m.draw=true
        }
        if(m.over){e.again=false;e.draw=m.draw;e.win=m.winner;e.points=if(m.winner>=0)points(m,m.winner)else 0}
        else {
            val x=freeX(m,m.strikerX[m.turn])
            if(x!=null)place(m,x)else m.bodies[0].inPlay=false
        }
        return e
    }

    data class SavedBody(val x:Double,val y:Double,val inPlay:Boolean)
    data class Snapshot(val bodies:List<SavedBody>,val turn:Int,val shots:Int,val queenBy:Int,
                        val pending:Int,val debt:List<Int>,val strikerX:List<Double>)
    fun snapshot(m:Board):Snapshot {
        require(!m.over && m.bodies.none{it.moving})
        return Snapshot(m.bodies.map{SavedBody(it.x,it.y,it.inPlay)},m.turn,m.shots,m.queenBy,m.pending,m.debt.toList(),m.strikerX.toList())
    }
    fun restore(s:Snapshot?):Board? {
        if(s==null||s.turn !in 0..1||s.shots !in 0 until MAX_SHOTS||s.queenBy !in -1..1||
            s.pending !in -1..1||(s.pending>=0&&(s.pending!=s.turn||s.queenBy>=0))||
            s.debt.size!=2||s.debt.any{it<0}||s.strikerX.size!=2||
            s.strikerX.any{!it.isFinite()||it !in MIN_X..MAX_X}||s.bodies.size!=20)return null
        val b=s.bodies.mapIndexed{i,p->
            val r=if(i==0)STRIKER_RADIUS else COIN_RADIUS
            if(!p.x.isFinite()||!p.y.isFinite()||p.x !in r..(SIZE-r)||p.y !in r..(SIZE-r))return null
            Body(i,p.x,p.y,inPlay=p.inPlay)
        }.toMutableList()
        if(b[1].inPlay!=(s.queenBy<0&&s.pending<0))return null
        val m=Board(b,s.turn,s.shots,s.queenBy,s.pending,s.debt.toIntArray(),s.strikerX.toDoubleArray())
        if(left(m,0)==0||left(m,1)==0)return null
        val x=freeX(m,m.strikerX[m.turn])
        if(x!=null)place(m,x)else m.bodies[0].inPlay=false
        return m
    }
}
