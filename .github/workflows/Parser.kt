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

    // Книга заклинаний. Ключи — все формы слов, чтобы ловить голос без запятых
    // и падежи: «капа», «капу», «капе», «зубы», «воду» и т.д.
    val spells = linkedMapOf(
        "надеть капу" to "Protego Dental",
        "капа" to "Protego Dental",
        "капу" to "Protego Dental",
        "капе" to "Protego Dental",
        "капой" to "Protego Dental",
        "расчесать волосы" to "Charmus Capillus",
        "расчесаться" to "Charmus Capillus",
        "почистить зубы" to "Dentifricium Maxima",
        "чистить зубы" to "Dentifricium Maxima",
        "зубы" to "Dentifricium Maxima",
        "выпить воды" to "Живая вода",
        "выпить воду" to "Живая вода",
        "стакан воды" to "Живая вода",
        "воды" to "Живая вода",
        "поспать" to "Somnus Sopor",
        "лечь спать" to "Somnus Sopor",
        "сделать зарядку" to "Evocatio Corporis",
        "зарядка" to "Evocatio Corporis",
        "помыть посуду" to "Scourgify: посуда",
        "посуду" to "Scourgify: посуда",
        "убрать квартиру" to "Scourgify: убранство",
        "убраться" to "Scourgify",
        "полить цветы" to "Herbis Vitae: полив",
        "принять душ" to "Aquarium Purificus",
        "душ" to "Aquarium Purificus",
        "принять ванну" to "Balneum Magnum",
        "встать с кровати" to "Leviosa: подъём",
        "сделать уроки" to "Homeworkus Scriptus",
        "позвонить маме" to "Patronus Mammae"
    )

    // Слова-паразиты: убираем отовсюду.
    val fillers = listOf(
        "надо не забыть", "не забыть бы", "не забыла", "не забудь", "не забыть",
        "надо бы", "нужно бы", "надо", "нужно", "обязательно",
        "пожалуйста", "постараться", "попробовать"
    )

    // Слова времени суток — шум в названии дела, вырезаем.
    val timeWords = listOf("утром", "днём", "вечером", "ночью", "с утра", "с вечера")

    // Служебные слова в начале хвоста фразы.
    val leadings = listOf("в", "на", "потом", "затем", "ещё", "также", "и")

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

    // Глаголы покупок: тоже точки нарезки — «...купить молоко» отрывается отдельным пунктом.
    val buyVerbs = listOf("купить", "куплю", "заказать")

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

    // Нарезка фрагмента: точки — заклятия (все формы) и глаголы покупок.
    // Кусок текста без якорей (заклятия/покупки), стоящий ПЕРЕД заклятием,
    // прицепляется к заклятию: «надеть перед сном» + «капу» = одно дело.
    fun splitSmart(s: String): List<String> {
        val low = s.lowercase(Locale("ru"))
        data class Trig(val start: Int, val end: Int, val isSpell: Boolean)

        val trigs = mutableListOf<Trig>()
        for (k in spells.keys) {
            var idx = low.indexOf(k)
            while (idx >= 0) {
                trigs.add(Trig(idx, idx + k.length, true))
                idx = low.indexOf(k, idx + k.length)
            }
        }
        for (v in buyVerbs) {
            var idx = low.indexOf(v)
            while (idx >= 0) {
                val isWordStart = idx == 0 || !low[idx - 1].isLetter()
                val isWordEnd = idx + v.length >= low.length || !low[idx + v.length].isLetter()
                if (isWordStart && isWordEnd) trigs.add(Trig(idx, idx + v.length, false))
                idx = low.indexOf(v, idx + v.length)
            }
        }
        if (trigs.isEmpty()) return listOf(s)

        trigs.sortBy { it.start }
        val picked = mutableListOf<Trig>()
        var lastEnd = -1
        for (t in trigs) {
            if (t.start >= lastEnd) { picked.add(t); lastEnd = t.end }
        }
        if (picked.isEmpty()) return listOf(s)

        val pieces = mutableListOf<String>()
        var prev = 0
        for (t in picked) {
            if (t.start > prev) pieces.add(s.substring(prev, t.start).trim())
            pieces.add(s.substring(t.start, t.end).trim() + " " + s.substring(t.end).trim().let { tail ->
                // хвост закрятия — до следующего якоря
                val nextAnchor = picked.firstOrNull { it.start > t.start }?.start ?: s.length
                if (nextAnchor > t.end) {
                    s.substring(t.end, nextAnchor).trim()
                } else ""
            })
            prev = (picked.firstOrNull { it.start > t.start }?.start ?: s.length)
        }
        // собираем чисто: пересобираем заново без вложенных тримов
        val clean = mutableListOf<String>()
        var pos = 0
        for (t in picked) {
            val before = s.substring(pos, t.start).trim()
            if (before.isNotEmpty()) clean.add(before)
            val nextAnchor = (picked.firstOrNull { it.start > t.start }?.start ?: s.length)
            clean.add(s.substring(t.start, nextAnchor).trim())
            pos = nextAnchor
        }
        val tail = s.substring(pos).trim()
        if (tail.isNotEmpty()) clean.add(tail)

        // Слияние: кусок без якорей перед заклятием — часть заклятия.
        val merged = clean.toMutableList()
        var i = 1
        while (i < merged.size) {
            val prevPiece = merged[i - 1].lowercase(Locale("ru"))
            val curPiece = merged[i].lowercase(Locale("ru"))
            val curIsSpell = spells.keys.any { curPiece.contains(it) }
            val prevHasAnchor = spells.keys.any { prevPiece.contains(it) } || buyVerbs.any { prevPiece.contains(it) }
            if (curIsSpell && !prevHasAnchor) {
                merged[i] = (merged[i - 1] + " " + merged[i]).trim()
                merged[i - 1] = ""
            }
            i++
        }
        return merged.filter { it.isNotBlank() }.ifEmpty { listOf(s) }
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
        val frags = frags0.flatMap { splitSmart(it) }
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
            val isPurchase = buyVerbs.any { lowBody.startsWith(it) } || Regex("^в список", RegexOption.IGNORE_CASE).containsMatchIn(lowBody)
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
