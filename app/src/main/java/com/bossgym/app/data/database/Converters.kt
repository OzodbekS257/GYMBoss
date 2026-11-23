package com.bossgym.app.data.database

import androidx.room.TypeConverter
import java.time.LocalDate

/**
 * Преобразования типов, которые SQLite не умеет хранить сам.
 *
 * Дата хранится числом дней от 1970-01-01: такое поле сравнивается и
 * сортируется быстрее строки и не зависит от формата вывода.
 */
class Converters {

    @TypeConverter
    fun localDateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)
}
