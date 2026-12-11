package com.sumon.fofssludo.ludo

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import com.sumon.fofssludo.ludo.LudoEngine as E

class ReviewRegressionTest {
    @get:Rule val folder=TemporaryFolder()
    @Test fun interruptedFirstSaveIsNotCommitted(){
        val base=File(folder.root,"match.json")
        val store=AtomicRecordFile(base)
        File(base.path+".pending").writeText("{partial")
        assertNull(store.read())
        assertTrue(store.write("complete".toByteArray()))
        assertEquals("complete",store.read()!!.decodeToString())
    }
    @Test fun interruptedReplacementRetainsPreviousRecord(){
        val base=File(folder.root,"match.json")
        val store=AtomicRecordFile(base)
        assertTrue(store.write("old".toByteArray()))
        File(base.path+".pending").writeText("partial")
        assertEquals("old",store.read()!!.decodeToString())
        assertTrue(store.write("new".toByteArray()))
        assertEquals("new",store.read()!!.decodeToString())
    }
    @Test fun legacyBackupIsRecovered(){
        val base=File(folder.root,"match.json")
        base.writeText("partial")
        File(base.path+".bak").writeText("old")
        val store=AtomicRecordFile(base)
        assertEquals("old",store.read()!!.decodeToString())
        assertFalse(File(base.path+".bak").exists())
    }
    @Test fun customWinnerNameIsNotAColourFallback(){
        val st=E.newGame(2,2).copy(positions=listOf(listOf(56,56),listOf(-1,-1)),winner=0)
        val s=LudoSession.Snapshot(st,names=listOf("RED",""))
        val stats=LifetimeStats().record(s)
        val h=stats.history.single()
        assertEquals("RED",h.winner);assertEquals(E.Colour.RED,h.winnerColour)
        assertEquals(stats,MatchStore.decode(MatchStore.encode(MatchTransaction.Record(s,stats))).stats)
        val unnamed=LifetimeStats().record(s.copy(names=listOf("",""))).history.single()
        assertEquals("",unnamed.winner);assertEquals(E.Colour.RED,unnamed.winnerColour)
    }
}
