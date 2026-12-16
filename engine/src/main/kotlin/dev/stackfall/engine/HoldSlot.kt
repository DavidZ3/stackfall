package dev.stackfall.engine

/**
 * Result of a successful hold.
 *
 * @property previouslyHeld the piece that was in the hold slot before the swap, or null if the slot was empty.
 */
data class HoldOutcome(val previouslyHeld: PieceType?)

/**
 * Remembers the held piece type and whether the player may hold again. Spawning the piece is the game's job.
 * At most one hold is allowed between locks, so [hold] is unavailable until [onPieceLocked] is called.
 */
class HoldSlot {
    /** The piece type currently in the slot, or null if empty. */
    var held: PieceType? = null
        private set

    /** True when a hold is allowed, which is the case again after each lock. */
    var available: Boolean = true
        private set

    /**
     * Stores [current] in the slot and returns the previously held piece. Returns null and changes nothing
     * when [available] is false.
     */
    fun hold(current: PieceType): HoldOutcome? {
        if (!available) return null
        val outcome = HoldOutcome(held)
        held = current
        available = false
        return outcome
    }

    /** Makes holding available again. Call when a piece locks. */
    fun onPieceLocked() {
        available = true
    }

    /** Restores the slot to a saved [held] piece and [available] flag. Used by [Game.restore]. */
    internal fun restore(held: PieceType?, available: Boolean) {
        this.held = held
        this.available = available
    }
}
