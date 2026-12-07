package u0.pages

import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.ui.u0.dom.Browser
import com.anjunar.scalaee.ui.u0.forms.{FieldFeedback, FormSupport}
import u0.models.SiteSettings

/** P1: P0 and the form, without validation. */
object Main:
  def main(args: Array[String]): Unit =
    val _ = Browser.mount(App.container) {
      FormSupport.context.provide(FormSupport(PropertyResolver(), FieldFeedback.none))
      CounterList()
      SettingsForm(SiteSettings())
    }
