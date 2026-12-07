package app.pages

import app.AppI18n
import app.components.Showcase
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.validation.constraints.{Email, NotBlank}
import com.anjunar.scalaee.ui.i18n.{I18nRuntime, i18n}

import scala.annotation.meta.field
import com.anjunar.scalaee.ui.forms.Input.inputType

private final class DemoProfile(
    @(NotBlank @field)("Name is required")
    var name: Property[String] = Property(""),
    @(NotBlank @field)("Email is required")
    @(Email @field)()
    var email: Property[String] = Property("")
)

private object DemoProfile {
  def apply(): DemoProfile = new DemoProfile()
}
