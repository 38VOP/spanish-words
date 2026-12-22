package com.oleg.spanishwords.game

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Звірка з v2.2. Файл v22-trace.json записано з живої v2.2 (index.html у браузері):
 * дії гравця, вигляд екрана після кожної дії і збережений прогрес. Тут ті самі дії проходять через Kotlin.
 */
class V22TraceTest {
    private val trace = JSONObject(javaClass.getResource("/v22-trace.json")!!.readText())

    @Test
    fun `словник збігається з v2_2`() {
        val expected = trace.getJSONArray("words").list<JSONArray>().map { Word(it.getString(0), it.getString(1)) }
        assertEquals(expected, ALL_WORDS)
    }

    @Test
    fun `кожен крок збігається з v2_2`() {
        var steps = 0
        trace.getJSONArray("scenarios").list<JSONObject>().forEach { steps += replay(it) }
        assertTrue("кроків: $steps", steps > 800)
    }

    private fun replay(scenario: JSONObject): Int {
        val steps = scenario.getJSONArray("steps").list<JSONObject>()
        val clock = Clock(steps[0].getLong("now"))
        val store = MemoryStore(ProgressJson.decode(scenario.getJSONObject("init").toString()))
        val expectedSaved = store.saved.toMutableMap()
        val spoken = mutableListOf<String>()
        val rounds = ArrayDeque<JSONObject>()
        var where = ""
        val engine = GameEngine(store, spoken::add, clock::now, clock::schedule, newRound = { pool ->
            val round = rounds.removeFirst()
            val ids = pool.map { it.uk }
            val expected = if (round.get("pool") == "all") ALL_WORDS.map { it.uk } else round.getJSONArray("pool").list()
            assertEquals("$where: слова в грі", expected, ids)
            Round(words(round.getJSONArray("left")), words(round.getJSONArray("right")))
        })

        steps.forEachIndexed { index, step ->
            val action = step.getJSONArray("a")
            where = "${scenario.getString("name")}, крок $index $action"
            step.optJSONArray("rounds")?.list<JSONObject>()?.let(rounds::addAll)
            when (action.getString(0)) {
                // Браузер малює перший раунд ще до читання прогресу; у Kotlin такого кадру немає.
                "start" -> { rounds.removeFirst(); engine.reload() }
                "visible" -> engine.reload()
                "tick" -> clock.advance(action.getLong(1))
                "tap" -> {
                    val side = if (action.getString(1) == "L") Side.LEFT else Side.RIGHT
                    val round = engine.state.round
                    engine.tap(side, (if (side == Side.LEFT) round.left else round.right)[action.getInt(2)].uk)
                }
            }
            assertTrue("$where: зайві раунди", rounds.isEmpty())
            assertEquals(where, step.getLong("now"), clock.now())
            assertEquals(where, expectedScreen(step), screen(engine.state))
            assertEquals("$where: вимова", step.optJSONArray("spoken")?.list<String>().orEmpty(), spoken)
            spoken.clear()
            step.optJSONObject("saved")?.let { expectedSaved += ProgressJson.decode(it.toString()) }
            assertEquals("$where: прогрес", expectedSaved, ProgressJson.decode(ProgressJson.encode(store.saved)))
        }
        return steps.size
    }

    private fun expectedScreen(step: JSONObject) = listOf(
        step.getString("flash"), step.getJSONArray("top").list<String>().joinToString(" "),
        step.getBoolean("accGood"), step.getInt("bar"), step.getString("cells"), step.getString("note"),
    )

    private fun screen(s: GameState) = listOf(
        when (s.flash) { Flash.NONE -> "n"; Flash.GOOD -> "g"; Flash.BAD -> "b" },
        listOf(
            "✅ ${s.sessionCorrect}", "🎓 ${s.mastered}/${ALL_WORDS.size}", "❌ ${s.sessionWrong}", "${s.accuracy}%",
            when (s.saveStatus) {
                SaveStatus.NONE -> ""; SaveStatus.SAVING -> "💾"; SaveStatus.SAVED -> "✓"; SaveStatus.ERROR -> "⚠️"
            },
        ).joinToString(" "),
        s.accuracy >= 70,
        Math.round(s.roundFraction * 100),
        s.round.left.zip(s.round.right).joinToString(" ") { (l, r) ->
            "${code(s.look(Side.LEFT, l.uk))} ${code(s.look(Side.RIGHT, r.uk))}"
        },
        if (s.mastered > 0) "${s.mastered} слів вивчено — повторення через тиждень" else "",
    )

    private fun code(look: CardLook) = listOf(look.background, look.border).joinToString("") { it.name.take(1).lowercase() }

    private fun words(ids: JSONArray) = ids.list<String>().map { id -> ALL_WORDS.first { it.uk == id } }

    private class MemoryStore(var saved: Progress) : ProgressStore {
        override fun load(onLoaded: (Progress) -> Unit) = onLoaded(saved)
        override fun save(progress: Progress, onSaved: (Boolean) -> Unit) {
            saved = progress
            onSaved(true)
        }
    }

    private class Clock(private var time: Long) {
        private data class Timer(val at: Long, val action: () -> Unit)
        private val timers = mutableListOf<Timer>()
        fun now() = time
        fun schedule(delayMs: Long, action: () -> Unit) { timers += Timer(time + delayMs, action) }
        fun advance(ms: Long) {
            val end = time + ms
            while (true) {
                val next = timers.filter { it.at <= end }.minByOrNull { it.at } ?: break
                timers -= next
                time = next.at
                next.action()
            }
            time = end
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T> JSONArray.list(): List<T> = (0 until length()).map { get(it) as T }
