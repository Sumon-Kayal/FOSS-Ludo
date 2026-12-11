// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import com.sumon.fossludo.ludo.LudoEngine as E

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
    @Test fun verifiedBackupPreservesActiveRollAndAllArchiveSlots(){
        val active=LudoSession(LudoSession.Snapshot(E.newGame(2,2),names=listOf("Alice","Bob"),matchId="active"))
        active.commitRoll(6)
        val archives=List(7){i->LudoSession.Snapshot(E.newGame(2,4),matchId="archive-$i")}
        val record=MatchTransaction.Record(active.snapshot,LifetimeStats().record(completed()),archives)
        val bytes=ProgressBackup.encode(record)
        ProgressBackup.verifyExport(bytes.inputStream(),bytes)
        val restored=ProgressBackup.read(bytes.inputStream())
        assertEquals(record,restored)
        assertEquals(6,restored.snapshot.pending)
        assertEquals(7,restored.saved.size)
        val tx=MatchTransaction()
        assertTrue(tx.replace(restored){true})
        assertEquals(record,tx.committed)
    }
    @Test fun exportVerificationRejectsTruncatedAlteredAndAppendedFiles(){
        val record=MatchTransaction.Record(LudoSession.Snapshot(E.newGame(2,2)),LifetimeStats())
        val bytes=ProgressBackup.encode(record)
        val changed=bytes.copyOf().apply{this[0]=0}
        for(bad in listOf(bytes.copyOf(bytes.size-1),changed,bytes+byteArrayOf(32),ByteArray(ProgressBackup.MAX_BYTES+1))){
            assertTrue(runCatching{ProgressBackup.verifyExport(bad.inputStream(),bytes)}.isFailure)
        }
    }
    @Test fun backupRejectsWrongApplicationVersionAndTrailingContent(){
        val record=MatchTransaction.Record(LudoSession.Snapshot(E.newGame(2,2)),LifetimeStats())
        val bytes=ProgressBackup.encode(record)
        val text=bytes.toString(Charsets.UTF_8)
        assertEquals("com.sumon.fossludo",JSONObject(text).getString("app"))
        for(bad in listOf(JSONObject(text).put("app","com.example.other").toString(),
            JSONObject(text).put("backupVersion",2).toString(),text+"{}",text+"\u0000")){
            assertTrue(runCatching{ProgressBackup.read(bad.byteInputStream())}.isFailure)
        }
        assertEquals(record,ProgressBackup.read((text+"\n").byteInputStream()))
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
    @Test fun legacyArchiveReservesProfilesAndOverflowIsExplicit(){
        val existing=(1..127).associate{n->"player$n" to LocalProfile("Player$n",PlayerAvatar.AUTO)}
        val active=LudoSession.Snapshot(E.newGame(2,2),names=listOf("Player1",""))
        val archived=LudoSession.Snapshot(E.newGame(2,2),names=listOf("Legacy",""))
        val record=MatchTransaction.Record(active,LifetimeStats(advanced=AdvancedStats(existing)),listOf(archived))
        assertFalse(AdvancedStats.canUse(listOf("New player"),existing,record.reservedProfileKeys()))
        assertTrue(AdvancedStats.canUse(listOf("Legacy"),existing,record.reservedProfileKeys()))
        val resumed=record.stats.record(archived)
        assertEquals(128,resumed.advanced.profiles.size)
        val full=existing+("extra" to LocalProfile("Extra",PlayerAvatar.AUTO))
        assertEquals(listOf(0),AdvancedStats.overflowSeats(archived,full))
        assertEquals(listOf("Legacy",""),archived.names)
        val guest=AdvancedStats.withOverflowGuests(archived,full)
        assertEquals(listOf("",""),guest.names)
        assertEquals(archived.state,guest.state);assertEquals(archived.matchId,guest.matchId)
        assertEquals(128,LifetimeStats(advanced=AdvancedStats(full)).record(guest).advanced.profiles.size)
        assertTrue(runCatching{AdvancedStats(full).observe(archived,false)}.isFailure)
        val legacyDone=completed("old")
        assertEquals(full,LifetimeStats(lastMatchId="old",advanced=AdvancedStats(full)).record(legacyDone).advanced.profiles)
    }
    @Test fun overbookedLegacyReservationsDoNotBlockGuestOrExistingProfiles(){
        val full=(1..128).associate{n->"player$n" to LocalProfile("Player$n",PlayerAvatar.AUTO)}
        val saved=LudoSession.Snapshot(E.newGame(2,2),names=listOf("Legacy",""))
        val active=LudoSession.Snapshot(E.newGame(2,2),names=listOf("Player1",""))
        val record=MatchTransaction.Record(active,LifetimeStats(advanced=AdvancedStats(full)),listOf(saved))
        val imported=ProgressBackup.read(ProgressBackup.encode(record).inputStream())
        val reserved=imported.reservedProfileKeys()
        assertEquals(129,(full.keys+reserved).size)
        assertTrue(AdvancedStats.canUse(listOf("",""),full,reserved))
        assertTrue(AdvancedStats.canUse(listOf("Player128",""),full,reserved))
        assertFalse(AdvancedStats.canUse(listOf("Legacy",""),full,reserved))
        assertFalse(AdvancedStats.canUse(listOf("New",""),full,reserved))
        assertFalse(AdvancedStats.canUse(listOf("Player1"," player1 "),full,reserved))
        val guest=LudoSession.Snapshot(E.newGame(2,2))
        val tx=MatchTransaction(imported)
        assertTrue(tx.submit(guest,imported.stats){true})
        assertEquals(128,tx.committed!!.stats.advanced.profiles.size)
        assertTrue(tx.committed!!.saved.contains(saved))
        val almostFull=full-"player128"
        val overbooked=reserved+"SecondLegacy"
        assertTrue(AdvancedStats.canUse(listOf("Legacy",""),almostFull,overbooked))
        assertFalse(AdvancedStats.canUse(listOf("New",""),almostFull,overbooked))
        assertFalse(AdvancedStats.canUse(listOf("Legacy","SecondLegacy"),almostFull,overbooked))
    }
    @Test fun lifetimeAndAdvancedCountersStayExportableAtLimit(){
        val limit=RecordCounts.LIMIT
        val start=LifetimeStats(matches=limit-1,humanWins=limit-1,aiWins=0,rolls=limit-1,captures=limit-1,
            faces=List(6){limit-1},advanced=AdvancedStats(profiles=mapOf("alice" to LocalProfile("Alice",PlayerAvatar.AUTO,RecordCounts(limit,limit-1)))))
        val a=completed("limit-ai",winner=1).copy(captures=listOf(2,1),faces=List(6){2})
        val s=start.record(a)
        assertEquals(limit,s.matches);assertEquals(limit-1,s.humanWins);assertEquals(1L,s.aiWins)
        val b=completed("limit-human").copy(captures=listOf(2,0),faces=List(6){2})
        val after=s.record(b)
        assertEquals(limit,after.matches);assertEquals(limit-1,after.humanWins);assertEquals(1L,after.aiWins)
        assertEquals(limit,after.rolls);assertEquals(limit,after.captures);assertEquals(List(6){limit},after.faces)
        assertEquals(limit-1,after.advanced.profiles.getValue("alice").record.wins)
        val record=MatchTransaction.Record(b,after)
        assertEquals(record,ProgressBackup.read(ProgressBackup.encode(record).inputStream()))
        assertTrue(runCatching{ProgressBackup.encode(record.copy(stats=after.copy(rolls=limit+1)))}.isFailure)
    }
    @Test fun saturatedDeadAndAutoMoveResetOnlyAfterCommit(){
        var now=0L
        val clock=TurnClock{now}
        val start=LudoSession.Snapshot(E.newGame(2,2,E.Variant.FOSS_CLASSIC)
            .copy(positions=listOf(listOf(55,56),listOf(-1,-1)),rolls=Int.MAX_VALUE),timerSeconds=15)
        fun phase(s:LudoSession.Snapshot)="${s.matchId}:${s.state.rolls}:${s.state.turn}:${s.pending}"
        clock.start(phase(start),15);now=10000;clock.pause()
        assertEquals(5000L,clock.remaining())
        clock.afterCommit(start,start.copy(avatars=listOf(PlayerAvatar.STAR,PlayerAvatar.AUTO)))
        clock.start(phase(start),15);assertEquals(5000L,clock.remaining())
        val pass=LudoSession(start);pass.commitRoll(6);val pending=pass.snapshot;pass.pass()
        assertEquals(phase(start),phase(pass.snapshot))
        clock.afterCommit(start,pending);clock.afterCommit(pending,pass.snapshot)
        clock.start(phase(pass.snapshot),15);assertEquals(15000L,clock.remaining())
        val auto=LudoSession(start.copy(state=start.state.copy(positions=listOf(listOf(0,56),listOf(-1,-1))),autoMove=true))
        auto.commitRoll(6);val beforeMove=auto.snapshot;auto.move(0)
        now+=8000;clock.pause();clock.afterCommit(beforeMove,auto.snapshot)
        clock.start(phase(auto.snapshot),15);assertEquals(15000L,clock.remaining())
        assertEquals(Int.MAX_VALUE,auto.state.rolls)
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
