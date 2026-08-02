package de.aetherbruch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.aetherbruch.ui.AetherbruchApp
import de.aetherbruch.ui.theme.AetherbruchTheme
import de.aetherbruch.ui.theme.Farben

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AetherbruchTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Farben.Tiefschwarz)
                        .windowInsetsPadding(WindowInsets.systemBars),
                    color = Farben.Tiefschwarz,
                ) {
                    AetherbruchApp()
                }
            }
        }
    }
}
