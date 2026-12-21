package com.oleg.spanishwords.game

import org.json.JSONException
import org.json.JSONObject

/** Формат `esp_progress` з v2.2: {"вода": {"correct": 3, "wrong": 1, "lastReview": 1776500000000}}. */
object ProgressJson {
    fun encode(progress: Progress): String {
        val root = JSONObject()
        progress.forEach { (word, p) ->
            root.put(word, JSONObject().put("correct", p.correct).put("wrong", p.wrong).putOpt("lastReview", p.lastReview))
        }
        return root.toString()
    }

    /** Порожній або пошкоджений запис дає порожній прогрес, як у v2.2. */
    fun decode(raw: String?): Progress {
        if (raw.isNullOrEmpty()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            root.keys().asSequence().associateWith { word ->
                val p = root.getJSONObject(word)
                WordProgress(
                    correct = p.optInt("correct"),
                    wrong = p.optInt("wrong"),
                    lastReview = if (p.has("lastReview")) p.getLong("lastReview") else null,
                )
            }
        } catch (_: JSONException) {
            emptyMap()
        }
    }
}
