package com.sumon.fofssludo.ludo

import org.json.JSONArray
import org.json.JSONObject
import com.sumon.fofssludo.ludo.LudoEngine as E
import com.sumon.fofssludo.ludo.LudoSession.Snapshot

object LudoSave {
    fun encode(s:Snapshot):String=JSONObject().apply{
        put("version",1);put("pending",s.pending);put("bots",s.versusBots);put("level",s.level.name)
        put("colours",JSONArray(s.state.colours.map{it.name}))
        put("tokens",s.state.tokenCount)
        put("positions",JSONArray(s.state.positions.map{JSONArray(it)}))
        put("turn",s.state.turn);put("sixes",s.state.sixes);put("winner",s.state.winner)
        put("rolls",s.state.rolls);put("variant",s.state.variant.name)
    }.toString()
    fun decode(raw:String):Snapshot?=runCatching{
        val j=JSONObject(raw);require(j.getInt("version")==1)
        val c=j.getJSONArray("colours");val p=j.getJSONArray("positions")
        require(c.length() in 2..4 && p.length()==c.length())
        val n=j.getInt("tokens");require(n in listOf(2,4))
        val colours=List(c.length()){E.Colour.valueOf(c.getString(it))}
        val positions=List(p.length()){i->
            val r=p.getJSONArray(i);require(r.length()==n);List(n){r.getInt(it)}
        }
        val s=E.State(colours,n,positions,j.getInt("turn"),j.getInt("sixes"),
            j.getInt("winner"),j.getInt("rolls"),E.Variant.valueOf(j.getString("variant")))
        val result=Snapshot(s,j.getInt("pending"),j.getBoolean("bots"),E.Level.valueOf(j.getString("level")))
        LudoSession(result) // validate
        result
    }.getOrNull()
}
