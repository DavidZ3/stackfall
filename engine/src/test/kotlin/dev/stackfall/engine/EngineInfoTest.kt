package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class EngineInfoTest {
    @Test
    fun versionIsSet() {
        assertEquals("0.1.0", EngineInfo.VERSION)
    }
}
