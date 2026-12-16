package dev.stackfall.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class RotationTest {
    @Test
    fun cwCyclesThroughAllRotations() {
        assertEquals(Rotation.RIGHT, Rotation.SPAWN.cw())
        assertEquals(Rotation.REVERSE, Rotation.RIGHT.cw())
        assertEquals(Rotation.LEFT, Rotation.REVERSE.cw())
        assertEquals(Rotation.SPAWN, Rotation.LEFT.cw())
    }

    @Test
    fun ccwCyclesThroughAllRotationsInReverse() {
        assertEquals(Rotation.LEFT, Rotation.SPAWN.ccw())
        assertEquals(Rotation.SPAWN, Rotation.RIGHT.ccw())
        assertEquals(Rotation.RIGHT, Rotation.REVERSE.ccw())
        assertEquals(Rotation.REVERSE, Rotation.LEFT.ccw())
    }

    @Test
    fun ccwUndoesCw() {
        for (r in Rotation.entries) {
            assertEquals(r, r.cw().ccw())
        }
    }
}
