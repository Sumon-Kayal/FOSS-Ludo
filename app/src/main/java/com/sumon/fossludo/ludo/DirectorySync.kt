// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import android.system.Os
import android.system.OsConstants
import android.system.ErrnoException

/** Persist the directory entry after a same-filesystem rename. */
internal object DirectorySync {
    fun sync(directory:File){
        if(System.getProperty("java.vm.name")=="Dalvik"){
            try{
                if(!directory.isDirectory)throw IOException("Save parent is not a directory")
                val fd=Os.open(directory.path,OsConstants.O_RDONLY,0)
                try{Os.fsync(fd)}finally{Os.close(fd)}
            }catch(e:ErrnoException){throw IOException("Could not sync save directory",e)}
        }else syncJvm(directory)
    }
    // Only reached by host JVM tests, never Android (including API 24/25).
    @android.annotation.SuppressLint("NewApi")
    private fun syncJvm(directory:File){
        FileChannel.open(directory.toPath(),StandardOpenOption.READ).use{it.force(true)}
    }
}
