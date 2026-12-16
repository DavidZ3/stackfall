package dev.stackfall.game

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for the board-to-screen mapping used by [Playfield]. See APP.md section 4. */
class PlayfieldGeometryTest {

    @Test
    fun bottomLeftCellSitsAtTheBottomOfTheWell() {
        assertEquals(Offset(0f, 190f), cellOrigin(0, 0, 10f))
    }

    @Test
    fun topRightVisibleCellSitsAtTheTopOfTheWell() {
        assertEquals(Offset(90f, 0f), cellOrigin(9, 19, 10f))
    }

    @Test
    fun originScalesWithCellSize() {
        assertEquals(Offset(128f, 288f), cellOrigin(4, 10, 32f))
    }
}
