package dev.stackfall.engine

/**
 * 7-bag randomizer: each bag contains every [PieceType] exactly once, shuffled with [Rng].
 *
 * @param seed seed for the underlying [Rng]; the same seed yields the same piece order.
 */
class BagRandomizer(seed: Long) {
    private val rng = Rng(seed)
    private val bag = ArrayDeque<PieceType>()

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
}
