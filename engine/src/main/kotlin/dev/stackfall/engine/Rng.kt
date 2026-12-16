package dev.stackfall.engine

/**
 * Deterministic SplitMix64 pseudo-random generator. Same seed gives the same sequence on every device.
 *
 * @property state the internal counter, exposed read-only so it can be saved and restored.
 */
class Rng(seed: Long) {
    var state: Long = seed
        private set

    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    /** Uniform-ish int in [0, bound). bound must be > 0. */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        return ((nextLong() ushr 1) % bound).toInt()
    }

    companion object {
        private val GOLDEN_GAMMA = 0x9E3779B97F4A7C15uL.toLong()
        private val MIX_1 = 0xBF58476D1CE4E5B9uL.toLong()
        private val MIX_2 = 0x94D049BB133111EBuL.toLong()
    }
}
