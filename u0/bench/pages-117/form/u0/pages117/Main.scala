package u0.pages117

import ui.core.component.AbstractComponent
import ui.core.dsl.ClassDsl.classes_=
import ui.core.dsl.EventDsl.onClick
import ui.core.layout.Button.button
import ui.core.layout.Div.div
import ui.core.layout.Span.span
import ui.core.layout.TextComponent.text
import ui.core.render.Cursor
import ui.core.state.{ListProperty, Property}
import ui.forms.ArrayForm.{arrayForm, controlRenderer_=}
import ui.forms.Form.form
import ui.forms.Input.input
import ui.forms.InputContainer.inputContainer
import ui.forms.SubForm.subForm
import ui.forms.validators.{EmailConstraint, NotBlank, Pattern, Size}

import scala.annotation.meta.field

// The family's form page (u0/family, pages/form-shared) on 1.1.7: the same model with 1.1.7's own validators, the
// same fields, nested form and rows. 1.1.7's input holds text only, so the port is text with a pattern.

final class SiteSettings117(
    @(NotBlank @field)("Required") @(Size @field)(max = 80)
    var name: Property[String] = Property(""),
    @(NotBlank @field)("Required") @(EmailConstraint @field)()
    var email: Property[String] = Property(""),
    @(Pattern @field)("[0-9]{1,5}")
    var mailPort: Property[String] = Property("587"),
    @(Size @field)(max = 400)
    var description: Property[String] = Property(""),
    var address: Property[Address117] = Property(new Address117()),
    var links: ListProperty[Link117] = ListProperty()
)

final class Address117(
    @(NotBlank @field)("Required")
    var street: Property[String] = Property(""),
    @(NotBlank @field)("Required") @(Size @field)(min = 5, max = 5)
    var zip: Property[String] = Property(""),
    @(NotBlank @field)("Required")
    var city: Property[String] = Property("")
)

final class Link117(
    @(NotBlank @field)("Required") @(Size @field)(max = 40)
    var title: Property[String] = Property(""),
    @(NotBlank @field)("Required") @(Pattern @field)("https?://.+")
    var url: Property[String] = Property("")
)

object SettingsForm117 {
  def apply(settings: SiteSettings117)(using AbstractComponent, Cursor): Unit = {
    form(settings) {
      inputContainer("Name") { input("name") {} }
      inputContainer("E-mail") { input("email") {} }
      inputContainer("Mail port") { input("mailPort") {} }
      inputContainer("Description") { input("description") {} }
      subForm[Address117]("address") {
        inputContainer("Street") { input("street") {} }
        inputContainer("Zip") { input("zip") {} }
        inputContainer("City") { input("city") {} }
      }
      arrayForm[Link117]("links") {
        controlRenderer_=(index =>
          subForm[Link117](index.toString) {
            inputContainer("Title") { input("title") {} }
            inputContainer("URL") { input("url") {} }
          }
        )
      }
    }
    div {
      classes_=("summary")
      span { classes_=("name"); text(settings.name) {} }
      span { classes_=("port"); text(settings.mailPort) {} }
      span { classes_=("city"); text(settings.address.get.city) {} }
      span { classes_=("links"); text(settings.links.map((all: scala.scalajs.js.Array[Link117]) => all.length.toString)) {} }
    }
    button("Add link") { classes_=("add-link"); onClick(_ => settings.links += new Link117()) }
  }
}

/** P1 on 1.1.7: P0 and the form. */
object Main {
  def main(args: Array[String]): Unit = {
    val settings = new SiteSettings117()
    val _ = App117.mount {
      CounterList117()
      SettingsForm117(settings)
    }
  }
}
