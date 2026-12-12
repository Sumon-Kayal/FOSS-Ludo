// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.json.JSONObject

/** Versioned local backup. Restore replaces, never merges, the whole match record. */
object ProgressBackup{
    const val MAX_BYTES=1024*1024
    fun encode(record:MatchTransaction.Record):ByteArray{
        validate(record)
        val bytes=JSONObject().apply{put("backupVersion",1);put("app","com.sumon.fossludo");put("record",JSONObject(MatchStore.encode(record)))}
            .toString().toByteArray(Charsets.UTF_8)
        require(bytes.size<=MAX_BYTES)
        // Never hand a document provider a backup that our own importer cannot restore.
        check(read(bytes.inputStream())==record)
        return bytes
    }
    /** Confirm the provider persisted the exact validated export, with no trailing data. */
    fun verifyExport(input:InputStream,expected:ByteArray){
        require(expected.size<=MAX_BYTES)
        check(readBytes(input).contentEquals(expected))
    }
    private fun readBytes(input:InputStream):ByteArray{
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            val n=input.read(buffer)
            if(n<0)break
            require(n>0&&out.size()+n<=MAX_BYTES)
            out.write(buffer,0,n)
        }
        return out.toByteArray()
    }
    fun read(input:InputStream):MatchTransaction.Record{
        val raw=Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(readBytes(input))).toString()
        val j=StrictJson.objectFrom(raw)
        require(j.exactInt("backupVersion")==1&&j.exactString("app")=="com.sumon.fossludo")
        val payload=j.getJSONObject("record")
        require((payload.optionalArray("history")?.length()?:0)<=50)
        val record=MatchStore.decode(payload.toString(),complete=true)
        validate(record)
        return record
    }
    private fun validate(record:MatchTransaction.Record){
        val s=record.stats
        require(s.history.size<=50&&s.faces.size==6)
        require(listOf(s.matches,s.humanWins,s.aiWins,s.rolls,s.captures).all{it in 0..RecordCounts.LIMIT})
        require(s.humanWins+s.aiWins==s.matches)
        require(s.faces.all{it in 0..RecordCounts.LIMIT}&&s.history.all{it.id.isNotBlank()&&it.id.length<=64&&it.winner.length<=40&&it.rolls>=0&&it.captures>=0&&it.finishedAt>=0&&it.elapsedMillis>=0})
        require(s.history.map{it.id}.distinct().size==s.history.size)
        require(s.lastMatchId.length<=64)
        require(s.history.all{it.players in 2..4&&it.tokens in listOf(2,4)&&it.variant in LudoEngine.Variant.entries.map{v->v.name}&&
            (it.mode!=LudoEngine.Mode.TEAMS||it.players==4)&&it.elapsedMillis<=it.finishedAt})
        require((listOf(record.snapshot)+record.saved).all{LudoEngine.validImportedBoard(it.state)})
        require(s.unlocked.all{it in setOf("first_roll","first_home","first_capture","match_completed","ten_matches","hundred_captures","human_victory")})
    }
}
