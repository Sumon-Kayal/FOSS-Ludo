// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

data class MatchHistory(val id:String,val winner:String,val ai:Boolean,val players:Int,val tokens:Int,
    val variant:String,val rolls:Int,val captures:Long,val finishedAt:Long,val elapsedMillis:Long,val winnerColour:LudoEngine.Colour?=null,
    val mode:LudoEngine.Mode?=null,val difficulty:String?=null)
data class LifetimeStats(val matches:Long=0,val humanWins:Long=0,val aiWins:Long=0,
    val rolls:Long=0,val captures:Long=0,val bestRolls:Int=0,val lastMatchId:String="",
    val faces:List<Long> = List(6){0L},val history:List<MatchHistory> = emptyList(),
    val unlocked:Set<String> = emptySet(),val humanStreak:Int=0,val bestHumanStreak:Int=0,val advanced:AdvancedStats=AdvancedStats()) {
    // All accepted backup counters remain in range after subsequent gameplay.
    // Freeze the match total and its winner breakdown together at the limit.
    private fun boundedAdd(a:Long,b:Long):Long = if(a>=RecordCounts.LIMIT)a else minOf(RecordCounts.LIMIT,a+b)
    /** Preserve earned milestones, known profiles, and completed-match deduplication. */
    fun reset(snapshot:LudoSession.Snapshot):LifetimeStats{
        val earned=unlocked.toMutableSet()
        if(rolls>0||snapshot.state.rolls>0||snapshot.pending>0)earned.add("first_roll")
        if(matches>0||snapshot.state.positions.any{LudoEngine.HOME in it})earned.add("first_home")
        if(captures>0||snapshot.captures.any{it>0})earned.add("first_capture")
        if(matches>0)earned.add("match_completed")
        if(matches>=10)earned.add("ten_matches")
        if(captures>=100)earned.add("hundred_captures")
        if(humanWins>0)earned.add("human_victory")
        return LifetimeStats(lastMatchId=if(snapshot.state.winner>=0)snapshot.matchId else lastMatchId,
            unlocked=earned,advanced=advanced.reset())
    }
    fun record(s:LudoSession.Snapshot):LifetimeStats {
        val milestones=unlocked.toMutableSet()
        if(s.pending!=0||s.state.rolls>0||rolls>0)milestones.add("first_roll")
        if(s.state.positions.any{LudoEngine.HOME in it}||matches>0)milestones.add("first_home")
        if(s.captures.any{it>0}||captures>0)milestones.add("first_capture")
        if(s.state.winner<0)return copy(unlocked=milestones,advanced=advanced.observe(s,false))
        if(s.matchId==lastMatchId||history.any{it.id==s.matchId})return copy(unlocked=milestones)
        val human=LudoEngine.winners(s.state).any{it !in s.botSeats}
        val r=s.state.rolls
        val captured=s.captures.sumOf{it.toLong()}
        val winner=s.names[s.state.winner]
        val winnerColour=s.state.colours[s.state.winner]
        val item=MatchHistory(s.matchId,winner,!human,s.state.colours.size,s.state.tokenCount,
            s.state.variant.name,r,captured,s.finishedAt,
            if(s.startedAt>0&&s.finishedAt>=s.startedAt)s.finishedAt-s.startedAt else 0L,winnerColour,s.state.mode,AdvancedStats.group(s))
        val streak=if(human&&humanStreak<Int.MAX_VALUE)humanStreak+1 else if(human)humanStreak else 0
        val countMatch=matches<RecordCounts.LIMIT
        val nextMatches=if(countMatch)matches+1 else matches
        val nextCaptures=boundedAdd(captures,captured)
        milestones.add("match_completed")
        if(nextMatches>=10)milestones.add("ten_matches")
        if(nextCaptures>=100)milestones.add("hundred_captures")
        if(human||humanWins>0)milestones.add("human_victory")
        return copy(matches=nextMatches,humanWins=humanWins+if(countMatch&&human)1 else 0,
            aiWins=aiWins+if(countMatch&&!human)1 else 0,rolls=boundedAdd(rolls,r.toLong()),captures=nextCaptures,
            bestRolls=if(r>0&&(bestRolls==0||r<bestRolls))r else bestRolls,lastMatchId=s.matchId,
            faces=faces.zip(s.faces){a,b->boundedAdd(a,b.toLong())},history=(listOf(item)+history).take(50),
            unlocked=milestones,humanStreak=streak,bestHumanStreak=maxOf(bestHumanStreak,streak),advanced=advanced.observe(s,true))
    }
}
