package com.maldolabs.nexo.tasks

/** A deadline found in a sentence: the day, the time if one was said (minutes after midnight). */
data class DueGuess(val day: LocalDay, val minute: Int?)

/** A sentence split into what to do and when: "Enviar manual mañana 4pm" → "Enviar manual" + tomorrow 16:00. */
data class ReadTask(val title: String, val due: DueGuess?)

/**
 * Reads deadlines written in Spanish or English, offline: hoy / mañana / pasado mañana, weekdays, "en 3 días",
 * "30 de enero (de) 2028", 30/01/2028, "4pm", "16:00", "a las 4", "antes de las 12", "mediodía", and the English
 * today / tomorrow / weekdays / "jan 30". Only the words that made the deadline (and the "para", "a más tardar"… before
 * them) leave the title. Nothing found: the whole sentence is the title.
 */
object DueDateReader {
    private val months = listOf(
        listOf("enero", "ene", "january", "jan"), listOf("febrero", "feb", "february"), listOf("marzo", "mar", "march"),
        listOf("abril", "abr", "april", "apr"), listOf("mayo", "may"), listOf("junio", "jun", "june"),
        listOf("julio", "jul", "july"), listOf("agosto", "ago", "august", "aug"), listOf("septiembre", "setiembre", "sep", "sept", "september"),
        listOf("octubre", "oct", "october"), listOf("noviembre", "nov", "november"), listOf("diciembre", "dic", "december", "dec"),
    )
    private val weekdays = listOf(
        listOf("lunes", "monday"), listOf("martes", "tuesday"), listOf("miercoles", "wednesday"), listOf("jueves", "thursday"),
        listOf("viernes", "friday"), listOf("sabado", "saturday"), listOf("domingo", "sunday"),
    )
    private val monthWord = months.flatten().sortedByDescending { it.length }.joinToString("|")
    private val weekdayWord = weekdays.flatten().joinToString("|")
    private const val B = "(?<![\\p{L}\\d])"
    private const val E = "(?![\\p{L}\\d])"
    private const val LEAD = "(?:(?:a mas tardar|a mas tardar el|para el|para|antes del|antes de|hasta el|hasta|el|este|esta|el proximo|proximo|by|on|before|due|next|this)\\s+)*"

    private val dayPatterns: List<Pair<Regex, (MatchResult, LocalDay) -> LocalDay?>> = listOf(
        Regex("$B$LEAD(pasado manana|day after tomorrow)$E") to { _, today -> today.plusDays(2) },
        Regex("$B(?<!la )$LEAD(manana|tomorrow)$E") to { _, today -> today.plusDays(1) },
        Regex("$B$LEAD(hoy|today|tonight|esta noche)$E") to { _, today -> today },
        Regex("$B(?:dentro de|en|in)\\s+(\\d{1,3})\\s+(dias?|semanas?|days?|weeks?)$E") to { m, today ->
            val n = m.groupValues[1].toInt(); today.plusDays(if (m.groupValues[2].startsWith("s") || m.groupValues[2].startsWith("w")) n * 7 else n)
        },
        Regex("$B$LEAD(\\d{1,2})\\s+de\\s+($monthWord)\\.?(?:\\s+(?:de|del)\\s+(\\d{4}))?$E") to { m, today -> date(m.groupValues[1], m.groupValues[2], m.groupValues[3], today) },
        Regex("$B$LEAD($monthWord)\\.?\\s+(\\d{1,2})(?:,?\\s+(\\d{4}))?$E") to { m, today -> date(m.groupValues[2], m.groupValues[1], m.groupValues[3], today) },
        Regex("$B$LEAD(\\d{1,2})\\s+($monthWord)\\.?(?:\\s+(\\d{4}))?$E") to { m, today -> date(m.groupValues[1], m.groupValues[2], m.groupValues[3], today) },
        // Slashes, or dashes with a year: "2-3 copias" and "versión 2.1" are not dates.
        Regex("$B$LEAD(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?$E") to { m, today -> numeric(m, today) },
        Regex("$B$LEAD(\\d{1,2})-(\\d{1,2})-(\\d{2,4})$E") to { m, today -> numeric(m, today) },
        Regex("$B$LEAD($weekdayWord)$E") to { m, today ->
            val target = weekdays.indexOfFirst { m.groupValues[1] in it }
            val ahead = (target - today.weekday + 7) % 7
            today.plusDays(if (ahead == 0) 7 else ahead)
        },
    )
    private val timePatterns: List<Pair<Regex, (MatchResult) -> Int?>> = listOf(
        Regex("$B$LEAD(?:a\\s+las|a\\s+la|las|at)?\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?\\s?m\\.?|p\\.?\\s?m\\.?)(?![\\p{L}])") to { m ->
            clock(m.groupValues[1], m.groupValues[2], if (m.groupValues[3].startsWith("p")) "pm" else "am")
        },
        Regex("$B$LEAD(?:a\\s+las|las|at)?\\s*(\\d{1,2}):(\\d{2})\\s*(?:hrs?|h|horas)?$E") to { m -> clock(m.groupValues[1], m.groupValues[2], "") },
        Regex("$B$LEAD(?:a\\s+las|antes\\s+de\\s+las|para\\s+las|a\\s+mas\\s+tardar\\s+a\\s+las|hasta\\s+las)\\s+(\\d{1,2})(?:\\s*(?:hrs?|h|horas))?$E") to { m -> clock(m.groupValues[1], "", "?") },
        Regex("$B(\\d{1,2})\\s*(?:hrs|horas)$E") to { m -> clock(m.groupValues[1], "", "") },
        Regex("$B$LEAD(?:al\\s+)?(mediodia|noon)$E") to { _ -> 12 * 60 },
        Regex("$B(?:por|en|de)\\s+la\\s+(manana|tarde)$E|${B}in\\s+the\\s+(morning|afternoon)$E") to { m -> if (m.value.endsWith("manana") || m.value.endsWith("morning")) 9 * 60 else 16 * 60 },
        Regex("$B$LEAD(medianoche|midnight)$E") to { _ -> 23 * 60 + 59 },
    )

    fun read(text: String, today: LocalDay, nowMinute: Int): ReadTask {
        val folded = fold(text)
        val removed = BooleanArray(text.length)
        var day: LocalDay? = null
        var minute: Int? = null
        for ((regex, make) in dayPatterns) {
            val match = regex.find(folded) ?: continue
            val found = make(match, today) ?: continue
            day = found; mark(removed, match.range); break
        }
        for ((regex, make) in timePatterns) {
            val match = regex.findAll(folded).firstOrNull { m -> m.range.none { removed[it] } } ?: continue
            val found = make(match) ?: continue
            minute = found; mark(removed, match.range); break
        }
        if (day == null && minute == null) return ReadTask(text.trim(), null)
        val resolvedDay = day ?: if (minute!! > nowMinute) today else today.plusDays(1)
        val title = buildString { text.forEachIndexed { i, c -> append(if (removed[i]) ' ' else c) } }
            .replace(Regex("\\s+"), " ").trim().trim(',', ';', ':', '-', '–', '.', ' ')
        return ReadTask(title.ifEmpty { text.trim() }, DueGuess(resolvedDay, minute))
    }

    private fun mark(removed: BooleanArray, range: IntRange) { for (i in range) if (i in removed.indices) removed[i] = true }

    /** Lower case without accents, one character for one, so match positions stay valid in the original text. */
    private fun fold(text: String) = buildString(text.length) {
        text.forEach { c ->
            append(when (c.lowercaseChar()) { 'á', 'à', 'ä', 'â' -> 'a'; 'é', 'è', 'ë', 'ê' -> 'e'; 'í', 'ì', 'ï', 'î' -> 'i'; 'ó', 'ò', 'ö', 'ô' -> 'o'
                'ú', 'ù', 'ü', 'û' -> 'u'; 'ñ' -> 'n'; else -> c.lowercaseChar() })
        }
    }

    private fun date(day: String, month: String, year: String, today: LocalDay): LocalDay? {
        val m = months.indexOfFirst { month.trimEnd('.') in it } + 1
        if (m == 0) return null
        return build(day.toIntOrNull() ?: return null, m, year.toIntOrNull(), today)
    }

    private fun numeric(match: MatchResult, today: LocalDay): LocalDay? {
        val d = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val y = match.groupValues[3].toIntOrNull()?.let { if (it < 100) 2000 + it else it }
        if (y == null && match.groupValues[3].isEmpty() && (m > 12 || d > 31)) return null
        return build(d, m, y, today)
    }

    /** Without a year: this year's date, or next year's when it has already passed. */
    private fun build(d: Int, m: Int, y: Int?, today: LocalDay): LocalDay? {
        if (m !in 1..12) return null
        val year = y ?: today.year
        if (d !in 1..LocalDay.daysIn(year, m)) return null
        val date = LocalDay(year, m, d)
        return if (y == null && date < today) LocalDay(year + 1, m, d.coerceAtMost(LocalDay.daysIn(year + 1, m))) else date
    }

    /** "?" means no am/pm was said: 1–7 are read as afternoon, the usual meaning for a deadline. */
    private fun clock(hour: String, minute: String, half: String): Int? {
        var h = hour.toIntOrNull() ?: return null
        val min = minute.toIntOrNull() ?: 0
        if (min !in 0..59) return null
        when (half) {
            "pm" -> { if (h !in 1..12) return null; if (h < 12) h += 12 }
            "am" -> { if (h !in 1..12) return null; if (h == 12) h = 0 }
            "?" -> if (h in 1..7) h += 12
        }
        if (h !in 0..23) return null
        return h * 60 + min
    }
}
