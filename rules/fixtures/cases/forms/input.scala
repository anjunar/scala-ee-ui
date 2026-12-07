package app

import ui.forms.Form.form
import ui.forms.Input.input
import ui.forms.validators.{EmailConstraint, NotBlank}

final class Account {
  @NotBlank val name = ""
  @EmailConstraint val mail = ""
}

object AccountPage {
  def render(account: Account): Unit =
    form(account) {
      input("name") {}
      input("mail") {}
      input("not an identifier") {}
    }
}
