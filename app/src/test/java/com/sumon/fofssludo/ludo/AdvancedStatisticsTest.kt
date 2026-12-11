// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import com.sumon.fofssludo.ludo.LudoEngine as E

class AdvancedStatisticsTest{
    private fun completed(id:String="a",winner:Int=0,elapsed:Long=3000,bots:Set<Int> = setOf(1))=
        LudoSession.Snapshot(E.newGame(2,2).copy(positions=List(2){if(it==winner)listOf(56,56) else listOf(-1,-1)},winner=winner,rolls=20),
            names=listOf("Alice","Bob"),botSeats=bots,matchId=id,startedAt=1000,finishedAt=1000+elapsed,
            avatars=listOf(PlayerAvatar.CAT,PlayerAvatar.AUTO))
    @Test fun namedHumanAndModeRecordsDeduplicate(){
        val a=completed()
        val s=LifetimeStats().record(a)
        assertEquals(1L,s.advanced.profiles.getValue("alice").record.wins)
        assertFalse(s.advanced.profiles.containsKey("bob"))
        assertEquals(3000L,s.advanced.fastestHumanMillis)
        assertEquals(1L,s.advanced.modes.getValue(E.Mode.CLASSIC).played)
        assertEquals(1L,s.advanced.difficulty.getValue("MEDIUM").wins)
        assertEquals(s,s.record(a))
        val b=s.record(completed("b",1,1000))
        assertEquals(1L,b.advanced.profiles.getValue("alice").record.wins)
        assertEquals(2L,b.advanced.profiles.getValue("alice").record.played)
        assertEquals(3000L,b.advanced.fastestHumanMillis)
    }
    @Test fun cumulativeRecordsOutliveHistory(){
        var s=LifetimeStats()
        repeat(60){s=s.record(completed("id"+it,elapsed=6000L-it))}
        assertEquals(50,s.history.size)
        assertEquals(60L,s.advanced.profiles.getValue("alice").record.wins)
        assertEquals(5941L,s.advanced.fastestHumanMillis)
    }
    @Test fun teamsCreditBothHumanWinnersAndMixedGroup(){
        val st=E.newGame(4,2,mode=E.Mode.TEAMS).copy(positions=listOf(listOf(56,56),listOf(-1,-1),listOf(56,56),listOf(-1,-1)),winner=0,order=listOf(2,0),rolls=30)
        val s=LifetimeStats().record(LudoSession.Snapshot(st,names=listOf("Alice","Bot","Bob","Bot"),botSeats=setOf(1,3),
            seatLevels=listOf(E.Level.MEDIUM,E.Level.EASY,E.Level.MEDIUM,E.Level.HARD),startedAt=1000,finishedAt=5000))
        assertEquals(1L,s.advanced.profiles.getValue("alice").record.wins)
        assertEquals(1L,s.advanced.profiles.getValue("bob").record.wins)
        assertEquals(1L,s.advanced.difficulty.getValue("MIXED").wins)
        assertEquals(1L,s.advanced.modes.getValue(E.Mode.TEAMS).wins)
    }
    @Test fun resetKeepsAchievementsAndDoesNotRecountCompletedMatch(){
        val a=completed();val s=LifetimeStats().record(a)
        val tx=MatchTransaction(MatchTransaction.Record(a,s))
        assertFalse(tx.resetStatistics{false});assertEquals(s,tx.committed!!.stats)
        assertTrue(tx.retry{true})
        val reset=tx.committed!!.stats
        assertEquals(0L,reset.matches);assertEquals(0L,reset.advanced.profiles.getValue("alice").record.wins)
        assertTrue("human_victory" in reset.unlocked)
        assertEquals(0L,reset.record(a).matches)
    }
    @Test fun backupRoundTripAndLegacyExtension(){
        val a=completed();val record=MatchTransaction.Record(a,LifetimeStats().record(a),listOf(LudoSession.Snapshot(E.newGame(2,2))))
        assertEquals(record,ProgressBackup.read(ProgressBackup.encode(record).inputStream()))
        val old=JSONObject(MatchStore.encode(record)).apply{remove("advanced")}
        val restored=MatchStore.decode(old.toString())
        assertEquals(record.stats.matches,restored.stats.matches)
        assertEquals(AdvancedStats(),restored.stats.advanced)
        val tx=MatchTransaction()
        assertFalse(tx.replace(record){false});assertNull(tx.committed)
        assertTrue(tx.retry{true});assertEquals(record,tx.committed)
    }
    @Test fun importedRollLimitNeverWraps(){
        val active=LudoSession.Snapshot(E.newGame(2,2).copy(rolls=Int.MAX_VALUE))
        val archived=active.copy(matchId="archived-limit")
        val record=MatchTransaction.Record(active,LifetimeStats(),listOf(archived))
        val imported=ProgressBackup.read(ProgressBackup.encode(record).inputStream())
        for(snap in listOf(imported.snapshot)+imported.saved){
            val pass=LudoSession(snap);pass.commitRoll(1);pass.pass()
            assertEquals(Int.MAX_VALUE,pass.state.rolls);assertTrue(E.valid(pass.state))
            val move=LudoSession(snap);move.commitRoll(6);move.move(0)
            assertEquals(Int.MAX_VALUE,move.state.rolls);assertTrue(E.valid(move.state))
            assertEquals(move.snapshot,LudoSave.decode(LudoSave.encode(move.snapshot)))
        }
        val raw=JSONObject(LudoSave.encode(active))
        assertNull(LudoSave.decode(raw.put("rolls",Int.MAX_VALUE.toLong()+1).toString()))
        assertNull(LudoSave.decode(raw.put("rolls",-1).toString()))
    }
    @Test fun rejectInvalidBackupsAndDuplicateNames(){
        assertFalse(AdvancedStats.canUse(listOf("Alice"," alice "),emptyMap()))
        assertTrue(AdvancedStats.canUse(listOf("",""),emptyMap()))
        assertTrue(runCatching{ProgressBackup.read(ByteArray(ProgressBackup.MAX_BYTES+1).inputStream())}.isFailure)
        assertTrue(runCatching{ProgressBackup.read("{}".byteInputStream())}.isFailure)
        val a=completed();val record=MatchTransaction.Record(a,LifetimeStats().record(a))
        val json=JSONObject(String(ProgressBackup.encode(record),Charsets.UTF_8))
        json.getJSONObject("record").put("humanWins",-1)
        assertTrue(runCatching{ProgressBackup.read(json.toString().byteInputStream())}.isFailure)
    }
}
