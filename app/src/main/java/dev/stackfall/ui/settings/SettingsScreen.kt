package dev.stackfall.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.stackfall.ui.theme.DuskPalette

/** Placeholder for the settings screen; the real screen is built by a later issue. */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DuskPalette.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Settings", color = DuskPalette.text)
        TextButton(onClick = onBack) { Text("Back") }
    }
}
