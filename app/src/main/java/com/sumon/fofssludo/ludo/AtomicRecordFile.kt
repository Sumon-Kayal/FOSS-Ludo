// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.logging.Level
import java.util.logging.Logger

/** Same-directory staged replacement on Android's Linux filesystem.
 * Never writes the base directly, including the very first save.
 * A legacy AtomicFile backup is authoritative until recovered.
 * A stale staging file is never read as a committed match.
 * Access is serialized by the caller on the activity's main thread.
 */
internal class AtomicRecordFile(private val base:File){
    private val backup=File(base.path+".bak")
    private val staging=File(base.path+".pending")
    private val log=Logger.getLogger(AtomicRecordFile::class.java.name)
    private fun recoverLegacy(){
        if(backup.exists()&&!backup.renameTo(base))
            throw IOException("Could not restore legacy save backup")
    }
    fun read():ByteArray?{
        recoverLegacy()
        if(!base.exists())return null
        return base.readBytes()
    }
    fun write(bytes:ByteArray):Boolean{
        return try{
            recoverLegacy()
            FileOutputStream(staging).use{out->out.write(bytes);out.fd.sync()}
            // renameTo on Android uses same-filesystem rename; old base survives a failed rename.
            if(!staging.renameTo(base))throw IOException("Could not replace save")
            base.readBytes().contentEquals(bytes)
        }catch(e:IOException){
            log.log(Level.WARNING,"Match save failed",e)
            false
        }finally{
            if(staging.exists()&&!staging.delete())log.warning("Could not remove staging file")
        }
    }
}
