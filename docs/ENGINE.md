# Engine specification

This is the single source of truth for the game rules in the `:engine` module.
Issues refer to sections here by number (for example "ENGINE.md section 6").
If an issue and this document disagree, stop and ask: do not guess.

## 1. Module rules

- Gradle module `:engine`, Kotlin/JVM, package `dev.stackfall.engine`.
- Sources: `engine/src/main/kotlin/dev/stackfall/engine/`.
  Tests: `engine/src/test/kotlin/dev/stackfall/engine/`.
- Kotlin standard library only. No Android, no `java.awt`, no coroutines, no
  `kotlin.random.Random`, no `System.currentTimeMillis()`/`nanoTime()`.
- Time is always passed in as milliseconds (`Long` or `Int`). Randomness always comes
  from `Rng` (section 7) with an explicit seed. The engine is fully deterministic.
- Public API classes get a short KDoc comment. Keep one top-level public type per file,
  file named after the type, unless a section says otherwise.
- Tests use `kotlin.test` (`import kotlin.test.Test`, `assertEquals`, `assertNull`, ...)
  running on JUnit 5. Run them with `./gradlew :engine:test`. (The catalog's
  `junit-platform-launcher` entry has no version on purpose: the JUnit BOM that `kotlin-test`
  brings in supplies it.)

## 2. Coordinates and dimensions

- The well is `Board.WIDTH = 10` columns by `Board.HEIGHT = 40` rows.
- Only the bottom `Board.VISIBLE_HEIGHT = 20` rows are drawn. Rows 20..39 are a hidden
  buffer above the visible area.
- `x` runs 0..9, left to right. `y` runs 0..39, **bottom to top** (y = 0 is the floor
  row, larger y is higher). Every offset in this document uses this "y up" convention.
- `data class Cell(val x: Int, val y: Int)` is used for every coordinate pair.

## 3. Piece types and shapes

```kotlin
enum class PieceType(val boxSize: Int) { I(4), O(2), T(3), S(3), Z(3), J(3), L(3) }   // this exact order; the randomizer depends on it
enum class Rotation { SPAWN, RIGHT, REVERSE, LEFT }
```

- `Rotation.cw()`: SPAWN -> RIGHT -> REVERSE -> LEFT -> SPAWN.
  `Rotation.ccw()` is the reverse.
- Each piece lives in a square bounding box of `boxSize` cells: I = 4, O = 2, all others = 3.
  Local cell coordinates are relative to the bottom-left corner of that box (y up).
- `PieceType.cells(rotation: Rotation): List<Cell>` returns the local cells **sorted by
  y ascending, then x ascending**. The full table (this is normative, tests must pin it):

| Type | SPAWN | RIGHT | REVERSE | LEFT |
|---|---|---|---|---|
| I | (0,2) (1,2) (2,2) (3,2) | (2,0) (2,1) (2,2) (2,3) | (0,1) (1,1) (2,1) (3,1) | (1,0) (1,1) (1,2) (1,3) |
| O | (0,0) (1,0) (0,1) (1,1) | same as SPAWN | same as SPAWN | same as SPAWN |
| T | (0,1) (1,1) (2,1) (1,2) | (1,0) (1,1) (2,1) (1,2) | (1,0) (0,1) (1,1) (2,1) | (1,0) (0,1) (1,1) (1,2) |
| S | (0,1) (1,1) (1,2) (2,2) | (2,0) (1,1) (2,1) (1,2) | (0,0) (1,0) (1,1) (2,1) | (1,0) (0,1) (1,1) (0,2) |
| Z | (1,1) (2,1) (0,2) (1,2) | (1,0) (1,1) (2,1) (2,2) | (1,0) (2,0) (0,1) (1,1) | (0,0) (0,1) (1,1) (1,2) |
| J | (0,1) (1,1) (2,1) (0,2) | (1,0) (1,1) (1,2) (2,2) | (2,0) (0,1) (1,1) (2,1) | (0,0) (1,0) (1,1) (1,2) |
| L | (0,1) (1,1) (2,1) (2,2) | (1,0) (2,0) (1,1) (1,2) | (0,0) (0,1) (1,1) (2,1) | (1,0) (1,1) (0,2) (1,2) |

How the table was derived (useful as a cross-check, not required in code): SPAWN is given,
and each clockwise step maps a local cell `(x, y)` to `(y, boxSize - 1 - x)`. O never changes.

Implementation hint: store the table as literal data (a `Map<Rotation, List<Cell>>` per
type or a `when`), not computed at runtime. Literal data is easier to check against the table.

## 4. Active piece

```kotlin
data class ActivePiece(val type: PieceType, val rotation: Rotation, val x: Int, val y: Int)
```

- `(x, y)` is the board position of the bounding box's bottom-left corner. It may be
  negative or beyond the board; only the cells must be in bounds.
- `cells(): List<Cell>`: each local cell from `type.cells(rotation)` plus `(x, y)`, in the
  same order as the local list.
- `moved(dx: Int, dy: Int): ActivePiece` returns a copy shifted by (dx, dy).
- `withRotation(rotation: Rotation, dx: Int = 0, dy: Int = 0): ActivePiece` returns a copy
  with the new rotation, shifted by (dx, dy).

## 5. Board

`Board` is **immutable**. Every change returns a new `Board`.

```kotlin
class Board private constructor(private val cells: Array<PieceType?>) {   // index = y * WIDTH + x
    companion object {
        const val WIDTH = 10
        const val HEIGHT = 40
        const val VISIBLE_HEIGHT = 20
        fun empty(): Board
        fun fromText(text: String): Board
        internal fun fromCells(cells: List<PieceType?>): Board   // size WIDTH * HEIGHT, index y * WIDTH + x; copies the list
    }
    fun isInside(x: Int, y: Int): Boolean            // 0 <= x < WIDTH && 0 <= y < HEIGHT
    operator fun get(x: Int, y: Int): PieceType?     // throws IndexOutOfBoundsException if !isInside
    fun isFree(x: Int, y: Int): Boolean              // isInside && get == null
    fun lock(piece: ActivePiece): Board              // sets every piece cell to piece.type; throws IllegalArgumentException if any cell is outside or occupied
    fun toText(rows: Int = VISIBLE_HEIGHT, shapeOnly: Boolean = false): String
    override fun equals(other: Any?): Boolean        // content equality
    override fun hashCode(): Int
    override fun toString(): String = toText()
}
```

Text format (used by `fromText`, `toText`, and all tests):

- One line per row, **top row first**, last line is y = 0.
- Each line is exactly 10 characters: `.` empty, `I O T S Z J L` a cell of that type,
  `#` a filled cell whose type does not matter (stored as `PieceType.I`).
- `fromText` first applies `trimIndent()`, then drops blank lines. N lines fill rows
  y = N-1 down to 0; rows above are empty. Throws `IllegalArgumentException` if a line is
  not exactly 10 characters, contains another character, or N > 40.
- `toText(rows, shapeOnly)` prints rows y = rows-1 down to 0, joined with `\n`, no trailing
  newline. Letters for typed cells, or `#` for every filled cell when `shapeOnly = true`.

Example: this board has an O at the bottom-left and a T to its right.

```
..........
..........
OO.T......
OOTTT.....
```

Collision helpers (file `Collision.kt`, extension functions):

```kotlin
fun Board.canPlace(piece: ActivePiece): Boolean   // every cell isFree
fun Board.dropDistance(piece: ActivePiece): Int   // largest d >= 0 with canPlace(piece.moved(0, -d)); requires canPlace(piece)
fun Board.ghostOf(piece: ActivePiece): ActivePiece = piece.moved(0, -dropDistance(piece))
fun Board.isGrounded(piece: ActivePiece): Boolean = !canPlace(piece.moved(0, -1))
```

Line clear helpers (file `LineClear.kt`, extension functions):

```kotlin
fun Board.fullRows(): List<Int>               // y of every row with all 10 cells filled, ascending
fun Board.clearRows(rows: List<Int>): Board   // remove those rows; every row above moves down by the number of removed rows below it; new empty rows appear at the top
```

## 6. Spawning and game over

`object Spawner` (file `Spawner.kt`):

- `fun spawn(type: PieceType): ActivePiece` returns rotation `SPAWN` at:
  - I, J, L, S, T, Z: `x = 3, y = 17` (cells occupy rows 18..19; I occupies row 19 only)
  - O: `x = 4, y = 18` (cells occupy columns 4..5, rows 18..19)
- `fun isLockOut(cells: List<Cell>): Boolean` is true when the list is not empty and **every**
  cell has `y >= Board.VISIBLE_HEIGHT` (an empty list returns false).

Game over happens in exactly two ways:

- **Block out**: a newly spawned piece (from the queue or from hold) does not fit
  (`!board.canPlace(spawned)`).
- **Lock out**: a piece locks with every cell above the visible area (`isLockOut`).
  Checked before clearing lines.

## 7. Randomness

`class Rng(seed: Long)` (file `Rng.kt`) implements SplitMix64. Exact code:

```kotlin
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
```

Golden values: `Rng(0)` first three `nextLong()` are
`-2152535657050944081`, `7960286522194355700`, `487617019471545679`.
`Rng(42)` first five `nextInt(7)` are `2, 2, 0, 1, 3`.

`class BagRandomizer(seed: Long)` (file `BagRandomizer.kt`):

- Holds an `Rng(seed)` and a current bag (`ArrayDeque<PieceType>`).
- `fun next(): PieceType`: if the bag is empty, refill it: start from
  `PieceType.entries.toMutableList()` (order I O T S Z J L), then Fisher-Yates:
  `for (i in 6 downTo 1) { val j = rng.nextInt(i + 1); swap(list[i], list[j]) }`,
  then add the list to the bag in order. Return and remove the first element.
- Golden values: seed 42 gives the first 21 pieces `IOJLZSTIOJSTLZLITOJSZ`;
  seed 7 gives the first 14 pieces `LJTOSIZOZJITSL`.
- Restore support (added by #37, `internal`): `remaining` (the bag contents, at most 7, no
  duplicates), `rngState`, and `restore(rngState, remaining)`, which requires
  `remaining.size <= 7` and no duplicates. `PieceQueue.restore(randomizer, preview)` requires a
  non-empty preview and pulls nothing from the randomizer.

`class PieceQueue(private val randomizer: BagRandomizer, val previewSize: Int = 5)`
(file `PieceQueue.kt`):

- On construction, `require(previewSize > 0)`, then pulls `previewSize` pieces from the randomizer.
- `val preview: List<PieceType>`: the next `previewSize` pieces, soonest first (always full).
- `fun take(): PieceType`: removes and returns the first preview piece, then pulls one more
  from the randomizer so the preview stays full.

## 8. Gravity

`object Gravity` (file `Gravity.kt`):

```kotlin
fun msPerRow(level: Int): Double   // level is clamped to 1..20 first
    = 1000.0 * (0.8 - (lvl - 1) * 0.007).pow(lvl - 1)
```

Golden values (tests compare with tolerance 0.001):

| Level | ms per row | Level | ms per row |
|---|---|---|---|
| 1 | 1000.000000 | 11 | 42.976258 |
| 2 | 793.000000 | 12 | 28.217678 |
| 3 | 617.796000 | 13 | 18.153329 |
| 4 | 472.729139 | 14 | 11.439342 |
| 5 | 355.196928 | 15 | 7.058616 |
| 6 | 262.003550 | 16 | 4.263557 |
| 7 | 189.677245 | 17 | 2.520084 |
| 8 | 134.734731 | 18 | 1.457139 |
| 9 | 93.882249 | 19 | 0.823907 |
| 10 | 64.151585 | 20 | 0.455398 |

Level 0 or negative behaves as level 1; level 21+ behaves as level 20.

## 9. Rotation and wall kicks

`object Rotator` (file `Rotator.kt`):

```kotlin
fun rotate(board: Board, piece: ActivePiece, clockwise: Boolean): ActivePiece?
```

- O pieces never rotate: always return `null`.
- Target rotation is `piece.rotation.cw()` or `.ccw()`.
- Look up the kick list for (from, to) in the table below (I has its own table). Try each
  offset `(dx, dy)` in order; the first `candidate = piece.withRotation(to, dx, dy)` with
  `board.canPlace(candidate)` is returned. If none fit, return `null`.
- Offsets use y up (positive dy moves the piece up).

J, L, S, T, Z:

| From -> To | Test 0 | Test 1 | Test 2 | Test 3 | Test 4 |
|---|---|---|---|---|---|
| SPAWN -> RIGHT | (0,0) | (-1,0) | (-1,+1) | (0,-2) | (-1,-2) |
| RIGHT -> SPAWN | (0,0) | (+1,0) | (+1,-1) | (0,+2) | (+1,+2) |
| RIGHT -> REVERSE | (0,0) | (+1,0) | (+1,-1) | (0,+2) | (+1,+2) |
| REVERSE -> RIGHT | (0,0) | (-1,0) | (-1,+1) | (0,-2) | (-1,-2) |
| REVERSE -> LEFT | (0,0) | (+1,0) | (+1,+1) | (0,-2) | (+1,-2) |
| LEFT -> REVERSE | (0,0) | (-1,0) | (-1,-1) | (0,+2) | (-1,+2) |
| LEFT -> SPAWN | (0,0) | (-1,0) | (-1,-1) | (0,+2) | (-1,+2) |
| SPAWN -> LEFT | (0,0) | (+1,0) | (+1,+1) | (0,-2) | (+1,-2) |

I:

| From -> To | Test 0 | Test 1 | Test 2 | Test 3 | Test 4 |
|---|---|---|---|---|---|
| SPAWN -> RIGHT | (0,0) | (-2,0) | (+1,0) | (-2,-1) | (+1,+2) |
| RIGHT -> SPAWN | (0,0) | (+2,0) | (-1,0) | (+2,+1) | (-1,-2) |
| RIGHT -> REVERSE | (0,0) | (-1,0) | (+2,0) | (-1,+2) | (+2,-1) |
| REVERSE -> RIGHT | (0,0) | (+1,0) | (-2,0) | (+1,-2) | (-2,+1) |
| REVERSE -> LEFT | (0,0) | (+2,0) | (-1,0) | (+2,+1) | (-1,-2) |
| LEFT -> REVERSE | (0,0) | (-2,0) | (+1,0) | (-2,-1) | (+1,+2) |
| LEFT -> SPAWN | (0,0) | (+1,0) | (-2,0) | (+1,-2) | (-2,+1) |
| SPAWN -> LEFT | (0,0) | (-1,0) | (+2,0) | (-1,+2) | (+2,-1) |

Reference scenarios (verified against a reference implementation; use them as tests):

| # | Board | Piece before | Direction | Expected result |
|---|---|---|---|---|
| R1 | empty | T SPAWN (3,17) | CW | T RIGHT (3,17) (test 0) |
| R2 | empty | I LEFT (-1,5) | CW | I SPAWN (0,5) (test 1) |
| R3 | empty | T LEFT (8,5) | CW | T SPAWN (7,5) (test 1) |
| R4 | empty | T SPAWN (3,-1) | CW | T RIGHT (2,0) (test 2) |
| R5 | rows 0..5 completely filled except the 4 cells of T SPAWN (3,-1) | T SPAWN (3,-1) | CW and CCW | `null` both ways |
| R6 | board K below | Z RIGHT (1,1) | CW | Z REVERSE (2,3) (test 4) |
| R7 | board K below | J LEFT (2,2) | CW | J SPAWN (2,4) (test 3) |
| R8 | empty | O SPAWN (4,18) | CW | `null` |

Board K (5 lines, so the bottom line is y = 0):

```
..........
###.......
#.........
#..#######
#...######
```

## 10. Lock delay

`class LockDelay(val delayMs: Int = 500, val maxResets: Int = 15)` (file `LockDelay.kt`).
State: `timerMs: Int`, `resets: Int` (both readable, privately settable).

- `fun onNewPiece()`: `timerMs = 0; resets = 0`.
- `fun onReachedNewLowestRow()`: `timerMs = 0; resets = 0`.
- `fun onSuccessfulMoveOrRotate(wasGrounded: Boolean)`: if `wasGrounded && resets < maxResets`
  then `timerMs = 0; resets++`. Otherwise nothing.
- `fun step(grounded: Boolean, dtMs: Int = 1): Boolean`: if not grounded, `timerMs = 0` and
  return false. Otherwise `timerMs += dtMs` and return `timerMs >= delayMs` (true means
  "lock now").

## 11. Auto-shift (DAS / ARR)

Holding left or right moves once immediately, waits `dasMs`, then repeats every `arrMs`.

```kotlin
enum class Direction { LEFT, RIGHT }
data class Shift(val direction: Direction, val toWall: Boolean)
class AutoShift(val dasMs: Int = 170, val arrMs: Int = 50)   // file AutoShift.kt, all three types in it
```

State: `leftHeld`, `rightHeld`, `active: Direction?`, `elapsedMs: Int`.

- `fun press(direction: Direction): Shift`: mark it held, `active = direction`,
  `elapsedMs = 0`, return `Shift(direction, toWall = false)` (the caller moves one column now).
  Pressing a direction that is already held behaves exactly like a fresh press (the UI never
  sends key repeats, so this only matters for robustness).
- `fun release(direction: Direction)`: mark it not held. If `active == direction`: if the
  other direction is still held, `active = other` and `elapsedMs = 0` (no immediate move);
  otherwise `active = null`.
- `fun step(): Shift?` advances exactly 1 ms:
  ```
  if (active == null) return null
  elapsedMs += 1
  if (elapsedMs < dasMs) return null
  if (arrMs == 0) return Shift(active, toWall = true)
  if (elapsedMs == dasMs) return Shift(active, toWall = false)
  return if ((elapsedMs - dasMs) % arrMs == 0) Shift(active, toWall = false) else null
  ```
- Example, DAS 170 / ARR 50, left pressed at t = 0 and held: moves at t = 0 (from `press`),
  170, 220, 270, 320, ...

## 12. Scoring and levels

`class Scoring(val startLevel: Int = 1)` (file `Scoring.kt`). Readable state:
`score: Long = 0`, `lines: Int = 0`, `level: Int = startLevel`, `combo: Int = -1`,
`backToBackActive: Boolean = false`.

```kotlin
data class LockScore(val points: Int, val linesCleared: Int, val combo: Int, val backToBack: Boolean, val levelUp: Boolean)
```

- `fun onSoftDropRow()`: `score += 1`.
- `fun onHardDrop(rows: Int)`: `score += 2 * rows`.
- `fun onLock(linesCleared: Int): LockScore` (linesCleared in 0..4):
  ```
  val levelBefore = level
  if (linesCleared == 0) { combo = -1; return LockScore(0, 0, -1, false, false) }
  var base = intArrayOf(0, 100, 300, 500, 800)[linesCleared] * levelBefore
  val isQuad = linesCleared == 4
  val b2b = isQuad && backToBackActive
  if (b2b) base = base * 3 / 2
  backToBackActive = isQuad          // a 1-3 line clear breaks the chain; a 0-line lock does not touch it
  combo += 1
  val comboPoints = if (combo >= 1) 50 * combo * levelBefore else 0
  val points = base + comboPoints
  score += points
  lines += linesCleared
  level = startLevel + lines / 10
  return LockScore(points, linesCleared, combo, b2b, level > levelBefore)
  ```

Worked example at level 1, fresh `Scoring()`: lock clearing 4 -> 800 (combo 0, no b2b).
Next lock clearing 4 -> 1200 b2b + 50 combo = 1250. Next lock clearing 0 -> 0, combo
back to -1, b2b chain kept. Next lock clearing 4 -> 1200 b2b, combo 0 -> 1200.
Total 3250, lines 12, level 2.

## 13. Hold

`class HoldSlot` (file `HoldSlot.kt`):

```kotlin
data class HoldOutcome(val previouslyHeld: PieceType?)
class HoldSlot {
    var held: PieceType? = null; private set
    var available: Boolean = true; private set
    fun hold(current: PieceType): HoldOutcome?   // null if !available. Otherwise: outcome = HoldOutcome(held); held = current; available = false
    fun onPieceLocked()                           // available = true
}
```

The game spawns `outcome.previouslyHeld` (fresh, via `Spawner.spawn`) or, if that is null,
takes the next piece from the queue.

## 14. Game

Files: `GameConfig.kt`, `GameStatus.kt`, `Input.kt`, `GameEvent.kt`, `GameSnapshot.kt`,
`Game.kt`.

```kotlin
data class GameConfig(
    val seed: Long,
    val startLevel: Int = 1,
    val dasMs: Int = 170,
    val arrMs: Int = 50,
    val lockDelayMs: Int = 500,
    val maxLockResets: Int = 15,
    val softDropFactor: Int = 20,
    val previewSize: Int = 5,
)

enum class GameStatus { READY, PLAYING, PAUSED, GAME_OVER }

sealed interface Input {
    data object MoveLeftPressed : Input
    data object MoveLeftReleased : Input
    data object MoveRightPressed : Input
    data object MoveRightReleased : Input
    data object SoftDropPressed : Input
    data object SoftDropReleased : Input
    data object RotateCw : Input
    data object RotateCcw : Input
    data object HardDrop : Input
    data object Hold : Input
}

enum class GameOverReason { BLOCK_OUT, LOCK_OUT }

sealed interface GameEvent {
    data class Spawned(val type: PieceType) : GameEvent
    data object Moved : GameEvent
    data object Rotated : GameEvent
    data class HardDropped(val rows: Int) : GameEvent
    data class Held(val type: PieceType) : GameEvent
    data class PieceLocked(val type: PieceType, val cells: List<Cell>) : GameEvent
    data class LinesCleared(val rows: List<Int>, val points: Int, val combo: Int, val backToBack: Boolean) : GameEvent
    data class LevelUp(val level: Int) : GameEvent
    data class GameOver(val reason: GameOverReason) : GameEvent
}

data class GameSnapshot(
    val status: GameStatus,
    val board: Board,
    val active: ActivePiece?,     // null when READY or GAME_OVER
    val ghost: ActivePiece?,      // board.ghostOf(active), null when active is null
    val hold: PieceType?,
    val holdAvailable: Boolean,
    val next: List<PieceType>,    // queue preview, previewSize long
    val score: Long,
    val level: Int,
    val lines: Int,
    val combo: Int,                // scoring.combo
    val backToBack: Boolean,         // scoring.backToBackActive
    val elapsedMs: Long,          // ms of PLAYING time simulated so far
)

data class TickResult(val snapshot: GameSnapshot, val events: List<GameEvent>)

class Game(val config: GameConfig, initialBoard: Board = Board.empty()) {   // initialBoard exists for tests
    val status: GameStatus
    fun snapshot(): GameSnapshot
    fun start(): TickResult                                    // READY -> PLAYING; spawns the first piece
    fun pause()                                                // PLAYING -> PAUSED; otherwise no-op
    fun resume()                                               // PAUSED -> PLAYING; otherwise no-op
    fun tick(dtMs: Long, inputs: List<Input> = emptyList()): TickResult
}
```

Construction uses `initialBoard` as the board and creates `PieceQueue(BagRandomizer(config.seed), config.previewSize)`,
`HoldSlot()`, `Scoring(config.startLevel)`, `LockDelay(config.lockDelayMs, config.maxLockResets)`,
`AutoShift(config.dasMs, config.arrMs)`. Status is READY, nothing is spawned yet.

`start()` when not READY throws `IllegalStateException`. Otherwise status = PLAYING,
`spawnNext(queue.take())`, returns the snapshot plus events (`Spawned`).

### 14.1 tick

- `dtMs < 0` throws `IllegalArgumentException`.
- If status is not PLAYING: return the current snapshot and no events; inputs are dropped.
- Otherwise:
  1. Apply each input in list order (14.3). Stop early if the game ends.
  2. Then run `dtMs` steps of exactly 1 ms each (14.2). Stop early if the game ends.
- Events from all of the above are returned in the order they happened.

Because time is simulated in 1 ms steps, `tick(1000)` once and `tick(1)` a thousand times
produce identical state when there is no input.

### 14.2 One 1 ms step

```
1. shift = autoShift.step(); if (shift != null) applyShift(shift)
2. gravity:
     interval = Gravity.msPerRow(level) / (if (softDropHeld) softDropFactor else 1)
     gravityAccumulator += 1.0
     while (gravityAccumulator >= interval) {
         if (board.isGrounded(active)) { gravityAccumulator = 0.0; break }
         active = active.moved(0, -1); gravityAccumulator -= interval
         if (softDropHeld) scoring.onSoftDropRow()
         if (active.y < lowestY) { lowestY = active.y; lockDelay.onReachedNewLowestRow() }
     }
3. if (lockDelay.step(board.isGrounded(active), 1)) lockActive()
4. elapsedMs += 1
```

### 14.3 Inputs

Helper `tryMove(dx)`: `wasGrounded = board.isGrounded(active)`; if
`board.canPlace(active.moved(dx, 0))`, apply it, call
`lockDelay.onSuccessfulMoveOrRotate(wasGrounded)`, emit `Moved`, return true; else false.

`applyShift(shift)`: dx = -1 for LEFT, +1 for RIGHT. If `!shift.toWall`, `tryMove(dx)`.
If `toWall`, move repeatedly until blocked; if it moved at least once, call
`onSuccessfulMoveOrRotate(wasGrounded)` once and emit a single `Moved`.

| Input | Effect |
|---|---|
| MoveLeftPressed / MoveRightPressed | `applyShift(autoShift.press(dir))` |
| MoveLeftReleased / MoveRightReleased | `autoShift.release(dir)` |
| SoftDropPressed | `softDropHeld = true; gravityAccumulator = 0.0` |
| SoftDropReleased | `softDropHeld = false; gravityAccumulator = 0.0` |
| RotateCw / RotateCcw | `wasGrounded`; `Rotator.rotate(...)`; if non-null: apply, `onSuccessfulMoveOrRotate(wasGrounded)`, emit `Rotated`, update `lowestY` like gravity does |
| HardDrop | `d = board.dropDistance(active)`; move down d; `scoring.onHardDrop(d)`; emit `HardDropped(d)`; `lockActive()` |
| Hold | `outcome = holdSlot.hold(active.type)`; if null ignore (no event). Else emit `Held(active.type)`, then `spawnNext(outcome.previouslyHeld ?: queue.take())` |

Auto-shift and soft-drop state is **not** reset when a new piece spawns (holding left
keeps moving the next piece too).

### 14.4 Locking and spawning

```
lockActive():
    piece = active
    board = board.lock(piece); emit PieceLocked(piece.type, piece.cells())
    if (Spawner.isLockOut(piece.cells())) { gameOver(LOCK_OUT); return }
    rows = board.fullRows(); if (rows.isNotEmpty()) board = board.clearRows(rows)
    ls = scoring.onLock(rows.size)
    if (rows.isNotEmpty()) emit LinesCleared(rows, ls.points, ls.combo, ls.backToBack)
    if (ls.levelUp) emit LevelUp(scoring.level)
    holdSlot.onPieceLocked()
    spawnNext(queue.take())

spawnNext(type):
    piece = Spawner.spawn(type)
    if (!board.canPlace(piece)) { active = null; gameOver(BLOCK_OUT); return }
    active = piece; lowestY = piece.y; gravityAccumulator = 0.0; lockDelay.onNewPiece()
    emit Spawned(type)

gameOver(reason): status = GAME_OVER; active = null; emit GameOver(reason)
```

### 14.5 Reference facts for tests

- Seed 42: first piece I, preview after `start()` is `[O, J, L, Z, S]`.
- Seed 42, after `start()`: active is `I SPAWN (3,17)`, ghost is `I SPAWN (3,-2)`.
- Seed 42, `start()` then `tick(1000)`: active is at y = 16 (fell exactly one row at level 1).
- Seed 42, `start()` then `tick(0, listOf(HardDrop))`: score 38 (19 rows x 2), row y = 0 is
  `...IIII...`, events are `HardDropped(19)`, `PieceLocked(I, ...)`, `Spawned(O)`.
- Seed 42, `start()` then `tick(0, listOf(Hold))`: hold = I, active is O at (4,18),
  `holdAvailable = false`; a second `Hold` in the same tick produces no event.
- Seed 42, `start()` then `tick(19498)`: active is still `I SPAWN (3,-2)` (it reached the
  floor at 19000 ms and has been grounded for 499 ms). One more `tick(1)` locks it:
  events `PieceLocked(I, ...)`, `Spawned(O)`.
- Seed 42 with an initial board whose row 0 is `###....###`: `start()` then `tick(19499)`
  gives events `PieceLocked`, `LinesCleared(rows = [0], points = 100, combo = 0, backToBack = false)`,
  `Spawned(O)`; score 100; the board is empty afterwards.
- Seed 42 with an initial board whose rows 18 and 19 are both `.#########`: `start()` returns
  events `[GameOver(BLOCK_OUT)]` and status is GAME_OVER.
- Seed 42, `start()`, `tick(0, listOf(MoveLeftPressed))`: active x = 2. Then ticking 1 ms at a
  time with left still held, `Moved` events occur at 170 ms and 220 ms, after which the piece is
  at x = 0 against the wall.
- Seed 42, `start()`, `tick(0, listOf(SoftDropPressed))`, `tick(50)`: active y = 16, score 1.
  After a further `tick(50)`: y = 15, score 2.
- Seed 42, `start()`, `tick(19000)` (grounded now), `tick(399)`, then
  `tick(0, listOf(MoveLeftPressed, MoveLeftReleased))`: piece at x = 2, lock timer reset. It
  then locks exactly 500 ms later (still active after `tick(499)`, locked after one more `tick(1)`).

## 15. Save and restore

File: `SavedGame.kt`, plus `internal` restore helpers in the classes named below (section 7 for
the randomizer and queue).

`SavedGame` is a plain data class holding everything needed to rebuild an identical game:

| Field | Source in `Game` |
|---|---|
| `config` | the `GameConfig` the game was built with |
| `boardText` | `board.toText(rows = Board.HEIGHT)` (all 40 rows, top row first) |
| `active` | the active piece (type, rotation, x, y), or null |
| `hold`, `holdAvailable` | `HoldSlot.held`, `HoldSlot.available` |
| `preview` | `PieceQueue.preview` |
| `bagRemaining`, `rngState` | `BagRandomizer.remaining`, `BagRandomizer.rngState` |
| `score`, `lines`, `level`, `combo`, `backToBack` | `Scoring` (`backToBack = backToBackActive`) |
| `elapsedMs` | elapsed playing time |
| `gravityAccumulator` | gravity progress toward the next row |
| `lowestY` | lowest row the active piece has reached (section 10) |
| `lockTimerMs`, `lockResets` | `LockDelay.timerMs`, `LockDelay.resets` |

- `Game.save()`: throws `IllegalStateException` unless the status is PLAYING or PAUSED.
- `Game.restore(saved)` (companion): builds a game from `saved.config` and the board, then
  restores the randomizer, queue, hold slot, scoring, lock delay, active piece, gravity
  accumulator, `lowestY` and `elapsedMs` from `saved`. Its status is PAUSED.
- Not saved: held keys. A restored game has no direction held for auto-shift and soft drop
  released (the app releases its inputs before saving, and a resumed player presses again).
- Contract: for any game in PLAYING or PAUSED with nothing held, `restore(save())` has an equal
  `snapshot()`, and after `resume()` both games return identical `tick` results for any inputs.

## 16. T-spins

Files: `Rotator.kt`, `TSpin.kt`, `Scoring.kt`, `GameEvent.kt`, `Game.kt`, `SavedGame.kt`.

```kotlin
// Rotator
fun rotateWithKick(board: Board, piece: ActivePiece, clockwise: Boolean): Pair<ActivePiece, Int>?  // piece and kick test index 0..4
// rotate(...) returns rotateWithKick(...)?.first

enum class TSpinKind { NONE, MINI, FULL }
object TSpinDetector { fun detect(board: Board, piece: ActivePiece, lastActionWasRotation: Boolean, lastKickIndex: Int): TSpinKind }
// Scoring
fun onLock(linesCleared: Int, tSpin: TSpinKind = TSpinKind.NONE): LockScore
// GameEvent
data class TSpin(val kind: TSpinKind, val lines: Int) : GameEvent
```

### 16.1 Detection

`detect` takes the board **before** the piece is locked. It returns `NONE` unless the piece is a T
and `lastActionWasRotation` is true.

- Corners: the four cells diagonal to the T's center `(x + 1, y + 1)`: `A = (x, y + 2)`,
  `B = (x + 2, y + 2)`, `C = (x, y)`, `D = (x + 2, y)`. A corner counts as filled if it is outside
  the board or occupied.
- Front corners depend on the rotation the T locked in: SPAWN: A, B. RIGHT: B, D. REVERSE: C, D.
  LEFT: A, C.
- Fewer than 3 filled corners: `NONE`. At least 3: `FULL` if both front corners are filled or
  `lastKickIndex == 4`, otherwise `MINI`.

### 16.2 What counts as the last action

`Game` keeps `lastActionWasRotation` and `lastKickIndex` for the active piece.

- A successful rotation sets `lastActionWasRotation = true` and `lastKickIndex` to the kick test
  that fit (0 to 4).
- Anything that changes the piece's position clears `lastActionWasRotation`: a successful move
  (single step or slide to the wall), any row of gravity or soft drop, and a hard drop with
  distance greater than 0. A move that is blocked, a hard drop with distance 0, soft drop being
  pressed or released, and the lock timer running do not change it.
- A new piece (spawn or hold) starts with `lastActionWasRotation = false`.
- Both fields are part of `SavedGame` (`lastActionWasRotation`, `lastKickIndex`, defaulting to
  `false` and `0`).

### 16.3 Scoring

`Scoring.onLock(linesCleared, tSpin)`. For a T-spin the base below (times the level before the lock)
replaces the normal line-clear base. Combo points are added exactly as in section 12.

| Lines | 0 | 1 | 2 | 3 |
|---|---|---|---|---|
| FULL | 400 | 800 | 1200 | 1600 |
| MINI | 100 | 200 | 400 | not possible |

- Back-to-back: a T-spin that clears at least one line counts like a 4-line clear for the chain: it
  gets x3/2 on its base when the chain is active (`LockScore.backToBack` true), and it leaves the
  chain active. A T-spin with 0 lines scores its base (no x3/2) and does not touch the chain.
  A non-T-spin clear of 1 to 3 lines still breaks the chain.
- The combo counter is unchanged by T-spins: 0 lines resets it to -1, 1 or more lines increments it.
- A 0-line T-spin scores points but there is no `LinesCleared` event.
- `onLock` throws `IllegalArgumentException` for a FULL T-spin with 4 lines or a MINI with 3 or more
  (a T cannot clear that many).

### 16.4 Game

In `lockActive()`, `TSpinDetector.detect` runs with the board before the lock. After `PieceLocked`
(and not on a lock-out, which ends the game before scoring), if the kind is not `NONE` the game emits
`TSpin(kind, rows.size)`, then the usual `LinesCleared` and `LevelUp`. Points from a T-spin are in
`LinesCleared.points` when lines were cleared and only in the score otherwise.

## 17. Not in v1

Other game modes and replays are separate issues and are not part of the core engine described
above.
