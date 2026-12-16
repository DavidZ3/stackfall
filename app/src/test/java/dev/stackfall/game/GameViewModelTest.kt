package dev.stackfall.game

import androidx.compose.runtime.BroadcastFrameClock
import dev.stackfall.engine.ActivePiece
import dev.stackfall.engine.GameConfig
import dev.stackfall.engine.GameEvent
import dev.stackfall.engine.GameStatus
import dev.stackfall.engine.Input
import dev.stackfall.engine.PieceType
import dev.stackfall.engine.Rotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class GameViewModelTest {

    private fun newViewModel() = GameViewModel { GameConfig(seed = 42) }

    /** Collects [GameViewModel.events] into the returned list. Must be called before the events are emitted. */
    private fun TestScope.collectEvents(vm: GameViewModel): MutableList<GameEvent> {
        val received = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.events.collect { received.add(it) }
        }
        return received
    }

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
    fun clampedFrameDropsTheRemainderInsteadOfCarryingIt() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        vm.advanceFrame(5_000_900_000L)
        assertEquals(100L, vm.state.value.elapsedMs)
        vm.advanceFrame(5_017_000_000L)
        assertEquals(116L, vm.state.value.elapsedMs)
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
    fun inputIsAppliedOnlyOnceAcrossFrames() {
        val vm = newViewModel()
        vm.start()
        vm.onInput(Input.HardDrop)
        vm.advanceFrame(0)
        vm.advanceFrame(16_000_000L)
        vm.advanceFrame(32_000_000L)
        assertEquals(38L, vm.state.value.score)
    }

    @Test
    fun inputsAreAppliedInTheOrderTheyWereQueued() {
        val vm = newViewModel()
        vm.start()
        vm.onInput(Input.MoveLeftPressed)
        vm.onInput(Input.HardDrop)
        vm.advanceFrame(0)
        vm.advanceFrame(16_000_000L)
        assertEquals(PieceType.I, vm.state.value.board[2, 0])
        assertEquals(null, vm.state.value.board[6, 0])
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

    @Test
    fun restartKeepsTheFrameClockRunning() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        vm.advanceFrame(100_500_000L)
        vm.restart()
        vm.advanceFrame(200_000_000L)
        assertEquals(100L, vm.state.value.elapsedMs)
    }

    @Test
    fun secondStartIsANoOp() {
        val vm = newViewModel()
        vm.start()
        vm.advanceFrame(0)
        vm.advanceFrame(100_000_000L)
        val before = vm.state.value
        vm.start()
        assertEquals(GameStatus.PLAYING, vm.state.value.status)
        assertEquals(before, vm.state.value)
    }

    @Test
    fun startEmitsTheSpawnEventAndRestartEmitsItAgain() = runTest {
        val vm = newViewModel()
        val received = collectEvents(vm)
        vm.start()
        assertEquals(listOf<GameEvent>(GameEvent.Spawned(PieceType.I)), received)
        vm.restart()
        assertEquals(listOf<GameEvent>(GameEvent.Spawned(PieceType.I), GameEvent.Spawned(PieceType.I)), received)
    }

    @Test
    fun hardDropFrameEmitsDropLockAndSpawnInOrder() = runTest {
        val vm = newViewModel()
        val received = collectEvents(vm)
        vm.start()
        received.clear()
        vm.onInput(Input.HardDrop)
        vm.advanceFrame(0)
        vm.advanceFrame(16_000_000L)
        assertEquals(GameEvent.HardDropped(19), received[0])
        assertEquals(
            listOf(GameEvent.HardDropped::class, GameEvent.PieceLocked::class, GameEvent.Spawned::class),
            received.map { it::class },
        )
        assertEquals(GameEvent.Spawned(PieceType.O), received.last())
    }

    @Test
    fun runFrameLoopStartsWithAFreshClockEachLaunch() = runTest {
        val vm = newViewModel()
        vm.start()
        val clock = BroadcastFrameClock()

        var loop = launch(clock) { vm.runFrameLoop() }
        runCurrent()
        clock.sendFrame(0L)
        runCurrent()
        clock.sendFrame(100_000_000L)
        runCurrent()
        assertEquals(100L, vm.state.value.elapsedMs)
        loop.cancel()
        runCurrent()

        loop = launch(clock) { vm.runFrameLoop() }
        runCurrent()
        clock.sendFrame(5_000_000_000L)
        runCurrent()
        assertEquals(100L, vm.state.value.elapsedMs)
        loop.cancel()
    }
}
