package com.sumon.fofssludo.ludo

import org.json.JSONArray
import org.json.JSONObject
import com.sumon.fofssludo.ludo.LudoEngine as E
import com.sumon.fofssludo.ludo.LudoSession.Snapshot

object LudoSave {
    fun encode(s:Snapshot):String=JSONObject().apply{
        put("version",2);put("pending",s.pending);put("bots",s.versusBots);put("level",s.level.name)
        put("names",JSONArray(s.names));put("botSeats",JSONArray(s.botSeats.sorted()))
        put("seatRolls",JSONArray(s.seatRolls));put("captures",JSONArray(s.captures))
        put("matchId",s.matchId)
        put("colours",JSONArray(s.state.colours.map{it.name}))
        put("tokens",s.state.tokenCount)
        put("positions",JSONArray(s.state.positions.map{JSONArray(it)}))
        put("turn",s.state.turn);put("sixes",s.state.sixes);put("winner",s.state.winner)
        put("rolls",s.state.rolls);put("variant",s.state.variant.name)
    }.toString()
    fun decode(raw:String):Snapshot?=runCatching{
        val j=JSONObject(raw);val version=j.getInt("version");require(version in 1..2)
        val c=j.getJSONArray("colours");val p=j.getJSONArray("positions")
        require(c.length() in 2..4 && p.length()==c.length())
        val n=j.getInt("tokens");require(n in listOf(2,4))
        val colours=List(c.length()){E.Colour.valueOf(c.getString(it))}
        val positions=List(p.length()){i->
            val r=p.getJSONArray(i);require(r.length()==n);List(n){r.getInt(it)}
        }
        val s=E.State(colours,n,positions,j.getInt("turn"),j.getInt("sixes"),
            j.getInt("winner"),j.getInt("rolls"),E.Variant.valueOf(j.getString("variant")))
        val basic=Snapshot(s,j.getInt("pending"),j.getBoolean("bots"),E.Level.valueOf(j.getString("level")))
        fun ints(key:String):List<Int>{val a=j.getJSONArray(key);return List(a.length()){a.getInt(it)}}
        val result=if(version==1)basic.copy(matchId=java.util.UUID.nameUUIDFromBytes(raw.toByteArray(Charsets.UTF_8)).toString()) else basic.copy(
            names=j.getJSONArray("names").let{a->List(a.length()){a.getString(it)}},
            botSeats=ints("botSeats").toSet(),seatRolls=ints("seatRolls"),
            captures=ints("captures"),matchId=j.getString("matchId"))
        LudoSession(result) // validate
        result
    }.getOrNull()
}
