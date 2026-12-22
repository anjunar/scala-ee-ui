package com.anjunar.scalaee.ui.control.calendar

import java.time.format.{DateTimeFormatter, FormatStyle, TextStyle}
import java.time.{DayOfWeek, LocalDate, YearMonth}
import java.util.Locale

/** `CalendarFormat.intl` with java.time, whose names and patterns come from the CLDR as those of `Intl.DateTimeFormat`
  * do. Two engines may carry different versions of it: of 35 languages compared, Java 25 and Node.js 26 wrote 30 the
  * same, and the others with another space, comma or case (docs/evidence/E-UI20-jvm-rendering.md).
  */
private[calendar] final class IntlCalendarFormat(locale: String) extends CalendarFormat {
  private val language = Locale.forLanguageTag(locale)

  private val monthFormat = DateTimeFormatter.ofLocalizedPattern("yMMMM").localizedBy(language)
  private val longDate    = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).localizedBy(language)

  override def month(month: YearMonth): String =
    monthFormat.format(month.atDay(1))

  override def weekdayShort(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.SHORT_STANDALONE, language)

  override def weekdayLong(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL_STANDALONE, language)

  override def date(date: LocalDate): String =
    longDate.format(date)
}
