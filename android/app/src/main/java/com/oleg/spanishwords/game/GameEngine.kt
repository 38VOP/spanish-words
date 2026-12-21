package com.oleg.spanishwords.game

import kotlin.math.roundToInt

const val MASTER_THRESHOLD = 10
const val REVIEW_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000
const val ROUND_SIZE = 5

data class WordProgress(val correct: Int = 0, val wrong: Int = 0, val lastReview: Long? = null)

typealias Progress = Map<String, WordProgress>

enum class Side { LEFT, RIGHT }
enum class Flash { NONE, GOOD, BAD }
enum class SaveStatus { NONE, SAVING, SAVED, ERROR }

/** П'ять пар на екрані: зліва українською, справа іспанською, кожен стовпчик перемішаний окремо. */
data class Round(val left: List<Word>, val right: List<Word>)

/** Стиль фону або рамки картки. */
enum class Look { NORMAL, SELECTED, WRONG, MATCHED }
data class CardLook(val background: Look, val border: Look)

data class GameState(
    val round: Round,
    val loaded: Boolean = false,
    val progress: Progress = emptyMap(),
    val selectedLeft: String? = null,
    val selectedRight: String? = null,
    val matched: List<String> = emptyList(),
    val wrong: List<String> = emptyList(),
    val sessionCorrect: Int = 0,
    val sessionWrong: Int = 0,
    val flash: Flash = Flash.NONE,
    val saveStatus: SaveStatus = SaveStatus.NONE,
) {
    val mastered: Int get() = ALL_WORDS.count { (progress[it.uk]?.correct ?: 0) >= MASTER_THRESHOLD }

    val accuracy: Int
        get() {
            val total = sessionCorrect + sessionWrong
            return if (total > 0) (sessionCorrect.toDouble() / total * 100).roundToInt() else 100
        }

    val roundFraction: Float get() = matched.size.toFloat() / round.left.size

    fun look(side: Side, id: String): CardLook {
        val isMatched = id in matched
        val isWrong = id in wrong
        val isSelected = id == if (side == Side.LEFT) selectedLeft else selectedRight
        return CardLook(
            background = when {
                isMatched -> Look.MATCHED
                isWrong -> Look.WRONG
                isSelected -> Look.SELECTED
                else -> Look.NORMAL
            },
            border = when {
                isSelected -> Look.SELECTED
                isWrong -> Look.WRONG
                isMatched -> Look.MATCHED
                else -> Look.NORMAL
            },
        )
    }
}

/** Слова в грі: ще не вивчені, а також вивчені, для яких минуло 7 днів. */
fun activeWords(progress: Progress, now: Long): List<Word> = ALL_WORDS.filter { word ->
    val p = progress[word.uk]
    p == null || p.correct < MASTER_THRESHOLD || now - (p.lastReview ?: 0) >= REVIEW_INTERVAL_MS
}

/** Якщо активних слів менше п'яти, раунд набирається з усього словника. */
fun roundPool(active: List<Word>): List<Word> = if (active.size >= ROUND_SIZE) active else ALL_WORDS

fun randomRound(pool: List<Word>): Round {
    val picked = pool.shuffled().take(ROUND_SIZE)
    return Round(left = picked.shuffled(), right = picked.shuffled())
}

/** Сховище прогресу. Операції виконуються по черзі; відповідь приходить у потік гри. */
interface ProgressStore {
    fun load(onLoaded: (Progress) -> Unit)
    fun save(progress: Progress, onSaved: (Boolean) -> Unit)
}

/**
 * Логіка гри v2.2 без жодної залежності від Android: екран, голос, сховище і таймери приходять ззовні.
 * Усі виклики мають іти з одного потоку.
 */
class GameEngine(
    private val store: ProgressStore,
    private val speak: (String) -> Unit,
    private val now: () -> Long,
    private val schedule: (delayMs: Long, action: () -> Unit) -> Unit,
    private val newRound: (pool: List<Word>) -> Round = ::randomRound,
    private val onChange: (GameState) -> Unit = {},
) {
    var state = GameState(round = Round(emptyList(), emptyList()))
        private set(value) {
            field = value
            onChange(value)
        }

    /** Перший запуск і кожне повернення в застосунок: прочитати прогрес і почати новий раунд. */
    fun reload() = store.load { progress ->
        state = state.copy(
            loaded = true,
            progress = progress,
            round = nextRound(progress),
            matched = emptyList(),
            selectedLeft = null,
            selectedRight = null,
        )
    }

    fun tap(side: Side, id: String) {
        if (id in state.matched) return
        val current = if (side == Side.LEFT) state.selectedLeft else state.selectedRight
        if (current == id) return
        state = if (side == Side.LEFT) state.copy(selectedLeft = id) else state.copy(selectedRight = id)

        val left = state.selectedLeft ?: return
        val right = state.selectedRight ?: return
        if (left == right) onMatch(left) else onMistake(left, right)
    }

    fun speakWord(id: String) {
        ALL_WORDS.find { it.uk == id }?.let { speak(it.es) }
    }

    private fun onMatch(id: String) {
        speakWord(id)
        val previous = state.progress[id] ?: WordProgress()
        val correct = previous.correct + 1
        state = state.copy(
            matched = state.matched + id,
            sessionCorrect = state.sessionCorrect + 1,
            flash = Flash.GOOD,
            selectedLeft = null,
            selectedRight = null,
        )
        updateProgress(
            id,
            previous.copy(
                correct = correct,
                lastReview = if (correct >= MASTER_THRESHOLD) now() else previous.lastReview,
            ),
        )
        schedule(400) { state = state.copy(flash = Flash.NONE) }

        if (state.matched.size == state.round.left.size) {
            schedule(600) {
                state = state.copy(
                    round = nextRound(state.progress),
                    matched = emptyList(),
                    selectedLeft = null,
                    selectedRight = null,
                )
            }
        }
    }

    /** Як у v2.2: помилка додається слову зліва, а лічильник правильних відповідей не скидається. */
    private fun onMistake(left: String, right: String) {
        val previous = state.progress[left] ?: WordProgress()
        state = state.copy(
            wrong = listOf(left, right),
            sessionWrong = state.sessionWrong + 1,
            flash = Flash.BAD,
        )
        updateProgress(left, previous.copy(wrong = previous.wrong + 1))
        schedule(700) {
            state = state.copy(wrong = emptyList(), selectedLeft = null, selectedRight = null, flash = Flash.NONE)
        }
    }

    private fun updateProgress(id: String, value: WordProgress) {
        val updated = state.progress + (id to value)
        state = state.copy(progress = updated, saveStatus = SaveStatus.SAVING)
        store.save(updated) { ok ->
            state = state.copy(saveStatus = if (ok) SaveStatus.SAVED else SaveStatus.ERROR)
            schedule(1500) { state = state.copy(saveStatus = SaveStatus.NONE) }
        }
    }

    private fun nextRound(progress: Progress) = newRound(roundPool(activeWords(progress, now())))
}
