package com.sumon.fossludo.ludo

import com.sumon.fossludo.ludo.LudoEngine as E
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
import kotlin.math.hypot

/** Adapted from Chogan's token placement; SVG board uses 15 logical cells. */
object BoardGeometry {
    data class Point(val x: Float,val y: Float)
    data class Spot(val seat: Int,val token: Int,val centre: Point,val radius: Float,val movable: Boolean)
    fun point(c:E.Colour,k:Int,p:Int,count:Int):Point {
        val i=c.ordinal
        if(p<0){
            val baseX=if(i==1||i==2)9 else 0
            val baseY=if(i==2||i==3)9 else 0
            return Point((baseX+2+(k%2)*2).toFloat(),(baseY+2+(k/2)*2).toFloat())
        }
        if(p==E.HOME){
            val offset=(k-(count-1)/2f)*.28f
            return when(c){
                E.Colour.RED->Point(6.65f,7.5f+offset)
                E.Colour.GREEN->Point(7.5f+offset,6.65f)
                E.Colour.YELLOW->Point(8.35f,7.5f+offset)
                E.Colour.BLUE->Point(7.5f+offset,8.35f)
            }
        }
        val cell=checkNotNull(E.cell(c,p))
        return Point(cell.x+.5f,cell.y+.5f)
    }
    /** Clockwise rotation in the same 15-cell coordinate system used by the canvas. */
    fun rotate(point:Point,quarterTurns:Int):Point{
        var p=point
        repeat(quarterTurns.mod(4)){p=Point(15f-p.y,p.x)}
        return p
    }
    fun unrotate(point:Point,quarterTurns:Int)=rotate(point,-quarterTurns)
    fun rotatedCorners(quarterTurns:Int):List<E.Colour>{
        val base=listOf(E.Colour.RED,E.Colour.GREEN,E.Colour.BLUE,E.Colour.YELLOW)
        val corners=listOf(Point(3f,3f),Point(12f,3f),Point(3f,12f),Point(12f,12f))
        return corners.map{screen->base[corners.indexOf(unrotate(screen,quarterTurns))]}
    }
    /** Row hosting the single interactive dice tray, matching the rotated home corners. */
    fun activeDiceRow(colour:E.Colour,quarterTurns:Int):Int=rotatedCorners(quarterTurns).indexOf(colour)/2
    /** Nearest visible token wins hit testing, even when it is not movable.
     * Ambiguous exact ties and blank space are rejected.
     */
    fun hit(spots:List<Spot>,x:Float,y:Float):Spot? {
        if(!x.isFinite()||!y.isFinite())return null
        val candidates=spots.map{it to hypot(it.centre.x-x,it.centre.y-y)}
            .filter{(spot,d)->d<=spot.radius+.06f}.sortedBy{it.second}
        val first=candidates.firstOrNull()?:return null
        if(candidates.size>1&&candidates[1].second-first.second<.025f)return null
        return first.first.takeIf{it.movable}
    }
    /** Resolve keyboard selection using only currently legal pawn indices. */
    fun keyboardToken(legal:List<Int>,selected:Int?,step:Int=0):Int? {
        val choices=legal.distinct().sorted()
        if(choices.isEmpty())return null
        val index=choices.indexOf(selected)
        if(index<0)return if(step<0)choices.last() else choices.first()
        return choices[(index+step).mod(choices.size)]
    }

    /** Count shared-track stacks at their actual cell, not the fanned render positions. */
    fun stackBadges(s:E.State):List<Pair<Point,Int>> =
        s.positions.flatMapIndexed{seat,row->row.mapIndexedNotNull{k,p->
            if(p in 0..E.LAST)point(s.colours[seat],k,p,s.tokenCount) else null
        }}.groupingBy{it}.eachCount().filterValues{it>1}.map{it.key to it.value}

    fun spots(s:E.State,legal:List<Int>):List<Spot>{
        val all=s.positions.flatMapIndexed{seat,row->row.mapIndexed{k,p->
            Spot(seat,k,point(s.colours[seat],k,p,s.tokenCount),if(p==E.HOME).25f else .39f,
                seat==s.turn && k in legal)
        }}
        return all.groupBy{it.centre}.values.flatMap{g->
            if(g.size==1)g else g.mapIndexed{i,t->
                val angle=2*PI*i/g.size-PI/4
                val distance=if(g.size<=4).21 else .31
                val radius=if(g.size<=4).22f else (.30*Math.sin(PI/g.size)).toFloat().coerceAtLeast(.065f)
                t.copy(centre=Point(t.centre.x+(distance*cos(angle)).toFloat(),
                    t.centre.y+(distance*sin(angle)).toFloat()),radius=radius)
            }
        }
    }
}
