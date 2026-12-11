package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.ludo.LudoEngine as E

/** Keeps a committed die distinct from the visual rolling animation. */
class LudoSession(initial: Snapshot) {
    data class Snapshot(val state: E.State, val pending: Int = 0,
                        val versusBots: Boolean = false, val level: E.Level = E.Level.MEDIUM)
    var snapshot = initial
        private set
    init {
        require(E.valid(initial.state) && initial.pending in 0..6)
        require(initial.state.winner<0 || initial.pending==0)
    }
    val state get()=snapshot.state
    val pending get()=snapshot.pending
    val isBot get()=snapshot.versusBots&&state.turn!=0
    fun commitRoll(face: Int) {
        require(face in 1..6)
        check(state.winner<0 && pending==0)
        snapshot=snapshot.copy(pending=face)
    }
    fun dead(): E.Dead? = if(pending==0)null else E.dead(state,pending)
    fun legalMoves(): List<Int> = if(pending==0||dead()!=null)emptyList() else E.legalTokens(state,pending)
    fun pass() {
        check(pending!=0 && dead()!=null)
        snapshot=snapshot.copy(state=E.pass(state,pending),pending=0)
    }
    fun move(token: Int): E.Move {
        check(pending!=0)
        val move=checkNotNull(E.play(state,token,pending))
        snapshot=snapshot.copy(state=move.state,pending=0)
        return move
    }
    fun botMove(): Int? = if(isBot&&pending!=0)E.think(state,pending,snapshot.level) else null
}
