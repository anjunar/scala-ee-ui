package app

import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.validation.constraints.{Email, NotBlank}

final class Account {
  @NotBlank val name = ""
  @Email val mail = ""
}

object AccountPage {
  def render(account: Account): Unit =
    form(account) {
      input(_.name) {}
      input(_.mail) {}
      input("not an identifier") {}
    }
}
