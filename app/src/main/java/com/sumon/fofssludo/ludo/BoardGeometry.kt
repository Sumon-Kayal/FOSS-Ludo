package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.ludo.LudoEngine as E
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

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
    fun spots(s:E.State,legal:List<Int>):List<Spot>{
        val all=s.positions.flatMapIndexed{seat,row->row.mapIndexed{k,p->
            Spot(seat,k,point(s.colours[seat],k,p,s.tokenCount),if(p==E.HOME).25f else .39f,
                seat==s.turn && (k in legal || legal.any{row[it]==p}))
        }}
        return all.groupBy{it.centre}.values.flatMap{g->
            if(g.size==1)g else g.mapIndexed{i,t->
                val angle=2*PI*i/g.size-PI/4
                t.copy(centre=Point(t.centre.x+(.2*cos(angle)).toFloat(),
                    t.centre.y+(.2*sin(angle)).toFloat()),radius=.29f)
            }
        }
    }
}
