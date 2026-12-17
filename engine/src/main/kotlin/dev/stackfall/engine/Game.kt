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
    private var randomizer = BagRandomizer(config.seed)
    private var queue = PieceQueue(randomizer, config.previewSize)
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
     * Captures the complete state of a PLAYING or PAUSED game as plain data. Rebuild it with [restore].
     *
     * @throws IllegalStateException if the game is READY or GAME_OVER.
     */
    fun save(): SavedGame {
        check(gameStatus == GameStatus.PLAYING || gameStatus == GameStatus.PAUSED) {
            "save() requires PLAYING or PAUSED, was $gameStatus"
        }
        return SavedGame(
            config = config,
            boardText = board.toText(rows = Board.HEIGHT),
            active = active,
            hold = holdSlot.held,
            holdAvailable = holdSlot.available,
            preview = queue.preview,
            bagRemaining = randomizer.remaining,
            rngState = randomizer.rngState,
            score = scoring.score,
            lines = scoring.lines,
            level = scoring.level,
            combo = scoring.combo,
            backToBack = scoring.backToBackActive,
            elapsedMs = elapsedMs,
            gravityAccumulator = gravityAccumulator,
            lowestY = lowestY,
            lockTimerMs = lockDelay.timerMs,
            lockResets = lockDelay.resets,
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
     * Applies [inputs] in order, then advances the game by [dtMs] milliseconds, simulated in 1 ms
     * steps (ENGINE.md 14.1). Inputs are dropped when the game is not PLAYING.
     *
     * @throws IllegalArgumentException if [dtMs] is negative.
     */
    fun tick(dtMs: Long, inputs: List<Input> = emptyList()): TickResult {
        require(dtMs >= 0) { "dtMs must be >= 0, was $dtMs" }
        events.clear()
        if (gameStatus != GameStatus.PLAYING) return TickResult(snapshot(), emptyList())
        for (input in inputs) {
            if (gameStatus != GameStatus.PLAYING) break
            applyInput(input)
        }
        for (ms in 0L until dtMs) {
            if (gameStatus != GameStatus.PLAYING) break
            step()
        }
        return TickResult(snapshot(), events.toList())
    }

    /** Applies one player input (ENGINE.md 14.3). */
    private fun applyInput(input: Input) {
        when (input) {
            Input.MoveLeftPressed -> applyShift(autoShift.press(Direction.LEFT))
            Input.MoveRightPressed -> applyShift(autoShift.press(Direction.RIGHT))
            Input.MoveLeftReleased -> autoShift.release(Direction.LEFT)
            Input.MoveRightReleased -> autoShift.release(Direction.RIGHT)
            Input.SoftDropPressed -> setSoftDrop(held = true)
            Input.SoftDropReleased -> setSoftDrop(held = false)
            Input.RotateCw -> rotateActive(clockwise = true)
            Input.RotateCcw -> rotateActive(clockwise = false)
            Input.HardDrop -> hardDrop()
            Input.Hold -> hold()
        }
    }

    private fun setSoftDrop(held: Boolean) {
        softDropHeld = held
        gravityAccumulator = 0.0
    }

    /** Rotates the active piece if a wall-kick offset fits (ENGINE.md 9 and 14.3). */
    private fun rotateActive(clockwise: Boolean) {
        val piece = piece()
        val wasGrounded = board.isGrounded(piece)
        val rotated = Rotator.rotate(board, piece, clockwise) ?: return
        active = rotated
        lockDelay.onSuccessfulMoveOrRotate(wasGrounded)
        events += GameEvent.Rotated
        onRowReached(rotated.y)
    }

    /** Drops the active piece to the floor, scores it, and locks it (ENGINE.md 14.3). */
    private fun hardDrop() {
        val piece = piece()
        val distance = board.dropDistance(piece)
        active = piece.moved(0, -distance)
        scoring.onHardDrop(distance)
        events += GameEvent.HardDropped(distance)
        lockActive()
    }

    /** Swaps the active piece with the hold slot if a hold is available (ENGINE.md 13 and 14.3). */
    private fun hold() {
        val current = piece()
        val outcome = holdSlot.hold(current.type) ?: return
        events += GameEvent.Held(current.type)
        spawnNext(outcome.previouslyHeld ?: queue.take())
    }

    /** Records that the active piece reached row [y], resetting lock delay when it is a new low. */
    private fun onRowReached(y: Int) {
        if (y < lowestY) {
            lowestY = y
            lockDelay.onReachedNewLowestRow()
        }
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
            onRowReached(moved.y)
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

    companion object {
        /**
         * Rebuilds a PAUSED game from [saved]. Soft drop and auto-shift start released, so nothing is held.
         * Continuing from here gives the same snapshots and events as the game that was saved.
         *
         * @throws IllegalArgumentException if [saved] is inconsistent (ENGINE.md section 15).
         */
        fun restore(saved: SavedGame): Game {
            val game = Game(saved.config, Board.fromText(saved.boardText))
            requireConsistent(saved, game.board)
            game.randomizer = BagRandomizer.restore(saved.rngState, saved.bagRemaining)
            game.queue = PieceQueue.restore(game.randomizer, saved.preview)
            game.holdSlot.restore(saved.hold, saved.holdAvailable)
            game.scoring.restore(saved.score, saved.lines, saved.level, saved.combo, saved.backToBack)
            game.lockDelay.restore(saved.lockTimerMs, saved.lockResets)
            game.active = saved.active
            game.gravityAccumulator = saved.gravityAccumulator
            game.lowestY = saved.lowestY
            game.elapsedMs = saved.elapsedMs
            game.gameStatus = GameStatus.PAUSED
            return game
        }

        /** Rejects a [saved] game that the first tick after a restore could not survive. */
        private fun requireConsistent(saved: SavedGame, board: Board) {
            val piece = requireNotNull(saved.active) { "a restored game needs an active piece" }
            require(board.canPlace(piece)) { "active piece does not fit on the board: $piece" }
            require(saved.level >= 1) { "level must be at least 1, was ${saved.level}" }
            require(saved.lines >= 0) { "lines must not be negative, was ${saved.lines}" }
            require(saved.score >= 0) { "score must not be negative, was ${saved.score}" }
            require(saved.combo >= -1) { "combo must be at least -1, was ${saved.combo}" }
            require(saved.lockResets >= 0) { "lockResets must not be negative, was ${saved.lockResets}" }
            require(saved.lockTimerMs >= 0) { "lockTimerMs must not be negative, was ${saved.lockTimerMs}" }
            require(saved.gravityAccumulator.isFinite() && saved.gravityAccumulator >= 0.0) {
                "gravityAccumulator must be a finite number of at least 0, was ${saved.gravityAccumulator}"
            }
            require(saved.elapsedMs >= 0) { "elapsedMs must not be negative, was ${saved.elapsedMs}" }
        }
    }
}
