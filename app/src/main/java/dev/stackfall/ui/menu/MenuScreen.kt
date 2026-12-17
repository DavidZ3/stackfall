package dev.stackfall.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.stackfall.ui.theme.DuskPalette

/** The main menu shown at launch: Play, High scores and Settings. See APP.md section 11. */
@Composable
fun MenuScreen(onPlay: () -> Unit, onScores: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DuskPalette.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Stackfall", color = DuskPalette.accent, fontSize = 40.sp)
        Spacer(Modifier.height(32.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = onPlay, modifier = Modifier.width(240.dp)) { Text("Play") }
            Button(onClick = onScores, modifier = Modifier.width(240.dp)) { Text("High scores") }
            Button(onClick = onSettings, modifier = Modifier.width(240.dp)) { Text("Settings") }
        }
    }
}
