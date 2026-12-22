package com.anjunar.scalaee.ui.control.calendar

import java.time.{DayOfWeek, LocalDate, YearMonth}

/** Names and labels of a calendar in one language, taken from the platform: `Intl.DateTimeFormat`
  * in a browser and on Node.js, java.time on the JVM. Both have them from the Unicode CLDR.
  *
  * Dates are formatted at noon UTC with `timeZone: "UTC"`, so the visitor's own time zone can never
  * move a day to its neighbour. The server and the browser format with the same rules; an
  * application that needs other words replaces the format of its calendar.
  */
trait CalendarFormat {

  /** The heading of a month, e.g. "Oktober 2026". */
  def month(month: YearMonth): String

  /** The short name of a weekday in the column header, e.g. "Mo". */
  def weekdayShort(day: DayOfWeek): String

  /** The full name of a weekday, e.g. "Montag", for the header's accessible name. */
  def weekdayLong(day: DayOfWeek): String

  /** The full date a screen reader announces for a day, e.g. "Dienstag, 27. Oktober 2026". */
  def date(date: LocalDate): String
}

object CalendarFormat {

  /** The platform's names in a BCP 47 language such as "de" or "en-GB". */
  def intl(locale: String): CalendarFormat = new IntlCalendarFormat(locale)
}
