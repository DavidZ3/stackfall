package dev.stackfall.game

import dev.stackfall.engine.ActivePiece
import dev.stackfall.engine.GameConfig
import dev.stackfall.engine.GameStatus
import dev.stackfall.engine.Input
import dev.stackfall.engine.PieceType
import dev.stackfall.engine.Rotation
import kotlin.test.Test
import kotlin.test.assertEquals

class GameViewModelTest {

    private fun newViewModel() = GameViewModel { GameConfig(seed = 42) }

    @Test
    fun stateIsReadyBeforeStart() {
        val vm = newViewModel()
        assertEquals(GameStatus.READY, vm.state.value.status)
    }

    @Test
    fun startSpawnsFirstPieceAtSpawnPosition() {
        val vm = newViewModel()
        vm.start()
        assertEquals(GameStatus.PLAYING, vm.state.value.status)
        assertEquals(ActivePiece(PieceType.I, Rotation.SPAWN, 3, 17), vm.state.value.active)
    }

    @Test
    fun tenHundredMillisecondFramesFallOneRowPerSecond() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        for (k in 1..10) vm.advanceFrame(k * 100_000_000L)
        assertEquals(16, vm.state.value.active?.y)
        assertEquals(1000L, vm.state.value.elapsedMs)
    }

    @Test
    fun longFrameIsClampedToOneHundredMilliseconds() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        vm.advanceFrame(5_000_000_000L)
        assertEquals(100L, vm.state.value.elapsedMs)
    }

    @Test
    fun subMillisecondRemainderCarriesOverToNextFrame() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        vm.advanceFrame(16_500_000L)
        assertEquals(16L, vm.state.value.elapsedMs)
        vm.advanceFrame(33_000_000L)
        assertEquals(33L, vm.state.value.elapsedMs)
    }

    @Test
    fun inputIsAppliedOnTheNextFrame() {
        val vm = newViewModel()
        vm.start()
        vm.onInput(Input.HardDrop)
        vm.advanceFrame(0)
        vm.advanceFrame(16_000_000L)
        assertEquals(38L, vm.state.value.score)
        assertEquals(PieceType.O, vm.state.value.active?.type)
    }

    @Test
    fun pauseStopsTimeUntilResume() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        vm.advanceFrame(100_000_000L)
        assertEquals(100L, vm.state.value.elapsedMs)

        vm.pause()
        assertEquals(GameStatus.PAUSED, vm.state.value.status)
        vm.advanceFrame(200_000_000L)
        assertEquals(100L, vm.state.value.elapsedMs)

        vm.resume()
        assertEquals(GameStatus.PLAYING, vm.state.value.status)
    }

    @Test
    fun restartAfterHardDropResetsScoreAndPlays() {
        val vm = newViewModel()
        vm.start()
        vm.onInput(Input.HardDrop)
        vm.advanceFrame(0)
        vm.advanceFrame(16_000_000L)
        assertEquals(38L, vm.state.value.score)

        vm.restart()
        assertEquals(0L, vm.state.value.score)
        assertEquals(GameStatus.PLAYING, vm.state.value.status)
    }

    @Test
    fun restartDropsInputsQueuedForThePreviousGame() {
        val vm = newViewModel()
        vm.start()
        vm.onInput(Input.HardDrop)
        vm.restart()
        vm.advanceFrame(0)
        vm.advanceFrame(16_000_000L)
        assertEquals(0L, vm.state.value.score)
        assertEquals(PieceType.I, vm.state.value.active?.type)
    }
}
