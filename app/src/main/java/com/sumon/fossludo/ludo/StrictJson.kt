// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import org.json.JSONArray
import org.json.JSONObject

/** Backup/save data uses only integral JSON numbers. Parse the same strict subset
 * on Android and the JVM, rejecting duplicate keys and bounding recursion before
 * constructing any JSON containers. No coercing org.json getters are used. */
internal object StrictJson {
    // Includes containers and primitive values across all fields, even unknown ones.
    internal const val MAX_VALUES=32_768
    fun objectFrom(raw:String):JSONObject {
        require(raw.length<=ProgressBackup.MAX_BYTES)
        return Parser(raw).parse()
    }
    private class Parser(private val raw:String) {
        private var pos=0
        private var values=0
        private fun whitespace(){while(pos<raw.length&&raw[pos] in " \t\r\n")pos++}
        private fun take(c:Char):Boolean{whitespace();if(pos<raw.length&&raw[pos]==c){pos++;return true};return false}
        private fun expect(c:Char){require(take(c)){"Invalid JSON at $pos"}}
        fun parse():JSONObject {
            val value=value(0) as? JSONObject ?: throw IllegalArgumentException("Expected JSON object")
            whitespace();require(pos==raw.length);return value
        }
        private fun value(depth:Int):Any {
            require(depth<=32){"JSON nesting limit exceeded"}
            require(++values<=MAX_VALUES){"JSON value limit exceeded"}
            whitespace();require(pos<raw.length)
            return when(raw[pos]){
                '{'->{
                    pos++;val result=JSONObject();val keys=mutableSetOf<String>()
                    if(!take('}')){
                        do {
                            whitespace();val key=string()
                            require(keys.add(key)){"Duplicate JSON key"}
                            expect(':');result.put(key,value(depth+1))
                        }while(take(','))
                        expect('}')
                    };result
                }
                '['->{
                    pos++;val result=JSONArray()
                    if(!take(']')){
                        do{result.put(value(depth+1))}while(take(','))
                        expect(']')
                    };result
                }
                '"'->string()
                't'->literal("true",true)
                'f'->literal("false",false)
                'n'->literal("null",JSONObject.NULL)
                '-',in '0'..'9'->number()
                else->throw IllegalArgumentException("Invalid JSON value")
            }
        }
        private fun literal(token:String,value:Any):Any{require(raw.startsWith(token,pos));pos+=token.length;return value}
        private fun number():Long{
            val start=pos
            if(raw[pos]=='-')pos++
            require(pos<raw.length&&raw[pos] in '0'..'9')
            if(raw[pos]=='0')pos++ else while(pos<raw.length&&raw[pos] in '0'..'9')pos++
            return raw.substring(start,pos).toLongOrNull()?:throw IllegalArgumentException("Integer out of range")
        }
        private fun string():String{
            require(pos<raw.length&&raw[pos++]=='"')
            val out=StringBuilder()
            while(pos<raw.length){
                val c=raw[pos++]
                if(c=='"')return out.toString()
                require(c>='\u0020')
                if(c!='\\'){out.append(c);continue}
                require(pos<raw.length)
                when(val e=raw[pos++]){
                    '"','\\','/'->out.append(e)
                    'b'->out.append('\b')
                    'f'->out.append('\u000c')
                    'n'->out.append('\n')
                    'r'->out.append('\r')
                    't'->out.append('\t')
                    'u'->{
                        require(pos+4<=raw.length)
                        val hex=raw.substring(pos,pos+4)
                        require(hex.all{it in '0'..'9'||it in 'a'..'f'||it in 'A'..'F'})
                        out.append(hex.toInt(16).toChar());pos+=4
                    }
                    else->throw IllegalArgumentException("Invalid JSON escape")
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }
    }
}
private fun integral(v:Any):Long=when(v){
    is Int->v.toLong()
    is Long->v
    else->throw IllegalArgumentException("Expected integral JSON number")
}
private fun narrow(v:Long):Int{require(v in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong());return v.toInt()}
internal fun JSONObject.exactLong(key:String)=integral(get(key))
internal fun JSONObject.exactInt(key:String)=narrow(exactLong(key))
internal fun JSONArray.exactLong(index:Int)=integral(get(index))
internal fun JSONArray.exactInt(index:Int)=narrow(exactLong(index))
internal fun JSONObject.exactString(key:String)=get(key) as? String?:throw IllegalArgumentException("Expected string: $key")
internal fun JSONArray.exactString(index:Int)=get(index) as? String?:throw IllegalArgumentException("Expected string")
internal fun JSONObject.exactBoolean(key:String)=get(key) as? Boolean?:throw IllegalArgumentException("Expected boolean: $key")
internal fun JSONObject.optionalString(key:String)=if(has(key))exactString(key) else ""
internal fun JSONObject.optionalInt(key:String)=if(has(key))exactInt(key) else 0
internal fun JSONObject.optionalArray(key:String)=if(has(key))getJSONArray(key) else null
internal fun JSONObject.optionalObject(key:String)=if(has(key))getJSONObject(key) else null
