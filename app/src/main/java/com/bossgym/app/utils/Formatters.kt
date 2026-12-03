package com.bossgym.app.utils

import java.time.LocalDate
import java.util.Locale

/**
 * Форматирование чисел и дат для интерфейса.
 *
 * Функции чистые и не зависят от Android, поэтому покрыты обычными
 * JVM-тестами.
 */
object Formatters {

    private val MONTHS_GENITIVE = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    /** «8 сентября» — подпись даты в шапке главного экрана. */
    fun formatDayAndMonth(date: LocalDate): String =
        "${date.dayOfMonth} ${MONTHS_GENITIVE[date.monthValue - 1]}"

    /** «8 сентября 2026» — используется в истории тренировок и PDF-дневнике. */
    fun formatFullDate(date: LocalDate): String =
        "${formatDayAndMonth(date)} ${date.year}"

    /**
     * Вес без лишнего «,0»: 85.0 → «85», 82.5 → «82,5».
     */
    fun formatWeight(weight: Double): String {
        val rounded = Math.round(weight * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale("ru"), "%.1f", rounded)
        }
    }

    /**
     * Склонение слова после числа: 1 упражнение, 2 упражнения, 5 упражнений.
     */
    fun plural(count: Int, one: String, few: String, many: String): String {
        val mod100 = count % 100
        val mod10 = count % 10
        return when {
            mod100 in 11..14 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
    }

    /** «3 подх. × 12/10/8» — краткое описание плана упражнения. */
    fun formatSetsScheme(setsCount: Int, repsScheme: String): String =
        "$setsCount подх. × $repsScheme"
}
