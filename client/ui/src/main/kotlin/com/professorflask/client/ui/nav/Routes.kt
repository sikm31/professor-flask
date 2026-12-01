package com.professorflask.client.ui.nav

import com.professorflask.engine.LevelTable
import com.professorflask.engine.Speed

/** Navigation routes and their argument encoding (pure, unit-tested). */
object Routes {
    const val MENU = "menu"
    const val CAMPAIGN = "campaign"
    const val FREE_PLAY = "free_play"
    const val SETTINGS = "settings"

    const val ARG_LEVEL = "level"
    const val ARG_SPEED = "speed"

    const val GAME_CAMPAIGN = "game/campaign/{$ARG_LEVEL}"
    const val GAME_FREE = "game/free/{$ARG_LEVEL}/{$ARG_SPEED}"

    fun campaignGame(level: Int): String = "game/campaign/$level"

    fun freeGame(level: Int, speed: Speed): String = "game/free/$level/${speed.name}"

    /** Level argument clamped to the valid range, so a corrupt route can never crash the engine. */
    fun parseLevel(raw: Int?): Int = (raw ?: LevelTable.MIN_LEVEL).coerceIn(LevelTable.MIN_LEVEL, LevelTable.MAX_LEVEL)

    fun parseSpeed(raw: String?): Speed = Speed.entries.firstOrNull { it.name == raw } ?: Speed.LOW
}
