// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import java.io.File
import org.json.JSONObject
import org.json.JSONArray

/** Single private atomic record for match state and lifetime counters.
 * An unreadable existing record is never treated as an absent record.
 */
class MatchStore(file:File){
    private val atomic=AtomicRecordFile(file)
    fun read():MatchTransaction.Record? =
        atomic.read()?.let{decode(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(it)).toString())}
    fun write(record:MatchTransaction.Record):Boolean =
        atomic.write(encode(record).toByteArray(Charsets.UTF_8))
    companion object {
        fun encode(r:MatchTransaction.Record):String=JSONObject().apply{
            put("format",1);put("match",JSONObject(LudoSave.encode(r.snapshot)));put("saved",JSONArray(r.saved.map{JSONObject(LudoSave.encode(it))}))
            val s=r.stats
            put("matches",s.matches);put("humanWins",s.humanWins);put("aiWins",s.aiWins)
            put("rolls",s.rolls);put("captures",s.captures);put("bestRolls",s.bestRolls);put("lastMatchId",s.lastMatchId)
            put("faces",JSONArray(s.faces));put("unlocked",JSONArray(s.unlocked.sorted()))
            put("humanStreak",s.humanStreak);put("bestHumanStreak",s.bestHumanStreak);put("advanced",AdvancedStatsCodec.encode(s.advanced))
            put("history",JSONArray(s.history.map{h->JSONObject().apply{
                put("id",h.id);put("winner",h.winner);h.winnerColour?.let{put("winnerColour",it.name)};put("ai",h.ai);put("players",h.players);put("tokens",h.tokens)
                h.mode?.let{put("mode",it.name)};h.difficulty?.let{put("difficulty",it)}
                put("variant",h.variant);put("rolls",h.rolls);put("captures",h.captures);put("finishedAt",h.finishedAt);put("elapsedMillis",h.elapsedMillis)
            }}))
        }.toString()
        fun decode(raw:String,complete:Boolean=false):MatchTransaction.Record{
            val j=StrictJson.objectFrom(raw);require(j.exactInt("format")==1)
            if(complete)require(listOf("saved","faces","history","unlocked","humanStreak","bestHumanStreak","advanced").all{j.has(it)})
            val s=checkNotNull(LudoSave.decode(j.getJSONObject("match").toString(),complete))
            val stats=LifetimeStats(j.exactLong("matches"),j.exactLong("humanWins"),j.exactLong("aiWins"),
                j.exactLong("rolls"),j.exactLong("captures"),j.exactInt("bestRolls"),j.exactString("lastMatchId"),
                j.optionalArray("faces")?.let{a->List(a.length()){a.exactLong(it)}}?:List(6){0L},
                j.optionalArray("history")?.let{a->require(a.length()<=50);List(a.length()){i->a.getJSONObject(i).let{h->
                    MatchHistory(h.exactString("id"),h.exactString("winner"),h.exactBoolean("ai"),h.exactInt("players"),h.exactInt("tokens"),
                        h.exactString("variant"),h.exactInt("rolls"),h.exactLong("captures"),h.exactLong("finishedAt"),h.exactLong("elapsedMillis"),h.optionalString("winnerColour").takeIf{it.isNotEmpty()}?.let{LudoEngine.Colour.valueOf(it)},h.optionalString("mode").takeIf{it.isNotEmpty()}?.let{LudoEngine.Mode.valueOf(it)},h.optionalString("difficulty").takeIf{it.isNotEmpty()}?.also{require(it in AdvancedStats.DIFFICULTIES)})
                }}}?:emptyList(),
                j.optionalArray("unlocked")?.let{a->List(a.length()){a.exactString(it)}.let{require(it.distinct().size==it.size);it.toSet()}}?:emptySet(),
                j.optionalInt("humanStreak"),j.optionalInt("bestHumanStreak"),
                j.optionalObject("advanced")?.let{AdvancedStatsCodec.decode(it)}?:AdvancedStats())
            require(stats.matches>=0&&stats.humanWins>=0&&stats.aiWins>=0&&stats.rolls>=0&&stats.captures>=0&&stats.bestRolls>=0)
            require(stats.faces.size==6&&stats.faces.all{it>=0}&&stats.humanStreak>=0&&stats.bestHumanStreak>=stats.humanStreak)
            val saved=j.optionalArray("saved")?.let{a->require(a.length()<=7);List(a.length()){checkNotNull(LudoSave.decode(a.getJSONObject(it).toString(),complete))}}?:emptyList()
            require(saved.all{it.state.winner<0&&it.matchId!=s.matchId}&&saved.map{it.matchId}.distinct().size==saved.size)
            return MatchTransaction.Record(s,stats,saved)
        }
    }
}
