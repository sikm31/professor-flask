package com.professorflask.client.render

import androidx.compose.ui.graphics.Color

/** Palette from the spec; index = [PillColor.ordinal]. */
object BoardColors {
    val Red = Color(0xFFE8463A)
    val Yellow = Color(0xFFF5C542)
    val Blue = Color(0xFF3A7BE8)

    val fill: Array<Color> = arrayOf(Red, Yellow, Blue)
    val border: Array<Color> = arrayOf(Color(0xFF8E221A), Color(0xFF8F6E0B), Color(0xFF173E8C))

    val background = Color(0xFF14202B)
    val flash = Color(0xFFFFFFFF)
    val marker = Color(0xE6FFFFFF)
}
