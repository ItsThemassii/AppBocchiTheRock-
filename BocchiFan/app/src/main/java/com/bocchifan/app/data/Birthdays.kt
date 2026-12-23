package com.bocchifan.app.data

import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Cumpleaños cercano: [days] = 0 es hoy. */
data class Birthday(val character: Character, val days: Int)

/** Lee los cumpleaños de las fichas (el texto en inglés, tipo "February 21"). */
object Birthdays {
    private val format = DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH)

    /** Quién cumple años hoy o en los próximos [within] días, del más cercano al más lejano. */
    fun upcoming(characters: List<Character>, today: LocalDate = LocalDate.now(), within: Int = 7): List<Birthday> =
        characters.mapNotNull { c ->
            val date = c.birthday?.en?.let { runCatching { MonthDay.parse(it.trim(), format) }.getOrNull() } ?: return@mapNotNull null
            var next = date.atYear(today.year)
            if (next.isBefore(today)) next = date.atYear(today.year + 1)
            Birthday(c, ChronoUnit.DAYS.between(today, next).toInt())
        }.filter { it.days <= within }.sortedBy { it.days }
}
