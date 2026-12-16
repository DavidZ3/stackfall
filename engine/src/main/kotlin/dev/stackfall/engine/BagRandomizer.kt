package dev.stackfall.engine

/**
 * 7-bag randomizer: each bag contains every [PieceType] exactly once, shuffled with [Rng].
 *
 * @param seed seed for the underlying [Rng]; the same seed yields the same piece order.
 */
class BagRandomizer(seed: Long) {
    private val rng = Rng(seed)
    private val bag = ArrayDeque<PieceType>()

    /** The pieces left in the current bag, in the order they will be returned. */
    internal val remaining: List<PieceType>
        get() = bag.toList()

    /** The internal state of the underlying [Rng]. [restore] continues the same sequence from it. */
    internal val rngState: Long
        get() = rng.state

    /** Returns the next piece, refilling the bag with a freshly shuffled set of seven when empty. */
    fun next(): PieceType {
        if (bag.isEmpty()) refill()
        return bag.removeFirst()
    }

    private fun refill() {
        val list = PieceType.entries.toMutableList()
        for (i in 6 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
        bag.addAll(list)
    }

    internal companion object {
        /**
         * Rebuilds a randomizer whose [rngState] and [remaining] match a saved one, so it returns the
         * same pieces the saved one would have returned.
         */
        fun restore(rngState: Long, remaining: List<PieceType>): BagRandomizer {
            require(remaining.size <= PieceType.entries.size && remaining.toSet().size == remaining.size) {
                "remaining must hold at most seven pieces with no duplicates, was $remaining"
            }
            val randomizer = BagRandomizer(rngState)
            randomizer.bag.addAll(remaining)
            return randomizer
        }
    }
}
