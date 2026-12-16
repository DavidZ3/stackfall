package dev.stackfall.engine

/** The four orientations of a piece, in clockwise order. */
enum class Rotation {
    SPAWN,
    RIGHT,
    REVERSE,
    LEFT;

    /** The rotation one clockwise step from this one. */
    fun cw(): Rotation = entries[(ordinal + 1) % entries.size]

    /** The rotation one counter-clockwise step from this one. */
    fun ccw(): Rotation = entries[(ordinal + entries.size - 1) % entries.size]
}
