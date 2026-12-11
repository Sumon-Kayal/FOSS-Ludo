// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sumon.fossludo.MainActivity
import com.sumon.fossludo.ludo.LudoEngine as E
import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidBackupTest {
    @Test fun actualAndroidJsonAndAtomicStorageRoundTrip(){
        val active=LudoSession(LudoSession.Snapshot(E.newGame(2,2))).apply{commitRoll(6)}
        val saved=List(7){LudoSession.Snapshot(E.newGame(2,4))}
        val record=MatchTransaction.Record(active.snapshot,LifetimeStats(),saved)
        val bytes=ProgressBackup.encode(record)
        ProgressBackup.verifyExport(bytes.inputStream(),bytes)
        val restored=ProgressBackup.read(bytes.inputStream())
        assertEquals(record,restored)
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val dir=File(context.cacheDir,"backup-test-"+java.util.UUID.randomUUID())
        assertTrue(dir.mkdirs())
        try{
            val store=MatchStore(File(dir,"record.json"))
            assertNull(store.read())
            assertTrue(store.write(restored))
            assertEquals(record,store.read())
            val candidate=record.copy(saved=emptyList())
            assertTrue(store.write(candidate))
            assertEquals(candidate,store.read())
        }finally{dir.deleteRecursively()}
    }
    @Test fun AndroidRuntimeRejectsCoercionAndExcessiveNesting(){
        val record=MatchTransaction.Record(LudoSession.Snapshot(E.newGame(2,2)),LifetimeStats())
        val raw=ProgressBackup.encode(record).toString(Charsets.UTF_8)
        for(value in listOf<Any>(4294967302L,1.9,"6",true)){
            val j=JSONObject(raw)
            j.getJSONObject("record").getJSONObject("match").put("pending",value)
            assertTrue(runCatching{ProgressBackup.read(j.toString().byteInputStream())}.isFailure)
        }
        val nested=raw.dropLast(1)+",\"extra\":"+"[".repeat(10000)+"0"+"]".repeat(10000)+"}"
        assertTrue(runCatching{ProgressBackup.read(nested.byteInputStream())}.isFailure)
    }
    @Test fun activityCanRecreateDuringStartup(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.recreate()
            scenario.onActivity{assertFalse(it.isFinishing)}
        }
    }
}
