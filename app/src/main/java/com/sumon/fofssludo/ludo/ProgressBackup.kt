// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.json.JSONObject

/** Versioned local backup. Restore replaces, never merges, the whole match record. */
object ProgressBackup{
    const val MAX_BYTES=1024*1024
    fun encode(record:MatchTransaction.Record):ByteArray{
        validate(record)
        val bytes=JSONObject().apply{put("backupVersion",1);put("app","com.sumon.fofssludo");put("record",JSONObject(MatchStore.encode(record)))}
            .toString().toByteArray(Charsets.UTF_8)
        require(bytes.size<=MAX_BYTES)
        return bytes
    }
    fun read(input:InputStream):MatchTransaction.Record{
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            val n=input.read(buffer)
            if(n<0)break
            require(n>0&&out.size()+n<=MAX_BYTES)
            out.write(buffer,0,n)
        }
        val raw=Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(out.toByteArray())).toString()
        val j=JSONObject(raw);require(j.getInt("backupVersion")==1&&j.getString("app")=="com.sumon.fofssludo")
        val payload=j.getJSONObject("record")
        require((payload.optJSONArray("history")?.length()?:0)<=50)
        val record=MatchStore.decode(payload.toString())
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
        require(s.unlocked.all{it in setOf("first_roll","first_home","first_capture","match_completed","ten_matches","hundred_captures","human_victory")})
    }
}
