package com.sumon.fofssludo.ludo

import com.sumon.fofssludo.ludo.LudoEngine as E

/** Keeps a committed die distinct from the visual rolling animation. */
class LudoSession(initial: Snapshot) {
    data class Snapshot(val state: E.State, val pending: Int = 0,
                        val versusBots: Boolean = false, val level: E.Level = E.Level.MEDIUM,
                        val names: List<String> = state.colours.map { "" },
                        val botSeats: Set<Int> = if(versusBots) (1 until state.colours.size).toSet() else emptySet(),
                        val seatRolls: List<Int> = state.colours.map { 0 },
                        val captures: List<Int> = state.colours.map { 0 },
                        val matchId: String = java.util.UUID.randomUUID().toString(),
                        val seatLevels:List<E.Level> = state.colours.map{level},
                        val faces:List<Int> = List(6){0},
                        val startedAt:Long=System.currentTimeMillis(),
                        val finishedAt:Long=0L,
                        val autoMove:Boolean=false,
                        val timerSeconds:Int=0,
                        val avatars:List<PlayerAvatar> = state.colours.map{PlayerAvatar.AUTO})
    var snapshot = initial
        private set
    init {
        require(E.valid(initial.state) && initial.pending in 0..6)
        require(initial.state.winner<0 || initial.pending==0)
        val n=initial.state.colours.size
        require(initial.avatars.size==n)
        require(initial.names.size==n && initial.names.all{it.length<=40})
        require(initial.botSeats.all{it in 1 until n})
        require(initial.seatRolls.size==n && initial.seatRolls.all{it>=0})
        require(initial.captures.size==n && initial.captures.all{it>=0})
        require(initial.seatLevels.size==n)
        require(initial.faces.size==6 && initial.faces.all{it>=0})
        require(initial.timerSeconds in listOf(0,15,30,60))
        require(initial.startedAt>=0 && initial.finishedAt>=0)
        require(initial.matchId.isNotBlank() && initial.matchId.length<=64)
    }
    val state get()=snapshot.state
    val pending get()=snapshot.pending
    fun isBotSeat(seat:Int)=seat in snapshot.botSeats
    val isBot get()=isBotSeat(state.turn)
    private fun increment(values:List<Int>,seat:Int,amount:Int=1)=
        values.mapIndexed{i,n->if(i==seat)(n.toLong()+amount).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else n}
    fun commitRoll(face: Int) {
        require(face in 1..6)
        check(state.winner<0 && pending==0)
        snapshot=snapshot.copy(pending=face,seatRolls=increment(snapshot.seatRolls,state.turn),faces=increment(snapshot.faces,face-1))
    }
    fun dead(): E.Dead? = if(pending==0)null else E.dead(state,pending)
    fun legalMoves(): List<Int> = if(pending==0||dead()!=null)emptyList() else E.legalTokens(state,pending)
    fun skipUnrolled(){
        check(pending==0&&state.winner<0)
        snapshot=snapshot.copy(state=E.skipUnrolled(state))
    }
    fun pass() {
        check(pending!=0 && dead()!=null)
        snapshot=snapshot.copy(state=E.pass(state,pending),pending=0)
    }
    fun move(token: Int): E.Move {
        check(pending!=0)
        val move=checkNotNull(E.play(state,token,pending))
        snapshot=snapshot.copy(state=move.state,pending=0,captures=increment(snapshot.captures,state.turn,move.captured.size),finishedAt=if(move.state.winner>=0)System.currentTimeMillis().coerceAtLeast(snapshot.startedAt) else 0L)
        return move
    }
    fun botMove(): Int? = if(isBot&&pending!=0)E.think(state,pending,snapshot.seatLevels[state.turn]) else null
}
