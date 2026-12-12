// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

/** A system document picker can return before a recreated activity finishes loading.
 * Keep only the expected result and consume it exactly once, after storage is ready.
 * The activity persists these two fields across configuration/process recreation. */
internal class DocumentPickerState(request:Int=0,uri:String?=null){
    data class Selection(val request:Int,val uri:String)
    var request=request.takeIf{it==EXPORT||it==IMPORT}?:0
        private set
    var uri=uri?.takeIf{this.request!=0&&it.isNotBlank()}
        private set
    val busy get()=request!=0
    fun begin(code:Int){
        require(code==EXPORT||code==IMPORT)
        check(!busy)
        request=code
    }
    /** Null is cancellation. Unsolicited or duplicate callbacks are ignored. */
    fun receive(code:Int,selected:String?):Boolean{
        if(!busy||code!=request||uri!=null)return false
        if(selected.isNullOrBlank())clear() else uri=selected
        return true
    }
    fun takeIfReady(ready:Boolean):Selection?{
        val selected=uri?:return null
        if(!ready)return null
        return Selection(request,selected).also{clear()}
    }
    fun clear(){request=0;uri=null}
    companion object{
        const val EXPORT=801
        const val IMPORT=802
    }
}
