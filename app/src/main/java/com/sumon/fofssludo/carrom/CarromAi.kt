/*
 * Adapted from Chogan Carrom AI (Copyright (c) 2026 Chogan (choganhq)).
 * See third-party/chogan-MIT.txt; FOSS Ludo changes are GPLv3.
 */
package com.sumon.fofssludo.carrom

import kotlin.math.*
import kotlin.random.Random
import com.sumon.fofssludo.carrom.CarromEngine as E

object CarromAi {
    enum class Level(val samples:Int,val top:Int,val aimNoise:Double,val powerNoise:Double){
        EASY(5,4,.04,.18), MEDIUM(7,8,.014,.07), HARD(11,20,.004,.03)
    }
    data class Candidate(val aim:E.Aim,val score:Double)
    data class Ray(val id:Int?,val x:Double,val y:Double,val distance:Double)
    private data class UnitVector(val x:Double,val y:Double,val length:Double)
    private fun norm(x:Double,y:Double):UnitVector {
        val d=hypot(x,y)
        return UnitVector(if(d>0)x/d else 0.0,if(d>0)y/d else 0.0,d)
    }
    fun ray(m:E.Board,x:Double,y:Double,angle:Double):Ray {
        val dx=cos(angle);val dy=sin(angle)
        val r=E.STRIKER_RADIUS
        var best=Double.POSITIVE_INFINITY;var id:Int?=null
        if(dx>1e-9)best=min(best,(E.SIZE-r-x)/dx)
        if(dx< -1e-9)best=min(best,(r-x)/dx)
        if(dy>1e-9)best=min(best,(E.SIZE-r-y)/dy)
        if(dy< -1e-9)best=min(best,(r-y)/dy)
        val rr=(r+E.COIN_RADIUS).pow(2)
        for(b in m.bodies.drop(1))if(b.inPlay){
            val ox=b.x-x;val oy=b.y-y;val along=ox*dx+oy*dy
            if(along<=0)continue
            val perp=ox*ox+oy*oy-along*along
            if(perp>=rr)continue
            val t=along-sqrt(rr-perp)
            if(t>= -1e-9&&t<best){best=max(0.0,t);id=b.id}
        }
        return Ray(id,x+dx*best,y+dy*best,best)
    }
    private fun open(m:E.Board,ax:Double,ay:Double,bx:Double,by:Double,width:Double,skip:Int):Boolean{
        val u=norm(bx-ax,by-ay)
        return m.bodies.drop(1).none{
            if(!it.inPlay||it.id==skip)false else {
                val ox=it.x-ax;val oy=it.y-ay;val t=ox*u.x+oy*u.y
                t>0&&t<u.length&&abs(ox*u.y-oy*u.x)<width
            }
        }
    }
    fun pots(m:E.Board,level:Level):List<Candidate>{
        val t=m.turn;val y=E.baseY(t);val rr=E.COIN_RADIUS+E.STRIKER_RADIUS
        val targets=m.bodies.drop(1).filter{it.inPlay&&(it.id==1||
            (E.sideOf(it.id)==t&&!(E.left(m,t)==1&&m.queenBy<0&&m.bodies[1].inPlay)))}
        val result=mutableListOf<Candidate>()
        for(j in 0 until level.samples){
            val x=E.freeX(m,E.MIN_X+(E.MAX_X-E.MIN_X)*j/(level.samples-1))?:continue
            for(c in targets)for(p in E.pockets){
                val u=norm(p.x-c.x,p.y-c.y)
                val cx=c.x-u.x*rr;val cy=c.y-u.y*rr
                val w=norm(cx-x,cy-y);val cut=w.x*u.x+w.y*u.y
                if(cut<.35||cx !in E.STRIKER_RADIUS..(E.SIZE-E.STRIKER_RADIUS)||
                    cy !in E.STRIKER_RADIUS..(E.SIZE-E.STRIKER_RADIUS))continue
                if(!open(m,x,y,cx,cy,rr,c.id)||!open(m,c.x,c.y,p.x,p.y,2*E.COIN_RADIUS,c.id))continue
                val gain=1.9*2.4/3.4*cut
                val need=w.length+(u.length+6)/max(.5,gain)
                result+=Candidate(E.Aim(x,atan2(w.y,w.x),E.powerFor(need).coerceIn(.2,1.0)),
                    cut*2-(w.length+u.length)/120+if(c.id==1).25 else 0.0)
            }
        }
        return result.sortedByDescending{it.score}
    }
    private fun fallback(m:E.Board,rnd:Random):E.Aim?{
        val x=E.freeX(m,E.MIN_X+(E.MAX_X-E.MIN_X)*rnd.nextDouble())?:return null
        val y=E.baseY(m.turn)
        val target=m.bodies.drop(1).filter{it.inPlay&&(it.id==1||E.sideOf(it.id)==m.turn)}
            .minByOrNull{hypot(it.x-x,it.y-y)}
        return if(target==null)E.Aim(x,if(m.turn==0)-PI/2 else PI/2,.7)
            else E.Aim(x,atan2(target.y-y,target.x-x),.75)
    }
    private fun judge(m:E.Board,a:E.Aim):Double{
        val t=m.turn;val op=1-t;val copy=m.deepCopy()
        val s=E.shoot(copy,a)?:return -1e9
        E.run(s);val e=E.resolve(copy,s)
        if(copy.winner==t)return 1000.0
        if(copy.winner==op)return -1000.0
        var v=10.0*(E.left(m,t)-E.left(copy,t))-6.0*(E.left(m,op)-E.left(copy,op))
        if(copy.queenBy==t&&m.queenBy!=t)v+=12
        if(copy.pending==t)v+=5
        if(e.queenBack)v-=3
        if(e.foul)v-=14
        if(e.again)v+=2
        return v
    }
    private fun noisy(a:E.Aim,l:Level,r:Random):E.Aim{
        fun g()=(r.nextDouble()+r.nextDouble()+r.nextDouble()-1.5)*2
        return a.copy(angle=a.angle+g()*l.aimNoise,power=(a.power*(1+g()*l.powerNoise)).coerceIn(.15,1.0))
    }
    /** Call on a worker thread, using a private board copy, never on the UI thread. */
    fun choose(m:E.Board,level:Level=Level.MEDIUM,rnd:Random=Random.Default):E.Aim?{
        if(m.over)return null
        if(m.shots==0){
            val x=E.freeX(m,50+(rnd.nextDouble()-.5)*6)?:return null
            return noisy(E.Aim(x,if(m.turn==0)-PI/2 else PI/2,1.0),level,rnd)
        }
        val list=pots(m,level)
        if(level==Level.EASY){
            val a=if(list.isEmpty())fallback(m,rnd) else list[rnd.nextInt(min(level.top,list.size))].aim
            return a?.let{noisy(it,level,rnd)}
        }
        val candidates=list.take(level.top).flatMap{listOf(it.aim,it.aim.copy(power=min(1.0,it.aim.power*1.3)))}
            .ifEmpty{listOfNotNull(fallback(m,rnd),fallback(m,rnd))}
        return candidates.maxByOrNull{judge(m,it)+rnd.nextDouble()*.5}?.let{noisy(it,level,rnd)}
    }
}
