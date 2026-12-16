package dev.stackfall.engine

private val ALL_INPUTS = listOf(
    Input.MoveLeftPressed, Input.MoveLeftReleased, Input.MoveRightPressed, Input.MoveRightReleased,
    Input.SoftDropPressed, Input.SoftDropReleased, Input.RotateCw, Input.RotateCcw, Input.HardDrop, Input.Hold,
)

/** Deterministic pseudo-random (dt, inputs) script for replay-style tests. */
fun scriptedInputs(seed: Long, count: Int): List<Pair<Long, List<Input>>> {
    val rng = Rng(seed)
    return List(count) {
        val dt = 1L + rng.nextInt(40)
        val k = rng.nextInt(40)
        dt to (if (k < ALL_INPUTS.size) listOf(ALL_INPUTS[k]) else emptyList())
    }
}
