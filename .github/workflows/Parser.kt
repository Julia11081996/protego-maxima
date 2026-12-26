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

    // Книга заклинаний: бытовое дело -> волшебная формулировка.
    val spells = linkedMapOf(
        "надеть капу" to "Protego Dental",
        "капа" to "Protego Dental",
        "расчесать волосы" to "Charmus Capillus",
        "расчесаться" to "Charmus Capillus",
        "почистить зубы" to "Dentifricium Maxima",
        "выпить воды" to "Живая вода",
        "стакан воды" to "Живая вода",
        "поспать" to "Somnus Sopor",
        "лечь спать" to "Somnus Sopor",
        "сделать зарядку" to "Evocatio Corporis",
        "зарядка" to "Evocatio Corporis",
        "помыть посуду" to "Scourgify: посуда",
        "убрать квартиру" to "Scourgify: убранство",
        "убраться" to "Scourgify",
        "полить цветы" to "Herbis Vitae: полив",
        "принять душ" to "Aquarium Purificus",
        "принять ванну" to "Balneum Magnum",
        "встать с кровати" to "Leviosa: подъём",
        "сделать уроки" to "Homeworkus Scriptus",
        "позвонить маме" to "Patronus Mammae"
    )

    // Слова-паразиты: убираем отовсюду, не только с начала.
    val fillers = listOf(
        "надо не забыть", "не забыть бы", "не забыла", "не забудь", "не забыть",
        "надо бы", "нужно бы", "надо", "нужно", "обязательно",
        "пожалуйста", "постараться", "попробовать"
    )

    // Слова времени суток — шум в названии дела, вырезаем.
    val timeWords = listOf("утром", "днём", "вечером", "ночью", "с утра", "с вечера")

    // Служебные слова в начале хвоста фразы.
    val leadings = listOf("потом", "затем", "ещё", "также", "и")

    // Бытовые глаголы: дело само по себе — уже задача, даже без даты.
    val taskVerbs = listOf(
        "записаться", "позвонить", "написать", "сделать", "сходить", "пойти",
        "полить", "помыть", "погладить", "приготовить", "убрать", "изучить",
        "прочитать", "отнести", "забрать", "оплатить", "перевести", "отправить",
        "купить", "решить", "надеть", "снять", "принять", "почистить",
        "расчесать", "расчесаться", "выпить", "лечь", "встать", "измерить",
        "заказать", "собрать", "проверить", "ответить", "выбросить", "помочь",
        "посидеть", "повидаться", "встретиться", "навестить", "поговорить"
    )

    // Названия месяцев в родительном падеже: «31 декабря», «5 января».
    val monthWords = mapOf(
        "января" to 1, "февраля" to 2, "марта" to 3, "апреля" to 4, "мая" to 5,
        "июня" to 6, "июля" to 7, "августа" to 8, "сентября" to 9,
        "октября" to 10, "ноября" to 11, "декабря" to 12
    )

    fun findSpell(body: String): String? {
        val low = body.lowercase(Locale("ru"))
        for ((from, to) in spells) if (low.contains(from)) return to
        return null
    }

    // Голос не ставит запятых: разрезаем фрагмент по каждому заклятию внутри него.
    // «Надеть перед сном Капа утром расчесать волосы» -> два отдельных дела.
    fun splitBySpells(s: String): List<String> {
        val low = s.lowercase(Locale("ru"))
        val starts = mutableSetOf<Int>()
        for ((from, _) in spells) {
            var idx = low.indexOf(from)
            while (idx >= 0) {
                starts.add(idx)
                idx = low.indexOf(from, idx + from.length)
            }
        }
        if (starts.size < 2) return listOf(s)
        val sorted = starts.sorted()
        val parts = mutableListOf<String>()
        var prev = 0
        for (i in 1 until sorted.size) {
            val piece = s.substring(prev, sorted[i]).trim()
            if (piece.isNotEmpty()) parts.add(piece)
            prev = sorted[i]
        }
        val tail = s.substring(prev).trim()
        if (tail.isNotEmpty()) parts.add(tail)
        return parts.ifEmpty { listOf(s) }
    }

    // Первая буква — заглавная. uppercaseChar() работает и с кириллицей.
    fun capFirst(s: String): String =
        s.replaceFirstChar { if (it.isLetter()) it.uppercaseChar() else it }

    // Возвращает пару: заклятие + реальное дело в скобках (или просто чистое дело).
    fun applySpell(body: String): String {
        val spell = findSpell(body)
        val clean = capFirst(body.trim().trimEnd('.', ','))
        return if (spell != null) "$spell ($clean)" else clean
    }

    // Дата из числа и месяца: прошедшая дата автоматически переносится на следующий год.
    fun makeDate(year: Int, month: Int, day: Int, today: String): String {
        var candidate = String.format(Locale.US, "%04d-%02d-%02d", year, month, day.coerceIn(1, 31))
        if (candidate < today) {
            candidate = String.format(Locale.US, "%04d-%02d-%02d", year + 1, month, day.coerceIn(1, 31))
        }
        return candidate
    }

    fun parse(raw: String): Parsed {
        val today = Store.today()
        val frags0 = raw.split(
            Regex("[.,;!?\n]+|\\s+и\\s+|\\s+потом\\s+|\\s+затем\\s+|\\s+а также\\s+", RegexOption.IGNORE_CASE)
        ).map { it.trim() }.filter { it.isNotEmpty() }
        // Разрезаем и по заклятиям — голосовая расшифровка без запятых перестаёт склеивать дела.
        val frags = frags0.flatMap { splitBySpells(it) }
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

        for (frag0 in frags) {
            var f = frag0
            for (w in fillers) {
                f = f.replace(Regex("(?i)\\s*" + Regex.escape(w) + "\\b"), "").trim()
            }
            var changed = true
            while (changed) {
                changed = false
                for (w in leadings) {
                    val cut = f.replaceFirst(Regex("(?i)^" + Regex.escape(w) + "\\s+"), "").trim()
                    if (cut != f && cut.isNotEmpty()) { f = cut; changed = true }
                }
            }
            for (w in timeWords) {
                f = f.replace(Regex("(?i)\\s*" + Regex.escape(w) + "\\b"), "").trim()
            }
            if (f.isEmpty()) continue

            var time = ""
            val tm = Regex("(\\d{1,2})[:.]\\s?(\\d{2})").find(f)
            if (tm != null) {
                time = tm.groupValues[1].padStart(2, '0') + ":" + tm.groupValues[2]
                f = f.replaceFirst(tm.value, "").trim()
            }

            var date = today
            var hasDate = false
            val low = f.lowercase(Locale("ru"))

            if (low.contains("послезавтра")) {
                date = Store.addDays(today, 2); hasDate = true
                f = f.replace(Regex("(?i)\\s*послезавтра\\b"), "").trim()
            } else if (low.contains("завтра")) {
                date = Store.addDays(today, 1); hasDate = true
                f = f.replace(Regex("(?i)\\s*завтра\\b"), "").trim()
            } else if (low.contains("сегодня")) {
                hasDate = true
                f = f.replace(Regex("(?i)\\s*сегодня\\b"), "").trim()
            } else {
                for ((k, v) in dowWords) {
                    if (low.contains(k)) {
                        date = nextDow(today, v); hasDate = true
                        f = f.replace(Regex("(?i)\\s*" + Regex.escape(k) + "\\b"), "").trim()
                        break
                    }
                }
            }

            // «31 декабря» словами
            if (!hasDate) {
                val mw = Regex("(\\d{1,2})\\s+(января|февраля|марта|апреля|мая|июня|июля|августа|сентября|октября|ноября|декабря)", RegexOption.IGNORE_CASE).find(f)
                if (mw != null) {
                    val dd = mw.groupValues[1].toInt().coerceIn(1, 31)
                    val mo = monthWords[mw.groupValues[2].lowercase(Locale("ru"))] ?: 1
                    date = makeDate(today.substring(0, 4).toInt(), mo, dd, today)
                    hasDate = true
                    dates.add(mw.value)
                    f = f.replaceFirst(mw.value, "").trim()
                }
            }

            // «31.12» цифрами
            if (!hasDate) {
                val dm = Regex("(\\d{1,2})[.\\-/](\\d{1,2})").find(f)
                if (dm != null) {
                    val dd = dm.groupValues[1].toInt().coerceIn(1, 31)
                    val mo = dm.groupValues[2].toInt().coerceIn(1, 12)
                    date = makeDate(today.substring(0, 4).toInt(), mo, dd, today)
                    hasDate = true
                    dates.add(dm.value)
                    f = f.replaceFirst(dm.value, "").trim()
                }
            }

            f = capFirst(f)
            if (f.isEmpty()) { unknown.add(frag0); continue }

            val lowBody = f.lowercase(Locale("ru"))
            val spell = findSpell(f)
            val isPurchase = Regex("^(купить|куплю|заказать|в список)", RegexOption.IGNORE_CASE).containsMatchIn(lowBody)
            val isMemory = Regex("^(я нашл|я увидел|я заметил|я вспомн|запомни|снился|снилось|как красиво)", RegexOption.IGNORE_CASE).containsMatchIn(lowBody)
            val isTask = hasDate || spell != null || taskVerbs.any { lowBody.startsWith(it) }

            when {
                isPurchase -> {
                    var p = f.replaceFirst(
                        Regex("^(купить|куплю|заказать)\\s+", RegexOption.IGNORE_CASE), ""
                    ).trim()
                    if (p.isEmpty()) p = f
                    purchases.add(capFirst(p))
                }
                isMemory -> memories.add(f)
                isTask -> tasks.add(applySpell(f) to date)
                else -> notes.add(f)
            }
        }
        return Parsed(tasks, purchases, notes, memories, dates, unknown)
    }
}
