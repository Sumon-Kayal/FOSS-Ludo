// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import java.util.Locale

/** Stable stored identifiers; no external URI or arbitrary path is accepted. */
enum class PlayerAvatar {
    AUTO, STAR, ROBOT, CAT, FOX, OWL, PANDA, CROWN, ROCKET, LEAF, MOON, DICE, SHIELD;
    fun asset(colour:LudoEngine.Colour):String =
        if(this==AUTO)"players/"+colour.name.lowercase(Locale.ROOT)+"_avatar.svg"
        else "players/avatars/"+name.lowercase(Locale.ROOT)+".svg"
}
