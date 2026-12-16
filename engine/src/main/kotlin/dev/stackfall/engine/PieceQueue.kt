package dev.stackfall.engine

/**
 * Upcoming pieces, soonest first. The preview is always kept at [previewSize] entries.
 *
 * @param randomizer source of pieces, consumed as the queue fills.
 * @param previewSize number of pieces visible in the preview.
 */
class PieceQueue private constructor(
    private val randomizer: BagRandomizer,
    val previewSize: Int,
    restoredPreview: List<PieceType>?,
) {
    private val queue = ArrayDeque<PieceType>()

    constructor(randomizer: BagRandomizer, previewSize: Int = 5) : this(randomizer, previewSize, null)

    init {
        require(previewSize > 0) { "previewSize must be positive, was $previewSize" }
        if (restoredPreview == null) {
            repeat(previewSize) { queue.addLast(randomizer.next()) }
        } else {
            queue.addAll(restoredPreview)
        }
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

    internal companion object {
        /**
         * Rebuilds a queue showing exactly [preview], without pulling anything from [randomizer].
         * The preview size is the size of [preview].
         */
        fun restore(randomizer: BagRandomizer, preview: List<PieceType>): PieceQueue {
            require(preview.isNotEmpty()) { "restored preview must not be empty" }
            return PieceQueue(randomizer, preview.size, preview)
        }
    }
}
