package app

import ui.forms.Form.form
import ui.forms.Input.input
import ui.forms.validators.{EmailConstraint, NotBlank, Pattern}
import scala.annotation.meta.field

final class Account {
  @NotBlank val name = ""
  @EmailConstraint val mail = ""
  @(Pattern @field)("^[a-z-]+$", "Use lowercase letters and hyphens") val slug = ""
  @(Pattern @field)(regex = "^[A-Z]{3}$") val currency = ""
}

object AccountPage {
  def render(account: Account): Unit =
    form(account) { mounted ?=>
      input("name") {}
      input("mail") {}
      input("not an identifier") {}
      // Not bound to the model: it keeps its name.
      input("position", standalone = true) {}
      input("order", true) {}
      if (mounted.validate().isEmpty) println("valid")
      if (mounted.validate().nonEmpty) println("invalid")
    }
}
