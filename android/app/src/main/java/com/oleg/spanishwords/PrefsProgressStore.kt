package com.oleg.spanishwords

import android.content.Context
import com.oleg.spanishwords.game.Progress
import com.oleg.spanishwords.game.ProgressJson
import com.oleg.spanishwords.game.ProgressStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Прогрес у SharedPreferences. Один робочий потік тримає порядок: читання ніколи не випереджає запис. */
class PrefsProgressStore(context: Context, private val scope: CoroutineScope) : ProgressStore {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)
    private val io = Dispatchers.IO.limitedParallelism(1)

    override fun load(onLoaded: (Progress) -> Unit) {
        scope.launch {
            onLoaded(withContext(io) { ProgressJson.decode(prefs.getString(KEY, null)) })
        }
    }

    override fun save(progress: Progress, onSaved: (Boolean) -> Unit) {
        scope.launch {
            onSaved(withContext(io) { prefs.edit().putString(KEY, ProgressJson.encode(progress)).commit() })
        }
    }

    private companion object {
        const val KEY = "esp_progress"
    }
}
