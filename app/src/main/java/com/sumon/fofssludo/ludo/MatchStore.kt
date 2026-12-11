// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import java.io.File
import org.json.JSONObject
import org.json.JSONArray

/** Single private atomic record for match state and lifetime counters.
 * An unreadable existing record is never treated as an absent record.
 */
class MatchStore(file:File){
    private val atomic=AtomicRecordFile(file)
    fun read():MatchTransaction.Record? =
        atomic.read()?.let{decode(it.toString(Charsets.UTF_8))}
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
        fun decode(raw:String):MatchTransaction.Record{
            val j=JSONObject(raw);require(j.getInt("format")==1)
            val s=checkNotNull(LudoSave.decode(j.getJSONObject("match").toString()))
            val stats=LifetimeStats(j.getLong("matches"),j.getLong("humanWins"),j.getLong("aiWins"),
                j.getLong("rolls"),j.getLong("captures"),j.getInt("bestRolls"),j.getString("lastMatchId"),
                j.optJSONArray("faces")?.let{a->List(a.length()){a.getLong(it)}}?:List(6){0L},
                j.optJSONArray("history")?.let{a->List(a.length().coerceAtMost(50)){i->a.getJSONObject(i).let{h->
                    MatchHistory(h.getString("id"),h.getString("winner"),h.getBoolean("ai"),h.getInt("players"),h.getInt("tokens"),
                        h.getString("variant"),h.getInt("rolls"),h.getLong("captures"),h.getLong("finishedAt"),h.getLong("elapsedMillis"),h.optString("winnerColour").takeIf{it.isNotEmpty()}?.let{LudoEngine.Colour.valueOf(it)},h.optString("mode").takeIf{it.isNotEmpty()}?.let{LudoEngine.Mode.valueOf(it)},h.optString("difficulty").takeIf{it.isNotEmpty()}?.also{require(it in AdvancedStats.DIFFICULTIES)})
                }}}?:emptyList(),
                j.optJSONArray("unlocked")?.let{a->List(a.length()){a.getString(it)}.toSet()}?:emptySet(),
                j.optInt("humanStreak"),j.optInt("bestHumanStreak"),
                j.optJSONObject("advanced")?.let{AdvancedStatsCodec.decode(it)}?:AdvancedStats())
            require(stats.matches>=0&&stats.humanWins>=0&&stats.aiWins>=0&&stats.rolls>=0&&stats.captures>=0&&stats.bestRolls>=0)
            require(stats.faces.size==6&&stats.faces.all{it>=0}&&stats.humanStreak>=0&&stats.bestHumanStreak>=stats.humanStreak)
            val saved=j.optJSONArray("saved")?.let{a->require(a.length()<=7);List(a.length()){checkNotNull(LudoSave.decode(a.getJSONObject(it).toString()))}}?:emptyList()
            require(saved.all{it.state.winner<0&&it.matchId!=s.matchId}&&saved.map{it.matchId}.distinct().size==saved.size)
            return MatchTransaction.Record(s,stats,saved)
        }
    }
}
