// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AvatarTest {
    @Test fun avatarsSurviveRollAndSaveRoundTrip(){
        val avatar=listOf(PlayerAvatar.CAT,PlayerAvatar.ROBOT,PlayerAvatar.OWL,PlayerAvatar.STAR)
        val session=LudoSession(LudoSession.Snapshot(LudoEngine.newGame(4,2),avatars=avatar))
        session.commitRoll(6);session.move(0)
        assertEquals(avatar,session.snapshot.avatars)
        val record=MatchTransaction.Record(session.snapshot,LifetimeStats())
        assertEquals(record,MatchStore.decode(MatchStore.encode(record)))
    }
    @Test fun versionFourUsesDefaultColourAvatars(){
        val snap=LudoSession.Snapshot(LudoEngine.newGame(2,2,colour=LudoEngine.Colour.GREEN))
        val raw=JSONObject(LudoSave.encode(snap)).apply{put("version",4);remove("avatars")}
        val migrated=checkNotNull(LudoSave.decode(raw.toString()))
        assertEquals(listOf(PlayerAvatar.AUTO,PlayerAvatar.AUTO),migrated.avatars)
        assertEquals("players/green_avatar.svg",migrated.avatars[0].asset(migrated.state.colours[0]))
        assertEquals("players/blue_avatar.svg",migrated.avatars[1].asset(migrated.state.colours[1]))
    }
    @Test fun invalidAvatarDataRejected(){
        val snap=LudoSession.Snapshot(LudoEngine.newGame(2,2))
        val raw=JSONObject(LudoSave.encode(snap))
        assertNull(LudoSave.decode(raw.put("avatars",JSONArray(listOf("CAT"))).toString()))
        assertNull(LudoSave.decode(raw.put("avatars",JSONArray(listOf("CAT","../unknown"))).toString()))
    }
    @Test fun presetPathsAreStableAndUnique(){
        val avatars=PlayerAvatar.entries.filter{it!=PlayerAvatar.AUTO}
        val paths=avatars.map{it.asset(LudoEngine.Colour.RED)}
        assertEquals(12,paths.size)
        assertEquals(paths.size,paths.distinct().size)
        assertTrue(paths.all{it.startsWith("players/avatars/")&&it.endsWith(".svg")})
    }
}
