package dev.stackfall.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.stackfall.engine.ActivePiece
import dev.stackfall.engine.Board
import dev.stackfall.engine.Game
import dev.stackfall.engine.GameConfig
import dev.stackfall.engine.GameEvent
import dev.stackfall.engine.GameStatus
import dev.stackfall.engine.Input
import dev.stackfall.engine.PieceType
import dev.stackfall.engine.Rotation
import dev.stackfall.engine.SavedGame
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class SavedGameRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    private fun encode(game: SavedGame): String = json.encodeToString(game.toDto())

    /**
     * A PAUSED game after two hard drops, a hold and a little elapsed time: a locked board,
     * a used hold and a score. Built with the real engine rules.
     */
    private fun playedGame(): Game {
        val game = Game(GameConfig(seed = 42))
        game.start()
        game.tick(1, listOf(Input.HardDrop))
        game.tick(1, listOf(Input.HardDrop))
        game.tick(1, listOf(Input.Hold))
        game.tick(200)
        game.pause()
        return game
    }

    /**
     * A state that [Game.save] can produce: a board with gaps and no complete rows, and a T piece
     * resting on the stack with its lock timer running. Every field is non-default, and no two
     * numeric fields share a value, so swapped or copied fields are detected.
     */
    private fun richSaved(): SavedGame {
        val board = Board.fromText(
            """
            ......L...
            ZZZ.ZZZ...
            JJJJ.JJJ..
            OOOOOOO.OO
            IIIIIIIII.
            SSSSS.SSSS
            ZZZZZ.ZZZZ
            """.trimIndent(),
        ).toText(rows = Board.HEIGHT)
        return SavedGame(
            config = GameConfig(
                seed = 11L,
                startLevel = 2,
                dasMs = 120,
                arrMs = 30,
                lockDelayMs = 400,
                maxLockResets = 9,
                softDropFactor = 15,
                previewSize = 3,
            ),
            boardText = board,
            active = ActivePiece(PieceType.T, Rotation.RIGHT, 5, 7),
            hold = PieceType.S,
            holdAvailable = false,
            preview = listOf(PieceType.O, PieceType.Z, PieceType.J),
            bagRemaining = listOf(PieceType.L, PieceType.I),
            rngState = 123_456_789L,
            score = 12_345L,
            lines = 23,
            level = 4,
            combo = 8,
            backToBack = true,
            elapsedMs = 98_765L,
            gravityAccumulator = 0.625,
            lowestY = 6,
            lockTimerMs = 250,
            lockResets = 1,
        )
    }

    /**
     * Timed input script for both games in the behavioural tests: 60 ticks of moves, rotations and
     * soft drop, with a hard drop every 12 ticks (five in total, so the game stays PLAYING).
     */
    private val script: List<Pair<Long, List<Input>>> = List(60) { i ->
        val inputs = when (i % 12) {
            0 -> listOf(Input.RotateCw)
            1 -> listOf(Input.MoveLeftPressed, Input.MoveLeftReleased)
            2 -> listOf(Input.MoveRightPressed, Input.MoveRightReleased)
            3 -> listOf(Input.SoftDropPressed)
            4 -> listOf(Input.SoftDropReleased, Input.RotateCcw)
            5 -> listOf(Input.HardDrop)
            else -> emptyList()
        }
        50L to inputs
    }

    /** Ticks both games through [script] and asserts every tick result matches. Returns all events seen. */
    private fun assertSameTicks(expected: Game, actual: Game): List<GameEvent> {
        expected.resume()
        actual.resume()
        val events = mutableListOf<GameEvent>()
        for ((dt, inputs) in script) {
            val a = expected.tick(dt, inputs)
            val b = actual.tick(dt, inputs)
            assertEquals(a, b)
            events += a.events
        }
        return events
    }

    private fun TestScope.newStore(): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = backgroundScope,
        produceFile = { File(folder.root, "stackfall.preferences_pb") },
    )

    @Test
    fun playedGameRoundTripsThroughJsonUnchanged() {
        val saved = playedGame().save()
        assertTrue(saved.score > 0, "two hard drops should score")
        assertTrue(saved.boardText.any { it.isLetter() }, "the hard drops should leave a locked piece")
        assertEquals(saved, decodeSavedGame(encode(saved)))
    }

    @Test
    fun richSavedGameRoundTripsWithEveryFieldNonDefault() {
        val saved = richSaved()
        assertTrue(saved.combo > 0 && saved.level > 1 && saved.backToBack && !saved.holdAvailable)
        assertTrue(saved.boardText.lines().none { row -> row.none { it == '.' } }, "a saved board has no complete rows")
        assertNotNull(saved.hold)
        assertNotNull(saved.active)
        assertEquals(saved, decodeSavedGame(encode(saved)))
    }

    @Test
    fun dtoMappingAloneRoundTripsEveryField() {
        val saved = richSaved()
        assertEquals(saved, saved.toDto().toSavedGame())
    }

    @Test
    fun gameRestoredFromDecodedJsonContinuesLikeTheOriginal() {
        val original = playedGame()
        val saved = original.save()
        val restored = Game.restore(assertNotNull(decodeSavedGame(encode(saved))))

        val events = assertSameTicks(original, restored)

        assertEquals(GameStatus.PLAYING, original.status, "the script should not end the game")
        assertTrue(events.any { it is GameEvent.HardDropped }, "the script should hard drop")
    }

    @Test
    fun richSavedGameDecodedFromJsonContinuesLikeDirectRestore() {
        val direct = Game.restore(richSaved())
        val decoded = Game.restore(assertNotNull(decodeSavedGame(encode(richSaved()))))

        val events = assertSameTicks(direct, decoded)

        assertEquals(GameStatus.PLAYING, direct.status, "the script should not end the game")
        assertTrue(events.any { it is GameEvent.HardDropped }, "the script should hard drop")
        assertTrue(events.any { it is GameEvent.Rotated }, "the script should rotate")
    }

    @Test
    fun decodeReturnsNullForNullBlankAndUnparseableText() {
        assertNull(decodeSavedGame(null))
        assertNull(decodeSavedGame(""))
        assertNull(decodeSavedGame("   "))
        assertNull(decodeSavedGame("garbage"))
        assertNull(decodeSavedGame("{"))
    }

    @Test
    fun decodeReturnsNullForUnknownActivePieceType() {
        val dto = richSaved().toDto()
        val bad = dto.copy(active = dto.active!!.copy(type = "X"))
        assertNull(decodeSavedGame(json.encodeToString(bad)))
    }

    @Test
    fun decodeReturnsNullForBoardTextTheEngineRejects() {
        val dto = richSaved().toDto()
        val bad = dto.copy(boardText = dto.boardText.replaceFirst('.', '?'))
        assertNull(decodeSavedGame(json.encodeToString(bad)))
    }

    @Test
    fun decodeReturnsNullForPreviewSizeTheEngineRejects() {
        val dto = richSaved().toDto()
        val bad = dto.copy(config = dto.config.copy(previewSize = 0))
        assertNull(decodeSavedGame(json.encodeToString(bad)))
    }

    @Test
    fun decodeReturnsNullForEmptyPreview() {
        val dto = richSaved().toDto()
        val bad = dto.copy(preview = emptyList())
        assertNull(decodeSavedGame(json.encodeToString(bad)))
    }

    @Test
    fun decodeIgnoresUnknownKeys() {
        val withExtra = encode(richSaved()).replaceFirst("{", "{\"futureField\":123,")
        assertEquals(richSaved(), decodeSavedGame(withExtra))
    }

    @Test
    fun freshStoreHasNoSavedGame() = runTest {
        val repository = SavedGameRepository(newStore())
        assertFalse(repository.hasSavedGame.first())
        assertNull(repository.load())
    }

    @Test
    fun saveWritesJsonUnderSavedGameKeyAndLoadReturnsIt() = runTest {
        val store = newStore()
        val repository = SavedGameRepository(store)
        val saved = richSaved()

        repository.save(saved)

        assertTrue(repository.hasSavedGame.first())
        assertEquals(saved, repository.load())
        val raw = store.data.first()[stringPreferencesKey("saved_game")]
        assertEquals(saved, decodeSavedGame(raw))
    }

    @Test
    fun saveReplacesThePreviousSavedGame() = runTest {
        val repository = SavedGameRepository(newStore())
        repository.save(playedGame().save())
        repository.save(richSaved())
        assertEquals(richSaved(), repository.load())
    }

    @Test
    fun clearRemovesTheSavedGame() = runTest {
        val store = newStore()
        val repository = SavedGameRepository(store)
        repository.save(richSaved())

        repository.clear()

        assertNull(store.data.first()[stringPreferencesKey("saved_game")], "the key should be removed, not blanked")
        assertFalse(repository.hasSavedGame.first())
        assertNull(repository.load())
    }

    @Test
    fun valueOfWrongTypeUnderSavedGameKeyCountsAsNoSavedGame() = runTest {
        val store = newStore()
        store.edit { it[intPreferencesKey("saved_game")] = 5 }
        val repository = SavedGameRepository(store)

        assertFalse(repository.hasSavedGame.first())
        assertNull(repository.load())
    }

    @Test
    fun unreadableFileCountsAsNoSavedGame() = runTest {
        val unreadable = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("disk unreadable") }

            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                throw IOException("disk unreadable")
        }
        val repository = SavedGameRepository(unreadable)

        assertFalse(repository.hasSavedGame.first())
        assertNull(repository.load())
    }

    @Test
    fun unexpectedReadFailureIsNotSwallowed() = runTest {
        val broken = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IllegalStateException("broken store") }

            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                throw IllegalStateException("broken store")
        }
        val repository = SavedGameRepository(broken)

        assertFailsWith<IllegalStateException> { repository.hasSavedGame.first() }
        assertFailsWith<IllegalStateException> { repository.load() }
    }

    @Test
    fun corruptFileOnDiskCountsAsNoSavedGame() = runTest {
        File(folder.root, "stackfall.preferences_pb").writeBytes(byteArrayOf(0x7f, 0x00, 0x13, 0x55, 0x01))
        val repository = SavedGameRepository(newStore())

        assertFalse(repository.hasSavedGame.first())
        assertNull(repository.load())
    }

    @Test
    fun garbageUnderSavedGameKeyCountsAsNoSavedGame() = runTest {
        val store = newStore()
        store.edit { it[stringPreferencesKey("saved_game")] = "garbage" }
        val repository = SavedGameRepository(store)

        assertFalse(repository.hasSavedGame.first())
        assertNull(repository.load())
    }

    /** The 40 lines of [richSaved]'s board, top row first, written out for the golden JSON. */
    private fun richBoardJsonLiteral(): String =
        (List(33) { ".........." } + listOf("......L...", "ZZZ.ZZZ...", "JJJJ.JJJ..", "OOOOOOO.OO", "IIIIIIIII.", "SSSSS.SSSS", "ZZZZZ.ZZZZ"))
            .joinToString("\\n")

    /**
     * The on-disk format written by released versions, spelled out by hand. If a DTO field is
     * renamed this stops decoding and the test fails, instead of silently dropping every save.
     */
    private fun goldenJson(): String = """
        {
          "config": {
            "seed": 11, "startLevel": 2, "dasMs": 120, "arrMs": 30, "lockDelayMs": 400,
            "maxLockResets": 9, "softDropFactor": 15, "previewSize": 3
          },
          "boardText": "${richBoardJsonLiteral()}",
          "active": {"type": "T", "rotation": "RIGHT", "x": 5, "y": 7},
          "hold": "S",
          "holdAvailable": false,
          "preview": ["O", "Z", "J"],
          "bagRemaining": ["L", "I"],
          "rngState": 123456789,
          "score": 12345,
          "lines": 23,
          "level": 4,
          "combo": 8,
          "backToBack": true,
          "elapsedMs": 98765,
          "gravityAccumulator": 0.625,
          "lowestY": 6,
          "lockTimerMs": 250,
          "lockResets": 1
        }
    """.trimIndent()

    @Test
    fun goldenJsonStringDecodesToTheExpectedGame() {
        assertEquals(richSaved(), decodeSavedGame(goldenJson()))
    }

    @Test
    fun goldenJsonWithActiveSetToNullIsRejected() {
        val noActive = goldenJson().replace(Regex("\"active\": \\{[^}]*\\}"), "\"active\": null")
        assertNull(decodeSavedGame(noActive))
    }

    @Test
    fun encodedJsonHasExactlyTheSchemaKeys() {
        val root = Json.parseToJsonElement(encode(richSaved())).jsonObject

        assertEquals(
            setOf(
                "config", "boardText", "active", "hold", "holdAvailable", "preview", "bagRemaining",
                "rngState", "score", "lines", "level", "combo", "backToBack", "elapsedMs",
                "gravityAccumulator", "lowestY", "lockTimerMs", "lockResets",
            ),
            root.keys,
        )
        assertEquals(
            setOf(
                "seed", "startLevel", "dasMs", "arrMs", "lockDelayMs", "maxLockResets", "softDropFactor",
                "previewSize",
            ),
            root.getValue("config").jsonObject.keys,
        )
        val active: JsonObject = root.getValue("active").jsonObject
        assertEquals(setOf("type", "rotation", "x", "y"), active.keys)
        assertEquals("T", active.getValue("type").jsonPrimitive.content)
        assertEquals("RIGHT", active.getValue("rotation").jsonPrimitive.content)
        assertEquals("S", root.getValue("hold").jsonPrimitive.content)
        val preview: JsonArray = root.getValue("preview").jsonArray
        assertEquals(listOf("O", "Z", "J"), preview.map { it.jsonPrimitive.content })
        assertEquals(listOf("L", "I"), root.getValue("bagRemaining").jsonArray.map { it.jsonPrimitive.content })
    }

    private fun assertDecodeRejects(change: (SavedGameDto) -> SavedGameDto) {
        assertNull(decodeSavedGame(json.encodeToString(change(richSaved().toDto()))))
    }

    @Test
    fun decodeRejectsAPlayingGameWithNoActivePiece() = assertDecodeRejects { it.copy(active = null) }

    @Test
    fun decodeRejectsAnActivePieceOutsideTheBoard() =
        assertDecodeRejects { it.copy(active = it.active!!.copy(x = -5)) }

    @Test
    fun decodeRejectsAnActivePieceOverlappingTheBoard() {
        val dto = richSaved().toDto()
        val piece = dto.active!!
        // The T piece (RIGHT at 5, 7) occupies column 6, row 8 among others: fill the cell at its box origin.
        val cell = richSaved().active!!.cells().first()
        val lines = dto.boardText.lines().toMutableList()
        val row = Board.HEIGHT - 1 - cell.y
        lines[row] = lines[row].replaceRange(cell.x, cell.x + 1, "I")
        assertNull(decodeSavedGame(json.encodeToString(dto.copy(boardText = lines.joinToString("\n"), active = piece))))
    }

    @Test
    fun decodeRejectsALevelBelowOne() = assertDecodeRejects { it.copy(level = 0) }

    @Test
    fun decodeRejectsNegativeLines() = assertDecodeRejects { it.copy(lines = -1) }

    @Test
    fun decodeRejectsNegativeScore() = assertDecodeRejects { it.copy(score = -1) }

    @Test
    fun decodeRejectsAComboBelowMinusOne() = assertDecodeRejects { it.copy(combo = -2) }

    @Test
    fun decodeRejectsNegativeLockResets() = assertDecodeRejects { it.copy(lockResets = -1) }

    @Test
    fun decodeRejectsANegativeLockTimer() = assertDecodeRejects { it.copy(lockTimerMs = -1) }

    @Test
    fun decodeRejectsANegativeGravityAccumulator() = assertDecodeRejects { it.copy(gravityAccumulator = -0.1) }

    @Test
    fun decodeRejectsNaNGravityAccumulator() {
        val nan = encode(richSaved()).replace("0.625", "NaN")
        assertNull(decodeSavedGame(nan))
    }

    @Test
    fun decodeRejectsNegativeElapsedTime() = assertDecodeRejects { it.copy(elapsedMs = -1) }

    @Test
    fun decodeRejectsAnUnknownRotationName() =
        assertDecodeRejects { it.copy(active = it.active!!.copy(rotation = "UP")) }

    @Test
    fun decodeRejectsAFullBagWithADuplicate() =
        assertDecodeRejects { it.copy(bagRemaining = listOf("L", "L")) }

    @Test
    fun decodeAcceptsEveryRangedFieldAtItsLimit() {
        val atLimits = richSaved().toDto().copy(
            level = 1, lines = 0, score = 0, combo = -1, lockResets = 0, lockTimerMs = 0,
            gravityAccumulator = 0.0, elapsedMs = 0,
        )
        assertNotNull(decodeSavedGame(json.encodeToString(atLimits)))
    }

    @Test
    fun savedGameWithEveryEngineLimitStillRestores() {
        val allTypes = PieceType.entries
        assertEquals(7, allTypes.size)
        for (previewSize in listOf(1, 7)) {
            for (bag in listOf(emptyList(), allTypes)) {
                val saved = richSaved().copy(
                    config = richSaved().config.copy(previewSize = previewSize),
                    preview = allTypes.take(previewSize),
                    bagRemaining = bag,
                )
                val decoded = assertNotNull(decodeSavedGame(encode(saved)), "preview $previewSize, bag ${bag.size}")
                assertEquals(saved, decoded)
                val game = Game.restore(decoded)
                assertEquals(previewSize, game.snapshot().next.size)
                game.resume()
                game.tick(2000, listOf(Input.HardDrop))
            }
        }
    }
}
