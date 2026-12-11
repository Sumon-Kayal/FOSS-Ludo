// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import org.json.JSONObject
import org.json.JSONArray

/** Single private atomic record for match state and lifetime counters.
 * An unreadable existing record is never treated as an absent record.
 */
class MatchStore(file:File){
    private val atomic=AtomicFile(file)
    private val base=file
    fun read():MatchTransaction.Record? {
        val bytes=try{atomic.openRead().use{it.readBytes()}}catch(e:FileNotFoundException){
            if(base.exists()||File(base.path+".bak").exists())throw e
            return null
        }
        return decode(bytes.toString(Charsets.UTF_8))
    }
    fun write(record:MatchTransaction.Record):Boolean {
        val bytes=encode(record).toByteArray(Charsets.UTF_8)
        val stream=try{atomic.startWrite()}catch(e:IOException){return false}
        try{
            stream.write(bytes);stream.fd.sync()
        }catch(e:IOException){atomic.failWrite(stream);return false}
        atomic.finishWrite(stream)
        // AtomicFile can log a finish failure instead of throwing; verify the
        // exact durable record before granting permission to continue.
        return try{atomic.openRead().use{it.readBytes()}.contentEquals(bytes)}
        catch(e:IOException){false}
    }
    companion object {
        fun encode(r:MatchTransaction.Record):String=JSONObject().apply{
            put("format",1);put("match",JSONObject(LudoSave.encode(r.snapshot)))
            val s=r.stats
            put("matches",s.matches);put("humanWins",s.humanWins);put("aiWins",s.aiWins)
            put("rolls",s.rolls);put("captures",s.captures);put("bestRolls",s.bestRolls);put("lastMatchId",s.lastMatchId)
            put("faces",JSONArray(s.faces));put("unlocked",JSONArray(s.unlocked.sorted()))
            put("humanStreak",s.humanStreak);put("bestHumanStreak",s.bestHumanStreak)
            put("history",JSONArray(s.history.map{h->JSONObject().apply{
                put("id",h.id);put("winner",h.winner);put("ai",h.ai);put("players",h.players);put("tokens",h.tokens)
                put("variant",h.variant);put("rolls",h.rolls);put("captures",h.captures);put("finishedAt",h.finishedAt);put("elapsedMillis",h.elapsedMillis)
            }}))
        }.toString()
        fun decode(raw:String):MatchTransaction.Record{
            val j=JSONObject(raw);require(j.getInt("format")==1)
            val s=checkNotNull(LudoSave.decode(j.getJSONObject("match").toString()))
            val stats=LifetimeStats(j.getLong("matches"),j.getLong("humanWins"),j.getLong("aiWins"),
                j.getLong("rolls"),j.getLong("captures"),j.getInt("bestRolls"),j.getString("lastMatchId"),
                j.optJSONArray("faces")?.let{a->List(a.length()){a.getLong(it)}}?:List(6){0L},
                j.optJSONArray("history")?.let{a->List(a.length().coerceAtMost(50)){i->a.getJSONObject(i).let{h->
                    MatchHistory(h.getString("id"),h.getString("winner"),h.getBoolean("ai"),h.getInt("players"),h.getInt("tokens"),
                        h.getString("variant"),h.getInt("rolls"),h.getLong("captures"),h.getLong("finishedAt"),h.getLong("elapsedMillis"))
                }}}?:emptyList(),
                j.optJSONArray("unlocked")?.let{a->List(a.length()){a.getString(it)}.toSet()}?:emptySet(),
                j.optInt("humanStreak"),j.optInt("bestHumanStreak"))
            require(stats.matches>=0&&stats.humanWins>=0&&stats.aiWins>=0&&stats.rolls>=0&&stats.captures>=0&&stats.bestRolls>=0)
            require(stats.faces.size==6&&stats.faces.all{it>=0}&&stats.humanStreak>=0&&stats.bestHumanStreak>=stats.humanStreak)
            return MatchTransaction.Record(s,stats)
        }
    }
}
