// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Bound actual bytes read, including files which grow while being read. */
internal fun readBounded(input:InputStream,maxBytes:Int):ByteArray{
    require(maxBytes>=0)
    val output=ByteArrayOutputStream(minOf(maxBytes,8192))
    val buffer=ByteArray(8192)
    while(true){
        val count=input.read(buffer)
        if(count<0)break
        if(count==0||count>maxBytes-output.size())throw IOException("Input exceeds limit or cannot advance")
        output.write(buffer,0,count)
    }
    return output.toByteArray()
}
internal const val MAX_PRIVATE_RECORD_BYTES=1024*1024
