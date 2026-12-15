package io.github.aedev.flow.ui.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class DoomsdayEventTest {
    @Test
    fun `doomsday event stays active through Dec 23 and automatically reverts on Dec 24`() {
        assertThat(DoomsdayEvent.isActive(LocalDate.of(2026, 12, 18))).isTrue()
        assertThat(DoomsdayEvent.isActive(LocalDate.of(2026, 12, 23))).isTrue()
        assertThat(DoomsdayEvent.defaultSlotThemeMode(LocalDate.of(2026, 12, 23))).isEqualTo(ThemeMode.DOOMSDAY)

        assertThat(DoomsdayEvent.isActive(LocalDate.of(2026, 12, 24))).isFalse()
        assertThat(DoomsdayEvent.defaultSlotThemeMode(LocalDate.of(2026, 12, 24))).isEqualTo(ThemeMode.DARK)
    }
}
