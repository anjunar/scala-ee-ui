package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.i18n.I18n.named
import com.anjunar.scalaee.ui.i18n.{I18nLocale, MessageCatalog, RuntimeMessage, i18n}

/** What a chart says of itself, to be translated in the application's catalogue. */
object ChartTexts:
  /** In the place of a drawing that has nothing to show. */
  val empty: RuntimeMessage = i18n"No data"

  /** In the place of a value that a row does not have. */
  val missing: RuntimeMessage = i18n"no value"

  /** Under a chart that does not show all of its rows. */
  def shortened(shown: Int, count: Int): RuntimeMessage =
    i18n"Shows the first ${named("shown", shown)} of ${named("count", count)}"

  /** What a screen reader says of the chart before the values at its places: the names of its series and the ends of its
    * axes.
    */
  def summary(series: String, from: String, to: String, low: String, high: String): RuntimeMessage =
    i18n"${named("series", series)}. From ${named("from", from)} to ${named("to", to)}, between ${named("low", low)} and ${named("high", high)}."

  /** The texts in German: `ChartTexts.translations ++ …`. Lazy, so that a page that does not ask for them has none. */
  lazy val translations: MessageCatalog = MessageCatalog.translations(
    I18nLocale.De -> Seq(
      empty                        -> "Keine Daten",
      missing                      -> "kein Wert",
      shortened(1, 1)              -> "Zeigt die ersten {shown} von {count}",
      summary("", "", "", "", "") -> "{series}. Von {from} bis {to}, zwischen {low} und {high}."
    )
  )
