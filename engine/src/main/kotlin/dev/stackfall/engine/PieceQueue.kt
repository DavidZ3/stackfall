package dev.stackfall.engine

/**
 * Upcoming pieces, soonest first. The preview is always kept at [previewSize] entries.
 *
 * @param randomizer source of pieces, consumed as the queue fills.
 * @param previewSize number of pieces visible in the preview.
 */
class PieceQueue(private val randomizer: BagRandomizer, val previewSize: Int = 5) {
    private val queue = ArrayDeque<PieceType>()

    init {
        repeat(previewSize) { queue.addLast(randomizer.next()) }
    }

    /** Read-only copy of the next [previewSize] pieces, soonest first. */
    val preview: List<PieceType>
        get() = queue.toList()

    /** Removes and returns the soonest piece, then pulls one more so the preview stays full. */
    fun take(): PieceType {
        val piece = queue.removeFirst()
        queue.addLast(randomizer.next())
        return piece
    }
}
