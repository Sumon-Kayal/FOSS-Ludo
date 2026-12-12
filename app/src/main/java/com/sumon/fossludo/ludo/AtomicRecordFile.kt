// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.logging.Level
import java.util.logging.Logger

/** Same-directory staged replacement on Android's Linux filesystem.
 * Never writes the base directly, including the very first save.
 * A legacy AtomicFile backup is authoritative until recovered.
 * A stale staging file is never read as a committed match.
 * Access is serialized by the process-wide disk worker.
 */
internal class AtomicRecordFile(private val base:File,private val syncParent:(File)->Unit=DirectorySync::sync){
    private val parent=checkNotNull(base.absoluteFile.parentFile)
    private val backup=File(base.path+".bak")
    private val staging=File(base.path+".pending")
    private val log=Logger.getLogger(AtomicRecordFile::class.java.name)
    private fun recoverLegacy(){
        if(backup.exists()){
            if(!backup.renameTo(base))throw IOException("Could not restore legacy save backup")
            syncParent(parent)
        }
    }
    fun read():ByteArray?{
        recoverLegacy()
        if(!base.exists())return null
        return base.inputStream().use{readBounded(it,MAX_PRIVATE_RECORD_BYTES)}
    }
    fun write(bytes:ByteArray):Boolean{
        return try{
            if(bytes.size>MAX_PRIVATE_RECORD_BYTES)throw IOException("Save exceeds size limit")
            recoverLegacy()
            FileOutputStream(staging).use{out->out.write(bytes);out.fd.sync()}
            // Verify before the commit point: a failure must leave the old base intact.
            if(!staging.inputStream().use{readBounded(it,bytes.size)}.contentEquals(bytes))throw IOException("Staged save verification failed")
            // renameTo on Android uses same-filesystem rename; old base survives a failed rename.
            if(!staging.renameTo(base))throw IOException("Could not replace save")
            // A rename alone is not durable across power loss. If the sync fails,
            // the new bytes may already be visible, but do not acknowledge the write.
            // The caller retains the same pending record and can safely retry.
            syncParent(parent)
            true
        }catch(e:IOException){
            log.log(Level.WARNING,"Match save failed",e)
            false
        }finally{
            if(staging.exists()&&!staging.delete())log.warning("Could not remove staging file")
        }
    }
}
