package dev.stackfall.nav

import kotlin.test.Test
import kotlin.test.assertEquals

/** Route strings are part of the spec (APP.md section 11); saved navigation state depends on them. */
class RoutesTest {
    @Test
    fun routeStringsMatchTheSpec() {
        assertEquals("menu", Routes.MENU)
        assertEquals("game", Routes.GAME)
        assertEquals("game/continue", Routes.GAME_CONTINUE)
        assertEquals("scores", Routes.SCORES)
        assertEquals("settings", Routes.SETTINGS)
    }
}
