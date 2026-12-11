/*
 * Adapted from Chogan Ludo (www/games/ludo/index.html).
 * Copyright (c) 2026 Chogan (choganhq).
 * Original permission notice: third-party/chogan-MIT.txt.
 * FOSS Ludo modifications are distributed under GNU GPL v3.
 */
package com.sumon.fofssludo.ludo

import kotlin.random.Random

/** Pure Kotlin game rules. Random dice outcomes are supplied by the caller. */
object LudoEngine {
    const val YARD = -1
    const val LAST = 50
    const val HOME = 56
    data class Cell(val x: Int, val y: Int)
    enum class Colour(val offset: Int) { RED(0), GREEN(13), YELLOW(26), BLUE(39) }
    enum class Variant { CHOGAN, FOSS_CLASSIC, FOSS_TRADITIONAL }
    data class HouseRules(val blockades:Boolean=false,val captureBonus:Boolean=false,
        val homeBonus:Boolean=false,val unusableSixBonus:Boolean=false) {
        companion object {
            fun preset(variant:Variant)=when(variant){
                Variant.CHOGAN->HouseRules(captureBonus=true,homeBonus=true)
                Variant.FOSS_CLASSIC->HouseRules(unusableSixBonus=true)
                Variant.FOSS_TRADITIONAL->HouseRules(blockades=true)
            }
        }
    }
    enum class Level { EASY, MEDIUM, HARD }
    enum class Dead { THREE_SIXES, NO_MOVE }

    val track: List<Cell> = buildList {
        val runs = listOf(
            intArrayOf(1,6,1,0,5), intArrayOf(6,5,0,-1,6), intArrayOf(7,0,1,0,1),
            intArrayOf(8,0,0,1,1), intArrayOf(8,1,0,1,5), intArrayOf(9,6,1,0,6),
            intArrayOf(14,7,0,1,1), intArrayOf(14,8,-1,0,1), intArrayOf(13,8,-1,0,5),
            intArrayOf(8,9,0,1,6), intArrayOf(7,14,-1,0,1), intArrayOf(6,14,0,-1,1),
            intArrayOf(6,13,0,-1,5), intArrayOf(5,8,-1,0,6), intArrayOf(0,7,0,-1,1),
            intArrayOf(0,6,1,0,1))
        for ((x,y,dx,dy,n) in runs) repeat(n) { add(Cell(x+dx*it,y+dy*it)) }
    }
    val safe = setOf(0,8,13,21,26,34,39,47)
    fun square(c: Colour, p: Int) = if (p in 0..LAST) (c.offset+p)%52 else -1
    fun cell(c: Colour, p: Int): Cell? {
        if (p in 0..LAST) return track[square(c,p)]
        if (p !in 51..55) return null
        val k = p-LAST
        return when(c) {
            Colour.RED -> Cell(k,7)
            Colour.GREEN -> Cell(7,k)
            Colour.YELLOW -> Cell(14-k,7)
            Colour.BLUE -> Cell(7,14-k)
        }
    }
    data class State(
        val colours: List<Colour>,
        val tokenCount: Int,
        val positions: List<List<Int>>,
        val turn: Int = 0,
        val sixes: Int = 0,
        val winner: Int = -1,
        val rolls: Int = 0,
        val variant: Variant = Variant.CHOGAN,
        val rules: HouseRules = HouseRules.preset(variant)
    )
    data class Captured(val seat: Int, val token: Int)
    data class Move(val state: State, val steps: List<Int>, val captured: List<Captured>,
                    val home: Boolean, val again: Boolean)

    fun newGame(players: Int, tokens: Int, variant: Variant = Variant.CHOGAN,
                first: Int = 0, colour:Colour=Colour.RED,
                rules:HouseRules=HouseRules.preset(variant)): State {
        require(players in 2..4 && tokens in listOf(2,4) && first in 0 until players)
        val seats = if(players==2) listOf(colour,Colour.entries[(colour.ordinal+2)%4])
                    else List(players){Colour.entries[(colour.ordinal+it)%4]}
        return State(seats,tokens,List(players){List(tokens){YARD}},first,variant=variant,rules=rules)
    }

    fun valid(s: State): Boolean {
        if(s.colours.size !in 2..4 || s.tokenCount !in listOf(2,4) ||
            s.colours != newGame(s.colours.size,s.tokenCount,colour=s.colours.first()).colours ||
            s.positions.size != s.colours.size || s.turn !in s.colours.indices ||
            s.sixes !in 0..2 || s.rolls < 0 || s.winner !in -1 until s.colours.size ||
            s.positions.any { row -> row.size != s.tokenCount || row.any { it !in YARD..HOME } }) return false
        val finished = s.positions.indices.filter { i -> s.positions[i].all { it == HOME } }
        return if(s.winner == -1) finished.isEmpty() else finished == listOf(s.winner) && s.turn == s.winner
    }

    /** Same-colour stacks block opponents on ordinary shared-track cells.
     * Star and entry cells always allow sharing in this project variant.
     */
    fun blockades(s: State, owner: Int): Set<Int> {
        if(!s.rules.blockades) return emptySet()
        return s.positions[owner].map { square(s.colours[owner],it) }
            .filter { it >= 0 && it !in safe }
            .groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
    }

    private fun blocked(s: State, seat: Int, from: Int, to: Int): Boolean {
        if(!s.rules.blockades) return false
        val walls = s.positions.indices.filter { it != seat }
            .flatMap { blockades(s,it) }.toSet()
        val start = if(from == YARD) 0 else from + 1
        return (start..minOf(to,LAST)).any { square(s.colours[seat],it) in walls }
    }

    fun canMove(s: State,k: Int,roll: Int): Boolean {
        if(s.winner >= 0 || k !in 0 until s.tokenCount || roll !in 1..6) return false
        if(roll == 6 && s.sixes == 2) return false
        val p = s.positions[s.turn][k]
        if(p == YARD) return roll == 6 && !blocked(s,s.turn,p,0)
        return p < HOME && p+roll<=HOME && !blocked(s,s.turn,p,p+roll)
    }
    /** UI exposes every legal token, including equivalent stacked pieces. */
    fun legalTokens(s: State,roll: Int): List<Int> =
        (0 until s.tokenCount).filter { canMove(s,it,roll) }

    /** AI can omit equivalent destinations. */
    fun moves(s: State,roll: Int): List<Int> =
        legalTokens(s,roll).distinctBy { s.positions[s.turn][it] }
    fun dead(s: State,roll: Int): Dead? = when {
        roll==6 && s.sixes==2 -> Dead.THREE_SIXES
        moves(s,roll).isEmpty() -> Dead.NO_MOVE
        else -> null
    }
    private fun nextSeat(s: State) = (s.turn+1)%s.colours.size

    fun pass(s: State,roll: Int): State {
        require(s.winner<0 && roll in 1..6 && dead(s,roll)!=null)
        // The original Chogan rules pass even on an unusable six. The earlier
        // FOSS classic design grants another throw on such a six.
        return if(s.rules.unusableSixBonus && roll==6 && s.sixes<2)
            s.copy(sixes=s.sixes+1,rolls=s.rolls+1)
        else s.copy(turn=nextSeat(s),sixes=0,rolls=s.rolls+1)
    }

    fun play(s: State,k: Int,roll: Int): Move? {
        if(!canMove(s,k,roll) || dead(s,roll)!=null) return null
        val me=s.turn
        val pos=s.positions.map { it.toMutableList() }
        val old=pos[me][k]
        val to=if(old==YARD) 0 else old+roll
        val steps=if(old==YARD) listOf(0) else (old+1..to).toList()
        pos[me][k]=to
        val captured=mutableListOf<Captured>()
        val sq=square(s.colours[me],to)
        if(sq>=0 && sq !in safe) {
            for(seat in pos.indices) if(seat!=me) {
                for(t in 0 until s.tokenCount) if(square(s.colours[seat],pos[seat][t])==sq) {
                    pos[seat][t]=YARD
                    captured.add(Captured(seat,t))
                }
            }
        }
        val home=to==HOME
        val winner=if(pos[me].all{it==HOME}) me else -1
        val again=winner<0 && (roll==6 || (s.rules.captureBonus && captured.isNotEmpty()) || (s.rules.homeBonus && home))
        val next=s.copy(positions=pos.map{it.toList()}, winner=winner,
            turn=if(again||winner>=0) me else nextSeat(s),
            sixes=if(again&&roll==6) s.sixes+1 else 0,rolls=s.rolls+1)
        return Move(next,steps,captured.toList(),home,again)
    }

    fun threats(s: State,me: Int,sq: Int): Int {
        if(sq<0||sq in safe) return 0
        return s.positions.indices.filter{it!=me}.sumOf{seat->
            s.positions[seat].count{p->
                val e=square(s.colours[seat],p)
                val d=(sq-e+52)%52
                e>=0&&d in 1..6&&p+d<=LAST&&!blocked(s,seat,p,p+d)
            }
        }
    }

    private fun score(s: State,k: Int,roll: Int,level: Level): Double {
        val me=s.turn; val c=s.colours[me]; val p=s.positions[me][k]
        val r=checkNotNull(play(s,k,roll)); val to=r.state.positions[me][k]
        var v=to*.4
        if(r.captured.isNotEmpty()) v+=60+r.captured.size*5
        if(r.home) v+=50
        if(p<0) v+=35
        if(to>LAST) v+=18
        val sq=square(c,to)
        if(level==Level.HARD){
            v-=threats(r.state,me,sq)*22
            v+=threats(s,me,square(c,p))*16
            if(sq in safe) v+=12
            if(r.again) v+=6
            // Expected loss on the next opposing turn, across all six hypothetical faces.
            // No future RNG is sampled or consulted.
            if(r.state.winner<0 && r.state.turn!=me){
                val next=r.state
                val risk=(1..6).sumOf{face->
                    moves(next,face).maxOfOrNull{token->
                        play(next,token,face)?.captured?.count{it.seat==me}?:0
                    }?:0
                }/6.0
                v-=risk*50.0
            }
        } else if(sq in safe) v+=8
        return v
    }

    /** Randomness here is only AI tie-breaking, not the dice outcome. */
    fun think(s: State,roll: Int,level: Level,rng: Random=Random.Default): Int? {
        if(dead(s,roll)!=null) return null
        val list=moves(s,roll)
        if(level==Level.EASY) return list.firstOrNull {
            val r=checkNotNull(play(s,it,roll));r.home||r.captured.isNotEmpty()
        } ?: list.randomOrNull(rng)
        return list.maxByOrNull { score(s,it,roll,level)+rng.nextDouble()*.01 }
    }
}
