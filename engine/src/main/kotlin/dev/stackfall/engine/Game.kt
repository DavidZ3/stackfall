package dev.stackfall.engine

/**
 * One game of Stackfall: the lifecycle, 1 ms simulation, gravity, locking, line clears and
 * spawning. See ENGINE.md section 14.
 *
 * @param initialBoard the starting well; exists so tests can set up a board.
 */
class Game(val config: GameConfig, initialBoard: Board = Board.empty()) {

    private var gameStatus = GameStatus.READY
    private var board = initialBoard
    private var active: ActivePiece? = null
    private val queue = PieceQueue(BagRandomizer(config.seed), config.previewSize)
    private val holdSlot = HoldSlot()
    private val scoring = Scoring(config.startLevel)
    private val lockDelay = LockDelay(config.lockDelayMs, config.maxLockResets)
    private val autoShift = AutoShift(config.dasMs, config.arrMs)
    private var softDropHeld = false
    private var gravityAccumulator = 0.0
    private var lowestY = 0
    private var elapsedMs = 0L
    private val events = mutableListOf<GameEvent>()

    /** Current lifecycle state. */
    val status: GameStatus
        get() = gameStatus

    /** A fresh snapshot of the current state. */
    fun snapshot(): GameSnapshot {
        val piece = active
        return GameSnapshot(
            status = gameStatus,
            board = board,
            active = piece,
            ghost = piece?.let { board.ghostOf(it) },
            hold = holdSlot.held,
            holdAvailable = holdSlot.available,
            next = queue.preview,
            score = scoring.score,
            level = scoring.level,
            lines = scoring.lines,
            combo = scoring.combo,
            backToBack = scoring.backToBackActive,
            elapsedMs = elapsedMs,
        )
    }

    /**
     * Moves from READY to PLAYING and spawns the first piece.
     *
     * @throws IllegalStateException if the game is not READY.
     */
    fun start(): TickResult {
        check(gameStatus == GameStatus.READY) { "start() requires READY, was $gameStatus" }
        events.clear()
        gameStatus = GameStatus.PLAYING
        spawnNext(queue.take())
        return TickResult(snapshot(), events.toList())
    }

    /** Moves from PLAYING to PAUSED. Does nothing in other states. */
    fun pause() {
        if (gameStatus == GameStatus.PLAYING) gameStatus = GameStatus.PAUSED
    }

    /** Moves from PAUSED to PLAYING. Does nothing in other states. */
    fun resume() {
        if (gameStatus == GameStatus.PAUSED) gameStatus = GameStatus.PLAYING
    }

    /**
     * Advances the game by [dtMs] milliseconds, simulated in 1 ms steps.
     *
     * Input handling is not implemented yet; [inputs] are accepted and ignored.
     *
     * @throws IllegalArgumentException if [dtMs] is negative.
     */
    fun tick(dtMs: Long, inputs: List<Input> = emptyList()): TickResult {
        require(dtMs >= 0) { "dtMs must be >= 0, was $dtMs" }
        events.clear()
        if (gameStatus != GameStatus.PLAYING) return TickResult(snapshot(), emptyList())
        // inputs are handled in #54
        for (ms in 0L until dtMs) {
            if (gameStatus != GameStatus.PLAYING) break
            step()
        }
        return TickResult(snapshot(), events.toList())
    }

    /** One 1 ms simulation step (ENGINE.md 14.2). */
    private fun step() {
        autoShift.step()?.let { applyShift(it) }
        applyGravity()
        if (lockDelay.step(board.isGrounded(piece()), 1)) lockActive()
        elapsedMs += 1
    }

    private fun applyGravity() {
        val interval = Gravity.msPerRow(scoring.level) / (if (softDropHeld) config.softDropFactor else 1)
        gravityAccumulator += 1.0
        while (gravityAccumulator >= interval) {
            val piece = piece()
            if (board.isGrounded(piece)) {
                gravityAccumulator = 0.0
                break
            }
            val moved = piece.moved(0, -1)
            active = moved
            gravityAccumulator -= interval
            if (softDropHeld) scoring.onSoftDropRow()
            if (moved.y < lowestY) {
                lowestY = moved.y
                lockDelay.onReachedNewLowestRow()
            }
        }
    }

    /** Moves the active piece one column if the target cells are free (ENGINE.md 14.3). */
    private fun tryMove(dx: Int): Boolean {
        val piece = piece()
        val wasGrounded = board.isGrounded(piece)
        val moved = piece.moved(dx, 0)
        if (!board.canPlace(moved)) return false
        active = moved
        lockDelay.onSuccessfulMoveOrRotate(wasGrounded)
        events += GameEvent.Moved
        return true
    }

    /** Applies one auto-shift request, sliding all the way to the wall when [Shift.toWall] is set. */
    private fun applyShift(shift: Shift) {
        val dx = if (shift.direction == Direction.LEFT) -1 else 1
        if (!shift.toWall) {
            tryMove(dx)
            return
        }
        val wasGrounded = board.isGrounded(piece())
        var current = piece()
        var moved = false
        while (board.canPlace(current.moved(dx, 0))) {
            current = current.moved(dx, 0)
            moved = true
        }
        if (!moved) return
        active = current
        lockDelay.onSuccessfulMoveOrRotate(wasGrounded)
        events += GameEvent.Moved
    }

    /** Locks the active piece, clears full rows, scores, and spawns the next piece (ENGINE.md 14.4). */
    private fun lockActive() {
        val piece = piece()
        board = board.lock(piece)
        events += GameEvent.PieceLocked(piece.type, piece.cells())
        if (Spawner.isLockOut(piece.cells())) {
            gameOver(GameOverReason.LOCK_OUT)
            return
        }
        val rows = board.fullRows()
        if (rows.isNotEmpty()) board = board.clearRows(rows)
        val lockScore = scoring.onLock(rows.size)
        if (rows.isNotEmpty()) {
            events += GameEvent.LinesCleared(rows, lockScore.points, lockScore.combo, lockScore.backToBack)
        }
        if (lockScore.levelUp) events += GameEvent.LevelUp(scoring.level)
        holdSlot.onPieceLocked()
        spawnNext(queue.take())
    }

    /** Spawns [type] at its spawn position, or ends the game if it does not fit (ENGINE.md 14.4). */
    private fun spawnNext(type: PieceType) {
        val piece = Spawner.spawn(type)
        if (!board.canPlace(piece)) {
            active = null
            gameOver(GameOverReason.BLOCK_OUT)
            return
        }
        active = piece
        lowestY = piece.y
        gravityAccumulator = 0.0
        lockDelay.onNewPiece()
        events += GameEvent.Spawned(type)
    }

    private fun gameOver(reason: GameOverReason) {
        gameStatus = GameStatus.GAME_OVER
        active = null
        events += GameEvent.GameOver(reason)
    }

    /** The active piece. Only called while PLAYING, when a piece is always in play. */
    private fun piece(): ActivePiece = checkNotNull(active) { "no active piece" }
}
