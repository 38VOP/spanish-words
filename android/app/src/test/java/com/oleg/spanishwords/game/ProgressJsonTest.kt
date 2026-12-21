package com.oleg.spanishwords.game

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressJsonTest {
    @Test
    fun `читає запис v2_2`() = assertEquals(
        mapOf("вода" to WordProgress(10, 1, 1776500000000), "хліб" to WordProgress(2, 0, null)),
        ProgressJson.decode("""{"вода":{"correct":10,"wrong":1,"lastReview":1776500000000},"хліб":{"correct":2,"wrong":0}}"""),
    )

    @Test
    fun `порожній і пошкоджений запис дають порожній прогрес`() =
        listOf(null, "", "{}", "{\"вода\":", "[]", "{\"вода\":5}").forEach {
            assertEquals(emptyMap<String, WordProgress>(), ProgressJson.decode(it))
        }
}
