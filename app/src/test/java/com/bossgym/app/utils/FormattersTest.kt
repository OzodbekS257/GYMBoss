package com.bossgym.app.utils

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Тесты форматирования: даты, веса и склонений. */
class FormattersTest {

    @Test
    fun `дата выводится в родительном падеже`() {
        assertEquals("8 сентября", Formatters.formatDayAndMonth(LocalDate.of(2025, 9, 8)))
        assertEquals("1 января", Formatters.formatDayAndMonth(LocalDate.of(2025, 1, 1)))
        assertEquals("31 декабря", Formatters.formatDayAndMonth(LocalDate.of(2025, 12, 31)))
    }

    @Test
    fun `целый вес выводится без дробной части`() {
        assertEquals("85", Formatters.formatWeight(85.0))
        assertEquals("0", Formatters.formatWeight(0.0))
    }

    @Test
    fun `дробный вес округляется до десятых`() {
        assertEquals("82,5", Formatters.formatWeight(82.5))
        assertEquals("82,5", Formatters.formatWeight(82.54))
    }

    @Test
    fun `склонение слова упражнение`() {
        val one = "упражнение"
        val few = "упражнения"
        val many = "упражнений"

        assertEquals(one, Formatters.plural(1, one, few, many))
        assertEquals(few, Formatters.plural(3, one, few, many))
        assertEquals(many, Formatters.plural(5, one, few, many))
        // Исключение: 11–14 всегда «упражнений».
        assertEquals(many, Formatters.plural(11, one, few, many))
        assertEquals(many, Formatters.plural(14, one, few, many))
        assertEquals(one, Formatters.plural(21, one, few, many))
        assertEquals(few, Formatters.plural(22, one, few, many))
    }

    @Test
    fun `дата с годом для истории и PDF-дневника`() {
        assertEquals("8 сентября 2025", Formatters.formatFullDate(LocalDate.of(2025, 9, 8)))
    }
}
