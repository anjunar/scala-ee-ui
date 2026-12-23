package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.computed
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.forms.FormEntries.State
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.{I18nLocale, MessageCatalog, RuntimeMessage, i18n}
import com.anjunar.scalaee.ui.statement.when

/** What a form says of entries that came back, as its first element: `div.ui-form-notice`, with a `span` and buttons. It is
  * only there while there is something to say, and only in a page that keeps entries (12.9).
  */
object FormNotice {

  /** The texts, to be translated in the application's catalogue. */
  val restored: RuntimeMessage   = i18n"What you entered and had not saved is back."
  val incomplete: RuntimeMessage = i18n"What you entered and had not saved is back, but for some of it there is no place any more. Please check."
  val changed: RuntimeMessage    = i18n"This was changed in the meantime. What you had entered is still there."
  val keep: RuntimeMessage       = i18n"Keep"
  val takeOver: RuntimeMessage   = i18n"Use my entries"
  val discard: RuntimeMessage    = i18n"Discard"

  /** The texts in German: `FormNotice.translations ++ …`. */
  val translations: MessageCatalog = MessageCatalog.translations(
    I18nLocale.De -> Seq(
      restored   -> "Ihre nicht gespeicherten Eingaben sind wieder da.",
      incomplete -> "Ihre nicht gespeicherten Eingaben sind wieder da, für einen Teil davon gibt es aber keinen Platz mehr. Bitte prüfen Sie sie.",
      changed    -> "Der Datensatz wurde inzwischen geändert. Ihre nicht gespeicherten Eingaben sind noch da.",
      keep       -> "Behalten",
      takeOver   -> "Eingaben übernehmen",
      discard    -> "Verwerfen"
    )
  )

  private[forms] def notice(entries: FormEntries)(using form: Form[?]): Unit =
    when(entries.state.map(_ != State.None)) {
      val runtime = Control.runtime(form)
      val isTaken = entries.state.map(_ == State.Changed)
      val message = computed {
        val about = entries.state() match {
          case State.Changed         => changed
          case State.Restored(false) => incomplete
          case _                     => restored
        }
        Control.resolve(runtime, runtime.trackedLocale, about)
      }
      div { self ?=>
        self.addClass("ui-form-notice")
        self.setAttribute("role", "status")
        span { text(message) {} }
        // A form that shows an invoice which has been sent takes nothing any more.
        when(computed { isTaken() && form.editableProperty() }) { act(takeOver)(entries.takeOver()) }
        when(computed { !isTaken() }) { act(keep)(entries.keep()) }
        act(discard)(entries.discard())
      }
    }

  private def act(label: RuntimeMessage)(action: => Unit)(using AbstractComponent): Unit = {
    val _ = button(label) {
      buttonType("button")
      onClick(_ => action)
    }
  }
}
