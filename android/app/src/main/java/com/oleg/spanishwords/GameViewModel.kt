package com.oleg.spanishwords

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oleg.spanishwords.game.GameEngine
import com.oleg.spanishwords.game.GameState
import com.oleg.spanishwords.game.Side
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val speaker = Speaker(app)
    private val engine: GameEngine = GameEngine(
        store = PrefsProgressStore(app, viewModelScope),
        speak = speaker::speak,
        now = System::currentTimeMillis,
        schedule = { delayMs, action ->
            viewModelScope.launch {
                delay(delayMs)
                action()
            }
        },
        onChange = { state = it },
    )

    var state: GameState by mutableStateOf(engine.state)
        private set

    fun reload() = engine.reload()
    fun tap(side: Side, id: String) = engine.tap(side, id)
    fun speakWord(id: String) = engine.speakWord(id)

    override fun onCleared() = speaker.shutdown()
}
