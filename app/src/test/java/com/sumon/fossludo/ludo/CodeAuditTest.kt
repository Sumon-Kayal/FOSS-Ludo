// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ludo

import com.sumon.fossludo.ui.DocumentPickerState
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class CodeAuditTest{
    @get:Rule val folder=TemporaryFolder()
    @Test fun pickerQueuesUntilLoadAndSurvivesRecreation(){
        val state=DocumentPickerState()
        state.begin(DocumentPickerState.EXPORT)
        assertFalse(state.receive(DocumentPickerState.IMPORT,"content://provider/other"))
        assertTrue(state.receive(DocumentPickerState.EXPORT,"content://provider/backup"))
        assertFalse(state.receive(DocumentPickerState.EXPORT,"content://provider/duplicate"))
        assertNull(state.takeIfReady(false))
        val restored=DocumentPickerState(state.request,state.uri)
        assertEquals(DocumentPickerState.Selection(DocumentPickerState.EXPORT,"content://provider/backup"),restored.takeIfReady(true))
        assertFalse(restored.busy)
        assertNull(restored.takeIfReady(true))
    }
    @Test fun pickerCancellationAndUnexpectedResultsDoNotImport(){
        val state=DocumentPickerState()
        assertFalse(state.receive(DocumentPickerState.IMPORT,"content://provider/unrequested"))
        state.begin(DocumentPickerState.IMPORT)
        assertTrue(state.receive(DocumentPickerState.IMPORT,null))
        assertFalse(state.busy)
        assertNull(state.takeIfReady(true))
        assertFalse(state.receive(DocumentPickerState.IMPORT,"content://provider/late"))
    }
    @Test fun privateRecordLimitPreservesCommittedData(){
        val file=File(folder.root,"record.json")
        val store=AtomicRecordFile(file)
        assertTrue(store.write("old".toByteArray()))
        assertFalse(store.write(ByteArray(MAX_PRIVATE_RECORD_BYTES+1)))
        assertArrayEquals("old".toByteArray(),store.read())
        file.writeBytes(ByteArray(MAX_PRIVATE_RECORD_BYTES+1))
        assertTrue(runCatching{store.read()}.exceptionOrNull() is IOException)
    }
    @Test fun directorySyncFailureDoesNotAcknowledgeAndCanRetry(){
        val file=File(folder.root,"durable.json")
        var calls=0
        var fail=false
        val store=AtomicRecordFile(file){dir->
            assertEquals(file.parentFile,dir)
            calls++
            if(fail)throw IOException("Injected sync failure")
            DirectorySync.sync(dir)
        }
        assertTrue(store.write("old".toByteArray()))
        assertEquals(1,calls)
        fail=true
        assertFalse(store.write("new".toByteArray()))
        assertEquals(2,calls)
        // Rename already happened; retry the same bytes instead of rolling back.
        assertArrayEquals("new".toByteArray(),store.read())
        fail=false
        assertTrue(store.write("new".toByteArray()))
        assertEquals(3,calls)
    }
    @Test fun strictJsonBoundsAllValuesIncludingIgnoredFields(){
        fun raw(n:Int)="{\"ignored\":["+List(n){"0"}.joinToString(",")+"]}"
        assertEquals(StrictJson.MAX_VALUES-2,StrictJson.objectFrom(raw(StrictJson.MAX_VALUES-2)).getJSONArray("ignored").length())
        assertTrue(runCatching{StrictJson.objectFrom(raw(StrictJson.MAX_VALUES-1))}.exceptionOrNull() is IllegalArgumentException)
    }
    @Test fun boundedReadAcceptsExactLimitAndRejectsOverflow(){
        assertArrayEquals(byteArrayOf(1,2,3),readBounded(byteArrayOf(1,2,3).inputStream(),3))
        assertArrayEquals(byteArrayOf(),readBounded(byteArrayOf().inputStream(),0))
        assertTrue(runCatching{readBounded(byteArrayOf(1,2,3,4).inputStream(),3)}.exceptionOrNull() is IOException)
    }
}
