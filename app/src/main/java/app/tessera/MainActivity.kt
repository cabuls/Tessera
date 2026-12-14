package app.tessera

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.tessera.ui.App

class MainActivity : ComponentActivity() {
    private val game: Game by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App(game) }
    }

    // Pause the timer while the app is out of sight, and save the puzzle on the way out.
    override fun onStart() { super.onStart(); game.setVisible(true) }
    override fun onPause() { game.saveGame(); super.onPause() }
    override fun onStop() { game.setVisible(false); super.onStop() }
}
