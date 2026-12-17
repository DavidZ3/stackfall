package dev.stackfall.game

import dev.stackfall.engine.Board

/**
 * A line-clear flash to draw over the well. [rows] are the board `y` values the game reported in
 * `GameEvent.LinesCleared`, which are the positions before the clear. [startNanos] is the frame
 * clock time when the flash began. [quad] is true for a four-line clear, which also outlines the well.
 */
data class LineFlash(val rows: List<Int>, val startNanos: Long, val quad: Boolean)

/** How long a line-clear flash stays visible, in milliseconds. */
internal const val FLASH_MS = 250f

/** Nanoseconds in one millisecond, for converting frame-clock times to the milliseconds [flashAlpha] takes. */
internal const val NANOS_PER_MS = 1_000_000f

/** Number of rows a single clear must remove to count as a quad (four-line clear). */
internal const val QUAD_ROW_COUNT = 4

/**
 * Opacity of the flash [elapsedMs] after it started: 0.6 at the start, fading linearly to 0 at
 * [FLASH_MS]. Zero before the start and at or after the end.
 */
internal fun flashAlpha(elapsedMs: Float): Float =
    if (elapsedMs < 0f || elapsedMs >= FLASH_MS) 0f else 0.6f * (1f - elapsedMs / FLASH_MS)

/** One flashed row to draw: its top edge in pixels, its height, and the alpha of the white fill. */
data class FlashRect(val top: Float, val height: Float, val alpha: Float)

/**
 * The rectangles to draw for [flash] at [nowNanos], with [cell] pixels per block. Empty when there
 * is no flash or it has faded out. Rows at `y >= VISIBLE_HEIGHT` are hidden and skipped. Row `y`
 * is drawn at screen row `VISIBLE_HEIGHT - 1 - y`, as in APP.md section 4.
 */
internal fun flashRows(flash: LineFlash?, nowNanos: Long, cell: Float): List<FlashRect> {
    if (flash == null) return emptyList()
    val alpha = flashAlpha(ageMs(flash, nowNanos))
    if (alpha <= 0f) return emptyList()
    return flash.rows
        .filter { it < Board.VISIBLE_HEIGHT }
        .map { y -> FlashRect(top = (Board.VISIBLE_HEIGHT - 1 - y) * cell, height = cell, alpha = alpha) }
}

/**
 * Opacity of the accent outline around the well at [nowNanos]: the flash alpha for a quad flash,
 * and 0 for a null flash or a flash that is not a quad.
 */
internal fun quadBorderAlpha(flash: LineFlash?, nowNanos: Long): Float {
    if (flash == null || !flash.quad) return 0f
    return flashAlpha(ageMs(flash, nowNanos))
}

/**
 * The flash to show for a clear of [rows] at [nowNanos]. Null when no rows were cleared. The flash
 * is a quad when four rows were cleared.
 */
internal fun lineFlashFor(rows: List<Int>, nowNanos: Long): LineFlash? {
    if (rows.isEmpty()) return null
    return LineFlash(rows, nowNanos, rows.size == QUAD_ROW_COUNT)
}

private fun ageMs(flash: LineFlash, nowNanos: Long): Float = (nowNanos - flash.startNanos) / NANOS_PER_MS
