package com.anjunar.scalaee.ui.control.calendar

import java.time.{DayOfWeek, LocalDate, YearMonth}
import scala.scalajs.js

/** `CalendarFormat.intl` with `Intl.DateTimeFormat`. */
private[calendar] final class IntlCalendarFormat(locale: String) extends CalendarFormat {
  private def formatter(options: js.Dynamic): js.Dynamic = {
    options.updateDynamic("timeZone")("UTC")
    js.Dynamic.newInstance(js.Dynamic.global.Intl.DateTimeFormat)(locale, options)
  }

  private val monthFormat  = formatter(js.Dynamic.literal(month = "long", year = "numeric"))
  private val shortWeekday = formatter(js.Dynamic.literal(weekday = "short"))
  private val longWeekday  = formatter(js.Dynamic.literal(weekday = "long"))
  private val longDate     =
    formatter(
      js.Dynamic.literal(weekday = "long", day = "numeric", month = "long", year = "numeric")
    )

  private def utcNoon(date: LocalDate): js.Date =
    new js.Date(js.Date.UTC(date.getYear, date.getMonthValue - 1, date.getDayOfMonth, 12))

  /** 1 January 2024 was a Monday; the days after it name every weekday once. */
  private def sample(day: DayOfWeek): LocalDate =
    LocalDate.of(2024, 1, 1).plusDays(day.getValue - 1L)

  override def month(month: YearMonth): String =
    monthFormat.format(utcNoon(month.atDay(1))).asInstanceOf[String]

  override def weekdayShort(day: DayOfWeek): String =
    shortWeekday.format(utcNoon(sample(day))).asInstanceOf[String]

  override def weekdayLong(day: DayOfWeek): String =
    longWeekday.format(utcNoon(sample(day))).asInstanceOf[String]

  override def date(date: LocalDate): String =
    longDate.format(utcNoon(date)).asInstanceOf[String]
}
