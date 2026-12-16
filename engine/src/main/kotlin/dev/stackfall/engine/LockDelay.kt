package dev.stackfall.engine

/**
 * Decides when a resting piece locks. A grounded piece locks once [timerMs] reaches [delayMs].
 * Successful moves or rotations while grounded restart the timer, up to [maxResets] times per piece.
 */
class LockDelay(val delayMs: Int = 500, val maxResets: Int = 15) {
    /** Milliseconds the piece has been continuously grounded since the last reset. */
    var timerMs: Int = 0
        private set

    /** Number of move-resets used for the current piece. */
    var resets: Int = 0
        private set

    /** Clears the timer and reset count for a newly spawned piece. */
    fun onNewPiece() {
        timerMs = 0
        resets = 0
    }

    /** Clears the timer and reset count when the piece reaches a new lowest row. */
    fun onReachedNewLowestRow() {
        timerMs = 0
        resets = 0
    }

    /**
     * Restarts the timer after a successful move or rotation, if the piece was grounded
     * before the move and the reset cap has not been reached.
     */
    fun onSuccessfulMoveOrRotate(wasGrounded: Boolean) {
        if (wasGrounded && resets < maxResets) {
            timerMs = 0
            resets++
        }
    }

    /**
     * Advances the lock timer by [dtMs] while grounded. Returns true when the piece should lock now.
     * Not grounded resets the timer to zero and returns false.
     */
    fun step(grounded: Boolean, dtMs: Int = 1): Boolean {
        if (!grounded) {
            timerMs = 0
            return false
        }
        timerMs += dtMs
        return timerMs >= delayMs
    }

    /** Restores the saved timer and reset count. Used by [Game.restore]. */
    internal fun restore(timerMs: Int, resets: Int) {
        this.timerMs = timerMs
        this.resets = resets
    }
}
