package dev.stackfall.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.stackfall.engine.GameEvent
import dev.stackfall.engine.GameStatus
import dev.stackfall.feedback.Music
import dev.stackfall.input.gameGestures
import dev.stackfall.ui.theme.DuskPalette
import dev.stackfall.ui.theme.Palette

/** The game screen in portrait layout. See APP.md section 6. */
@Composable
fun GameScreen(viewModel: GameViewModel = viewModel(), palette: Palette = DuskPalette) {
    val snapshot by viewModel.state.collectAsStateWithLifecycle()
    var cellPx by remember { mutableFloatStateOf(0f) }
    var lineFlash by remember { mutableStateOf<LineFlash?>(null) }
    val context = LocalContext.current
    val music = remember { Music(context.applicationContext) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()

    DisposableEffect(music) {
        onDispose { music.release() }
    }

    LaunchedEffect(snapshot.status, lifecycleState) {
        music.update(snapshot.status, lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
    }

    LaunchedEffect(viewModel) {
        viewModel.start()
        viewModel.runFrameLoop()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is GameEvent.LinesCleared) {
                lineFlash = lineFlashFor(event.rows, System.nanoTime())
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(palette.background)
                .safeDrawingPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Hud(
                score = snapshot.score,
                level = snapshot.level,
                lines = snapshot.lines,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(GESTURE_AREA_TAG)
                    .gameGestures(cellPx, viewModel::onInput),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Column(Modifier.width(SIDE_COLUMN_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("HOLD", color = palette.textMuted, fontSize = 12.sp)
                    PiecePreview(
                        type = snapshot.hold,
                        palette = palette,
                        dimmed = !snapshot.holdAvailable,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    )
                }
                Playfield(
                    snapshot = { snapshot },
                    palette = palette,
                    flash = { lineFlash },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .aspectRatio(0.5f, matchHeightConstraintsFirst = true)
                        .onSizeChanged { cellPx = it.width / 10f },
                )
                Column(Modifier.width(SIDE_COLUMN_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NEXT", color = palette.textMuted, fontSize = 12.sp)
                    repeat(NEXT_PREVIEW_COUNT) { index ->
                        PiecePreview(
                            type = snapshot.next.getOrNull(index),
                            palette = palette,
                            dimmed = false,
                            modifier = Modifier
                                .fillMaxWidth(if (index == 0) 1f else 0.7f)
                                .aspectRatio(1f),
                        )
                    }
                }
            }
            ControlButtons(
                onInput = viewModel::onInput,
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
            )
        }

        if (snapshot.status == GameStatus.GAME_OVER) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Game over", color = palette.text, fontSize = 28.sp)
                    Button(onClick = { viewModel.restart() }) { Text("Play again") }
                }
            }
        }
    }
}

private const val NEXT_PREVIEW_COUNT = 5
private val SIDE_COLUMN_WIDTH = 56.dp

/** Test tag of the middle Row, the gesture area (hold column, well, next column). */
internal const val GESTURE_AREA_TAG = "gestureArea"
