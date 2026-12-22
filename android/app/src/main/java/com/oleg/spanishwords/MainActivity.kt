package com.oleg.spanishwords

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val game: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            GameScreen(game.state, onTap = game::tap, onSpeak = game::speakWord)
        }
    }

    /** Як у v2.2: щоразу, коли застосунок стає видимим, прогрес перечитується і починається новий раунд. */
    override fun onStart() {
        super.onStart()
        game.reload()
    }
}
