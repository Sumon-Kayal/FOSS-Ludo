// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import com.sumon.fossludo.ludo.LudoEngine as E

class BackupValidationTest {
    private fun record()=MatchTransaction.Record(LudoSession.Snapshot(E.newGame(2,2)),LifetimeStats())
    private fun backup()=JSONObject(ProgressBackup.encode(record()).toString(Charsets.UTF_8))
    private fun rejects(json:String){assertTrue(runCatching{ProgressBackup.read(json.byteInputStream())}.isFailure)}
    @Test fun numericValuesMustBeIntegralAndInRange(){
        for(v in listOf<Any>(4294967296L,4294967302L,1.9,"0",true,JSONObject.NULL)){
            val j=backup()
            j.getJSONObject("record").getJSONObject("match").put("pending",v)
            rejects(j.toString())
        }
        for(v in listOf("1.0","1e0","9223372036854775808","01","\"1\"")){
            val j=backup().toString()
            rejects(j.replace(Regex("\"backupVersion\"\\s*:\\s*1"),"\"backupVersion\":$v"))
        }
    }
    @Test fun rejectsDeepDuplicateAndNonStandardJson(){
        val raw=backup().toString()
        rejects(raw.dropLast(1)+",\"extra\":"+ "[".repeat(10000)+"0"+"]".repeat(10000)+"}")
        rejects(raw.dropLast(1)+",\"app\":\"com.sumon.fossludo\"}")
        rejects(raw.dropLast(1)+",}")
        rejects("/*comment*/$raw")
        rejects(raw.replace("\"backupVersion\"","'backupVersion'"))
    }
    @Test fun completeBackupMustNotDropFields(){
        for(key in listOf("saved","faces","history","unlocked","humanStreak","bestHumanStreak","advanced")){
            val j=backup();j.getJSONObject("record").remove(key);rejects(j.toString())
            val wrong=backup();wrong.getJSONObject("record").put(key,JSONObject.NULL);rejects(wrong.toString())
        }
    }
    @Test fun rejectsOpposingOverlapButAllowsSafeAndAlliedStacks(){
        val base=E.newGame(2,2)
        val bad=base.copy(positions=listOf(listOf(4,-1),listOf(30,-1)))
        assertFalse(E.validImportedBoard(bad))
        val j=backup()
        val match=j.getJSONObject("record").getJSONObject("match")
        match.put("positions",org.json.JSONArray(listOf(org.json.JSONArray(listOf(4,-1)),org.json.JSONArray(listOf(30,-1)))))
        rejects(j.toString())
        assertTrue(E.validImportedBoard(base.copy(positions=listOf(listOf(8,-1),listOf(34,-1)))))
        val teams=E.newGame(4,2,mode=E.Mode.TEAMS)
        assertTrue(E.validImportedBoard(teams.copy(positions=listOf(listOf(4,-1),listOf(-1,-1),listOf(30,-1),listOf(-1,-1)))))
    }
    @Test fun invalidHistoryMetadataIsRejected(){
        val match=LudoSession.Snapshot(E.newGame(2,2).copy(positions=listOf(listOf(56,56),listOf(-1,-1)),winner=0,rolls=12),startedAt=1000,finishedAt=2000)
        val record=MatchTransaction.Record(match,LifetimeStats().record(match))
        val raw=ProgressBackup.encode(record).toString(Charsets.UTF_8)
        for((key,value) in listOf("players" to 5,"tokens" to 3,"variant" to "UNKNOWN","elapsedMillis" to 2001,"mode" to "TEAMS")){
            val j=JSONObject(raw);j.getJSONObject("record").getJSONArray("history").getJSONObject(0).put(key,value)
            rejects(j.toString())
        }
    }
}
