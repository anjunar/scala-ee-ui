package app

import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.validation.constraints.{Email, NotBlank, Pattern}
import scala.annotation.meta.field

final class Account {
  @NotBlank val name = ""
  @Email val mail = ""
  @(Pattern @field)("^[a-z-]+$", message = "Use lowercase letters and hyphens") val slug = ""
  @(Pattern @field)(regexp = "^[A-Z]{3}$") val currency = ""
}

object AccountPage {
  def render(account: Account): Unit =
    form(account) { mounted ?=>
      input(_.name) {}
      input(_.mail) {}
      input("not an identifier") {}
      // Not bound to the model: it keeps its name.
      input("position", standalone = true) {}
      input("order", true) {}
      if (mounted.validate()) println("valid")
      if (!mounted.validate()) println("invalid")
    }
}
