package u0.pages

import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.ui.u0.dom.Browser
import com.anjunar.scalaee.ui.u0.forms.FormSupport
import com.anjunar.scalaee.ui.u0.forms.validation.LiveFeedback
import u0.models.SiteSettings

/** P2: P1 with live validation. */
object Main:
  def main(args: Array[String]): Unit =
    val _ = Browser.mount(App.container) {
      FormSupport.context.provide(FormSupport(PropertyResolver(), LiveFeedback()))
      CounterList()
      SettingsForm(SiteSettings())
    }
