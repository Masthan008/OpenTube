package io.github.aedev.flow.ui.theme

import java.time.Clock
import java.time.LocalDate

/**
 * Temporary Dec 18th launch event configuration for the Doomsday theme and opening animation.
 * Active through [END_DATE] inclusive (Dec 23, 2026); on Dec 24 onward defaults and UI revert
 * automatically to the classic [ThemeMode.DARK] (OpenTube Default Blue) theme.
 */
object DoomsdayEvent {
    val END_DATE: LocalDate = LocalDate.of(2026, 12, 23)

    fun isActive(today: LocalDate = LocalDate.now()): Boolean = !today.isAfter(END_DATE)

    fun isActive(clock: Clock): Boolean = isActive(LocalDate.now(clock))

    fun defaultSlotThemeMode(today: LocalDate = LocalDate.now()): ThemeMode = if (isActive(today)) ThemeMode.DOOMSDAY else ThemeMode.DARK
}
