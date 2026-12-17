package dev.stackfall.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class HighScoreTest {

    private fun score(value: Long, epoch: Long = 1L) =
        HighScore(score = value, level = 1, lines = 0, epochMillis = epoch)

    /** Ten scores 1000, 900, ..., 100 in descending order, with distinct epochs. */
    private fun tenScores(): List<HighScore> =
        (10 downTo 1).map { score(it * 100L, epoch = it.toLong()) }

    @Test
    fun insertIntoEmptyListRanksFirst() {
        val new = score(500)

        val (list, rank) = insertScore(emptyList(), new)

        assertEquals(listOf(new), list)
        assertEquals(1, rank)
    }

    @Test
    fun zeroScoreIsRejected() {
        val current = listOf(score(300))

        val (list, rank) = insertScore(current, score(0))

        assertNull(rank)
        assertEquals(current, list)
    }

    @Test
    fun negativeScoreIsRejected() {
        val current = listOf(score(300))

        val (list, rank) = insertScore(current, score(-5))

        assertNull(rank)
        assertEquals(current, list)
    }

    @Test
    fun scoreBelowTenthPlaceIsNotInserted() {
        val current = tenScores()

        val (list, rank) = insertScore(current, score(50))

        assertNull(rank)
        assertEquals(current, list)
    }

    @Test
    fun scoreInsideTopTenDropsTheLastEntry() {
        val (list, rank) = insertScore(tenScores(), score(550))

        assertEquals(6, rank)
        assertEquals(10, list.size)
        assertEquals(listOf(1000L, 900L, 800L, 700L, 600L, 550L, 500L, 400L, 300L, 200L), list.map { it.score })
    }

    @Test
    fun newBestScoreRanksFirstAndDropsTheLowest() {
        val (list, rank) = insertScore(tenScores(), score(1100))

        assertEquals(1, rank)
        assertEquals(10, list.size)
        assertEquals(listOf(1100L, 1000L, 900L, 800L, 700L, 600L, 500L, 400L, 300L, 200L), list.map { it.score })
    }

    @Test
    fun tieWithLaterExistingEpochRanksNewAfterExisting() {
        val existing = score(500, epoch = 1)
        val new = score(500, epoch = 2)

        val (list, rank) = insertScore(listOf(existing), new)

        assertEquals(2, rank)
        assertSame(existing, list[0])
        assertSame(new, list[1])
    }

    @Test
    fun tieWithEarlierExistingEpochRanksNewFirst() {
        val existing = score(500, epoch = 2)
        val new = score(500, epoch = 1)

        val (list, rank) = insertScore(listOf(existing), new)

        assertEquals(1, rank)
        assertSame(new, list[0])
        assertSame(existing, list[1])
    }

    @Test
    fun rankRefersToNewEntryWhenAnEqualValueAlreadyExists() {
        val twin = score(500, epoch = 1)
        val new = score(500, epoch = 1)

        val (list, rank) = insertScore(listOf(twin), new)

        assertEquals(2, rank)
        assertSame(twin, list[0])
        assertSame(new, list[1])
    }

    @Test
    fun decodeScoresRoundTripsAnEncodedList() {
        val scores = listOf(score(900, epoch = 7), score(100, epoch = 3))
        val text = Json.encodeToString(ListSerializer(HighScore.serializer()), scores)

        assertEquals(scores, decodeScores(text))
    }

    @Test
    fun decodeScoresReturnsEmptyForNull() {
        assertEquals(emptyList(), decodeScores(null))
    }

    @Test
    fun decodeScoresReturnsEmptyForEmptyString() {
        assertEquals(emptyList(), decodeScores(""))
    }

    @Test
    fun decodeScoresReturnsEmptyForBlankString() {
        assertEquals(emptyList(), decodeScores("   "))
    }

    @Test
    fun decodeScoresReturnsEmptyForUnparseableText() {
        assertEquals(emptyList(), decodeScores("not json"))
    }

    @Test
    fun decodeScoresIgnoresUnknownKeys() {
        val text = "[{\"score\":5,\"level\":1,\"lines\":0,\"epochMillis\":3,\"extra\":true}]"

        assertEquals(listOf(HighScore(score = 5, level = 1, lines = 0, epochMillis = 3)), decodeScores(text))
    }

    @Test
    fun maxScoresIsTen() {
        assertEquals(10, MAX_SCORES)
    }

    @Test
    fun encodedHighScoreHasSpecFieldNames() {
        val text = Json.encodeToString(HighScore.serializer(), HighScore(score = 11, level = 2, lines = 3, epochMillis = 44))

        val root = Json.parseToJsonElement(text).jsonObject

        assertEquals(setOf("score", "level", "lines", "epochMillis"), root.keys)
        assertEquals("11", root.getValue("score").jsonPrimitive.content)
        assertEquals("2", root.getValue("level").jsonPrimitive.content)
        assertEquals("3", root.getValue("lines").jsonPrimitive.content)
        assertEquals("44", root.getValue("epochMillis").jsonPrimitive.content)
    }

    @Test
    fun goldenHighScoreJsonDecodesToTheExpectedScores() {
        val text = "[{\"score\":11,\"level\":2,\"lines\":3,\"epochMillis\":44}]"

        assertEquals(listOf(HighScore(score = 11, level = 2, lines = 3, epochMillis = 44)), decodeScores(text))
    }
}
