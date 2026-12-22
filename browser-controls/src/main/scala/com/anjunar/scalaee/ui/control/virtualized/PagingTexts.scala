package com.anjunar.scalaee.ui.control.virtualized

import com.anjunar.scalaee.ui.i18n.I18n.named
import com.anjunar.scalaee.ui.i18n.{I18nLocale, MessageCatalog, RuntimeMessage, i18n}

/** What the pager under a table, a list or a grid says, to be translated in the application's catalogue. */
object PagingTexts {
  val previous: RuntimeMessage = i18n"Previous"
  val next: RuntimeMessage     = i18n"Next"
  val empty: RuntimeMessage    = i18n"No items"

  /** Which page is shown, counted from 1, and of how many. */
  def page(number: Int, count: Int): RuntimeMessage = i18n"Page ${named("number", number)} of ${named("count", count)}"

  /** The texts in German: `PagingTexts.translations ++ …`. */
  val translations: MessageCatalog = MessageCatalog.translations(
    I18nLocale.De -> Seq(
      previous   -> "Zurück",
      next       -> "Weiter",
      empty      -> "Keine Einträge",
      page(1, 1) -> "Seite {number} von {count}"
    )
  )
}
