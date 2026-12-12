// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import java.util.Locale
import org.json.JSONObject
import com.sumon.fossludo.ludo.LudoEngine as E

/** Counters survive history eviction. Named human seats opt into a reusable local
 * profile; blank names are guests. Case-insensitive names are local identifiers. */
data class RecordCounts(val played:Long=0,val wins:Long=0,val fastestMillis:Long=0){
    init{require(played in 0..LIMIT&&wins in 0..played&&fastestMillis>=0)}
    fun add(won:Boolean,duration:Long)=RecordCounts(
        (played+1).coerceAtMost(LIMIT),wins+if(won&&played<LIMIT)1 else 0,
        if(won&&duration>0&&(fastestMillis==0L||duration<fastestMillis))duration else fastestMillis)
    companion object{const val LIMIT=1_000_000_000_000L}
}
data class LocalProfile(val name:String,val avatar:PlayerAvatar,val record:RecordCounts=RecordCounts()){
    init{require(name.isNotBlank()&&name==name.trim()&&name.length<=40)}
}
data class AdvancedStats(val profiles:Map<String,LocalProfile> = emptyMap(),
    val modes:Map<E.Mode,RecordCounts> = emptyMap(),
    val difficulty:Map<String,RecordCounts> = emptyMap(),val fastestHumanMillis:Long=0){
    init{
        require(profiles.size<=MAX_PROFILES&&profiles.all{(id,value)->id==key(value.name)})
        require(difficulty.keys.all{it in DIFFICULTIES}&&fastestHumanMillis>=0)
    }
    fun observe(s:LudoSession.Snapshot,completed:Boolean):AdvancedStats{
        require((profiles.keys+profileKeys(s)).size<=MAX_PROFILES){"Profile capacity must be checked before play"}
        val names=profiles.toMutableMap()
        val winners=if(completed)E.winners(s.state).toSet() else emptySet()
        val duration=if(s.startedAt>0&&s.finishedAt>s.startedAt)s.finishedAt-s.startedAt else 0L
        val named=s.names.indices.filter{it !in s.botSeats&&s.names[it].isNotBlank()}
            .groupBy{key(s.names[it])}
        for((id,seats) in named){
            val old=names[id]?:LocalProfile(s.names[seats.first()].trim(),s.avatars[seats.first()])
            names[id]=if(completed)old.copy(record=old.record.add(seats.any{it in winners},duration)) else old
        }
        if(!completed)return copy(profiles=names.toMap())
        val won=winners.any{it !in s.botSeats}
        val group=group(s)
        return copy(profiles=names.toMap(),
            modes=modes+(s.state.mode to (modes[s.state.mode]?:RecordCounts()).add(won,duration)),
            difficulty=difficulty+(group to (difficulty[group]?:RecordCounts()).add(won,duration)),
            fastestHumanMillis=if(won&&duration>0&&(fastestHumanMillis==0L||duration<fastestHumanMillis))duration else fastestHumanMillis)
    }
    fun reset()=AdvancedStats(profiles.mapValues{(_,p)->p.copy(record=RecordCounts())})
    companion object{
        const val MAX_PROFILES=128
        val DIFFICULTIES=listOf("LOCAL","EASY","MEDIUM","HARD","MIXED")
        fun key(name:String)=name.trim().lowercase(Locale.ROOT)
        fun group(s:LudoSession.Snapshot):String{
            val levels=s.botSeats.map{s.seatLevels[it]}.distinct()
            return when(levels.size){0->"LOCAL";1->levels.single().name;else->"MIXED"}
        }
        fun profileKeys(s:LudoSession.Snapshot):Set<String> =
            s.names.indices.filter{it !in s.botSeats&&s.names[it].isNotBlank()}.map{key(s.names[it])}.toSet()

        fun canUse(names:List<String>,existing:Map<String,LocalProfile>,reserved:Set<String> = emptySet()):Boolean{
            val keys=names.filter{it.isNotBlank()}.map(::key)
            if(keys.size!=keys.distinct().size)return false
            // Actual profile allocation must always fit. Legacy imports may
            // already have more promised identities than available capacity;
            // allow guests and existing/reserved names without adding new
            // promises. Resuming an overflow slot still requires confirmation.
            val protected=existing.keys+reserved
            return (existing.keys+keys).size<=MAX_PROFILES &&
                (protected+keys).size<=maxOf(MAX_PROFILES,protected.size)
        }

        /** Only legacy/previously imported over-capacity matches need this path.
         * Do not change a saved snapshot unless the player explicitly accepts.
         */
        fun overflowSeats(s:LudoSession.Snapshot,existing:Map<String,LocalProfile>):List<Int>{
            val accepted=existing.keys.toMutableSet()
            return s.names.indices.filter{i->
                if(i in s.botSeats||s.names[i].isBlank())false
                else{
                    val id=key(s.names[i])
                    if(id in accepted)false
                    else if(accepted.size<MAX_PROFILES){accepted.add(id);false}
                    else true
                }
            }
        }
        fun withOverflowGuests(s:LudoSession.Snapshot,existing:Map<String,LocalProfile>):LudoSession.Snapshot{
            val seats=overflowSeats(s,existing).toSet()
            return s.copy(names=s.names.mapIndexed{i,name->if(i in seats)"" else name})
        }
    }
}

/** Optional extension to format-1 records; older records retain their totals. */
internal object AdvancedStatsCodec{
    private fun counts(c:RecordCounts)=JSONObject().apply{
        put("played",c.played);put("wins",c.wins);put("fastestMillis",c.fastestMillis)
    }
    private fun counts(j:JSONObject)=RecordCounts(j.exactLong("played"),j.exactLong("wins"),j.exactLong("fastestMillis"))
    fun encode(s:AdvancedStats)=JSONObject().apply{
        put("fastestHumanMillis",s.fastestHumanMillis)
        put("profiles",JSONObject().apply{for((key,p) in s.profiles)put(key,JSONObject().apply{
            put("name",p.name);put("avatar",p.avatar.name);put("record",counts(p.record))
        })})
        put("modes",JSONObject().apply{for((key,c) in s.modes)put(key.name,counts(c))})
        put("difficulty",JSONObject().apply{for((key,c) in s.difficulty)put(key,counts(c))})
    }
    fun decode(j:JSONObject):AdvancedStats{
        fun <T> map(key:String,max:Int,read:(String,JSONObject)->T):Map<String,T>{
            val objectMap=j.getJSONObject(key);require(objectMap.length()<=max)
            return objectMap.keys().asSequence().associateWith{read(it,objectMap.getJSONObject(it))}
        }
        return AdvancedStats(
            map("profiles",AdvancedStats.MAX_PROFILES){_,p->LocalProfile(p.exactString("name"),PlayerAvatar.valueOf(p.exactString("avatar")),counts(p.getJSONObject("record")))},
            map("modes",E.Mode.entries.size){_,p->counts(p)}.mapKeys{E.Mode.valueOf(it.key)},
            map("difficulty",AdvancedStats.DIFFICULTIES.size){_,p->counts(p)},
            j.exactLong("fastestHumanMillis"))
    }
}
