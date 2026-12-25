package com.protegimaxma.app

import java.util.Locale

object Parser {
    data class Parsed(
        val tasks: List<Pair<String, String>> = emptyList(),
        val purchases: List<String> = emptyList(),
        val notes: List<String> = emptyList(),
        val memories: List<String> = emptyList(),
        val dates: List<String> = emptyList(),
        val unknown: List<String> = emptyList()
    )

    fun nextDow(base: String, dow: Int): String {
        var d = Store.addDays(base, 1)
        var guard = 0
        while (Store.weekday(d) != dow && guard < 10) { d = Store.addDays(d, 1); guard++ }
        return d
    }

    fun parse(raw: String): Parsed {
        val today = Store.today()
        val frags = raw.split(Regex("[.,;\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        val tasks = mutableListOf<Pair<String, String>>()
        val purchases = mutableListOf<String>()
        val notes = mutableListOf<String>()
        val memories = mutableListOf<String>()
        val dates = mutableListOf<String>()
        val unknown = mutableListOf<String>()

        val dowWords = mapOf(
            "понедельник" to 1, "вторник" to 2, "среду" to 3, "среда" to 3,
            "четверг" to 4, "пятницу" to 5, "пятница" to 5,
            "субботу" to 6, "суббота" to 6, "воскресенье" to 7
        )
        val taskVerbs = listOf("записаться", "позвонить", "написать", "сделать", "сходить", "пойти",
            "полить", "помыть", "погладить", "приготовить", "убрать", "изучить", "прочитать",
            "отнести", "забрать", "оплатить", "перевести", "отправить", "купить", "решить")

        for (frag in frags) {
            var f = frag.replace(
                Regex("^(и|а|также|не забыть|не забыть бы|не забыла|не забудь|надо|нужно|помни|запомнить|запиши|записать)\\s+",
                    RegexOption.IGNORE_CASE), ""
            ).trim()
            if (f.isEmpty()) continue

            var time = ""
            val tm = Regex("(\\d{1,2})[:.]\\s?(\\d{2})").find(f)
            if (tm != null) time = tm.groupValues[1].padStart(2, '0') + ":" + tm.groupValues[2]

            var date = today
            var hasDate = false
            val low = f.lowercase(Locale.US)
            if (low.contains("послезавтра")) { date = Store.addDays(today, 2); hasDate = true }
            else if (low.contains("завтра")) { date = Store.addDays(today, 1); hasDate = true }
            else if (low.contains("сегодня")) { hasDate = true }
            else {
                for ((k, v) in dowWords) {
                    if (low.contains(k)) { date = nextDow(today, v); hasDate = true; break }
                }
            }
            if (!hasDate) {
                val dm = Regex("(\\d{1,2})[.\\-/](\\d{1,2})").find(f)
                if (dm != null) {
                    val dd = dm.groupValues[1].padStart(2, '0')
                    val mm = dm.groupValues[2].padStart(2, '0')
                    date = today.substring(0, 4) + "-" + mm + "-" + dd
                    hasDate = true
                }
            }
            val dm2 = Regex("(\\d{1,2})[.\\-/](\\d{1,2})").find(f)
            if (dm2 != null) dates.add(dm2.value)

            var body = f
            if (tm != null) body = body.replaceFirst(tm.value, "").trim()
            if (body.isEmpty()) { unknown.add(frag); continue }

            val isPurchase = Regex("^(купить|куплю|заказать|в список)", RegexOption.IGNORE_CASE).containsMatchIn(low)
            val isMemory = Regex("^(я нашл|я увидел|я заметил|я вспомн|запомни|снился|снилось|как красиво)", RegexOption.IGNORE_CASE).containsMatchIn(low)
            val isTask = hasDate || taskVerbs.any { low.startsWith(it) }

            when {
                isPurchase -> purchases.add(body)
                isMemory -> memories.add(body)
                isTask -> tasks.add(body to date)
                else -> notes.add(body)
            }
        }
        return Parsed(tasks, purchases, notes, memories, dates, unknown)
    }
}
