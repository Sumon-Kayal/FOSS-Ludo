package com.sumon.fossludo.ludo

import org.json.JSONArray
import org.json.JSONObject
import com.sumon.fossludo.ludo.LudoEngine as E
import com.sumon.fossludo.ludo.LudoSession.Snapshot

object LudoSave {
    fun encode(s:Snapshot):String=JSONObject().apply{
        put("version",5);put("pending",s.pending);put("bots",s.versusBots);put("level",s.level.name)
        put("names",JSONArray(s.names));put("avatars",JSONArray(s.avatars.map{it.name}));put("botSeats",JSONArray(s.botSeats.sorted()))
        put("seatRolls",JSONArray(s.seatRolls));put("captures",JSONArray(s.captures))
        put("matchId",s.matchId);put("seatLevels",JSONArray(s.seatLevels.map{it.name}))
        put("faces",JSONArray(s.faces));put("startedAt",s.startedAt);put("finishedAt",s.finishedAt);put("autoMove",s.autoMove)
        val rules=s.state.rules
        put("rules",JSONObject().apply{put("blockades",rules.blockades);put("captureBonus",rules.captureBonus);put("homeBonus",rules.homeBonus);put("unusableSixBonus",rules.unusableSixBonus)})
        put("colours",JSONArray(s.state.colours.map{it.name}))
        put("tokens",s.state.tokenCount)
        put("positions",JSONArray(s.state.positions.map{JSONArray(it)}))
        put("turn",s.state.turn);put("sixes",s.state.sixes);put("winner",s.state.winner)
        put("rolls",s.state.rolls);put("variant",s.state.variant.name);put("mode",s.state.mode.name);put("order",JSONArray(s.state.order));put("timerSeconds",s.timerSeconds)
    }.toString()
    fun decode(raw:String,complete:Boolean=false):Snapshot?=runCatching{
        val j=StrictJson.objectFrom(raw);val version=j.exactInt("version");require(version in 1..5&&(!complete||version==5))
        val c=j.getJSONArray("colours");val p=j.getJSONArray("positions")
        require(c.length() in 2..4 && p.length()==c.length())
        val n=j.exactInt("tokens");require(n in listOf(2,4))
        val colours=List(c.length()){E.Colour.valueOf(c.exactString(it))}
        val positions=List(p.length()){i->
            val r=p.getJSONArray(i);require(r.length()==n);List(n){r.exactInt(it)}
        }
        val variant=E.Variant.valueOf(j.exactString("variant"))
        val rules=if(version<3)E.HouseRules.preset(variant) else j.getJSONObject("rules").let{
            E.HouseRules(it.exactBoolean("blockades"),it.exactBoolean("captureBonus"),it.exactBoolean("homeBonus"),it.exactBoolean("unusableSixBonus"))}
        // Match the engine non-negative Int counter range before narrowing JSON values.
        val rolls=j.exactLong("rolls");require(rolls in 0L..Int.MAX_VALUE.toLong())
        val s=E.State(colours,n,positions,j.exactInt("turn"),j.exactInt("sixes"),
            j.exactInt("winner"),rolls.toInt(),variant,rules,
            if(version<4)E.Mode.CLASSIC else E.Mode.valueOf(j.exactString("mode")),
            if(version<4)emptyList() else j.getJSONArray("order").let{a->List(a.length()){a.exactInt(it)}})
        val basic=Snapshot(s,j.exactInt("pending"),j.exactBoolean("bots"),E.Level.valueOf(j.exactString("level")),startedAt=0L)
        fun ints(key:String):List<Int>{val a=j.getJSONArray(key);return List(a.length()){a.exactInt(it)}}
        val legacy=if(version==1)basic.copy(matchId=java.util.UUID.nameUUIDFromBytes(raw.toByteArray(Charsets.UTF_8)).toString()) else basic.copy(
            names=j.getJSONArray("names").let{a->List(a.length()){a.exactString(it)}},
            botSeats=ints("botSeats").let{require(it.distinct().size==it.size);it.toSet()},seatRolls=ints("seatRolls"),
            captures=ints("captures"),matchId=j.exactString("matchId"))
        val result=if(version<3)legacy else legacy.copy(
            seatLevels=j.getJSONArray("seatLevels").let{a->List(a.length()){E.Level.valueOf(a.exactString(it))}},
            faces=ints("faces"),startedAt=j.exactLong("startedAt"),finishedAt=j.exactLong("finishedAt"),autoMove=j.exactBoolean("autoMove"),timerSeconds=if(version<4)0 else j.exactInt("timerSeconds"),
            avatars=if(version<5)basic.avatars else j.getJSONArray("avatars").let{a->require(a.length()==colours.size);List(a.length()){PlayerAvatar.valueOf(a.exactString(it))}})
        LudoSession(result) // validate
        result
    }.getOrNull()
}
