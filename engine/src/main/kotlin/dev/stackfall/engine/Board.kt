package dev.stackfall.engine

/**
 * The well as an immutable value. Every change returns a new [Board].
 *
 * Cells are indexed `y * WIDTH + x`, with `y = 0` at the floor. Only the bottom
 * [VISIBLE_HEIGHT] rows are drawn; the rows above are a hidden buffer.
 */
class Board private constructor(private val cells: Array<PieceType?>) {

    companion object {
        /** Number of columns in the well. */
        const val WIDTH = 10

        /** Number of rows in the well, including the hidden buffer. */
        const val HEIGHT = 40

        /** Number of rows that are drawn, counted from the floor. */
        const val VISIBLE_HEIGHT = 20

        private const val EMPTY_CHAR = '.'
        private const val FILLED_CHAR = '#'

        /** A board with every cell free. */
        fun empty(): Board = Board(arrayOfNulls(WIDTH * HEIGHT))

        /**
         * Parses the text format described in the engine spec: one line per row, top row first,
         * the last line is `y = 0`. Input is de-indented and blank lines are ignored.
         *
         * @throws IllegalArgumentException if a line is not exactly [WIDTH] characters, holds an
         * unknown character, or there are more than [HEIGHT] lines.
         */
        fun fromText(text: String): Board {
            val lines = text.trimIndent().lines().filter { it.isNotBlank() }
            require(lines.size <= HEIGHT) { "Too many rows: ${lines.size} > $HEIGHT" }
            val cells = arrayOfNulls<PieceType>(WIDTH * HEIGHT)
            lines.forEachIndexed { index, line ->
                require(line.length == WIDTH) { "Row must be $WIDTH characters: '$line'" }
                val y = lines.size - 1 - index
                line.forEachIndexed { x, c -> cells[y * WIDTH + x] = parseCell(c) }
            }
            return Board(cells)
        }

        /**
         * Builds a board from [cells] laid out as `y * WIDTH + x`. The list is copied.
         *
         * @throws IllegalArgumentException if [cells] does not have exactly `WIDTH * HEIGHT` entries.
         */
        internal fun fromCells(cells: List<PieceType?>): Board {
            require(cells.size == WIDTH * HEIGHT) {
                "Expected ${WIDTH * HEIGHT} cells, got ${cells.size}"
            }
            return Board(cells.toTypedArray())
        }

        private fun parseCell(c: Char): PieceType? {
            if (c == EMPTY_CHAR) return null
            if (c == FILLED_CHAR) return PieceType.I
            return PieceType.entries.firstOrNull { it.name[0] == c }
                ?: throw IllegalArgumentException("Unknown cell character '$c'")
        }
    }

    /** True when `(x, y)` lies on the board. */
    fun isInside(x: Int, y: Int): Boolean = x in 0 until WIDTH && y in 0 until HEIGHT

    /**
     * The piece type at `(x, y)`, or null when the cell is free.
     *
     * @throws IndexOutOfBoundsException if `(x, y)` is outside the board.
     */
    operator fun get(x: Int, y: Int): PieceType? {
        if (!isInside(x, y)) throw IndexOutOfBoundsException("($x, $y) is outside the board")
        return cells[y * WIDTH + x]
    }

    /** True when `(x, y)` is on the board and holds no piece. */
    fun isFree(x: Int, y: Int): Boolean = isInside(x, y) && get(x, y) == null

    /**
     * A new board with every cell of [piece] set to its type.
     *
     * @throws IllegalArgumentException if any cell of [piece] is outside the board or occupied.
     */
    fun lock(piece: ActivePiece): Board {
        val copy = cells.copyOf()
        for (cell in piece.cells()) {
            require(isInside(cell.x, cell.y)) { "Cell (${cell.x}, ${cell.y}) is outside the board" }
            val index = cell.y * WIDTH + cell.x
            require(copy[index] == null) { "Cell (${cell.x}, ${cell.y}) is occupied" }
            copy[index] = piece.type
        }
        return Board(copy)
    }

    /**
     * Renders the bottom [rows] rows, top row first, joined with newlines. Typed cells print
     * their letter; with [shapeOnly] every filled cell prints `#`.
     */
    fun toText(rows: Int = VISIBLE_HEIGHT, shapeOnly: Boolean = false): String =
        (rows - 1 downTo 0).joinToString("\n") { y ->
            (0 until WIDTH).joinToString("") { x ->
                val type = cells[y * WIDTH + x]
                when {
                    type == null -> EMPTY_CHAR.toString()
                    shapeOnly -> FILLED_CHAR.toString()
                    else -> type.name
                }
            }
        }

    /** Content equality: two boards are equal when every cell matches. */
    override fun equals(other: Any?): Boolean =
        other is Board && cells.contentEquals(other.cells)

    /** Hash over the cell contents, consistent with [equals]. */
    override fun hashCode(): Int = cells.contentHashCode()

    /** Same as [toText] with default arguments. */
    override fun toString(): String = toText()
}
