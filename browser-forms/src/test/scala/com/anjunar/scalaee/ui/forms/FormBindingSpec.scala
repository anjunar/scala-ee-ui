package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.compiletime.testing.typeCheckErrors

class FormBindingSpec extends AnyFlatSpec with FormSuite with Matchers {

  "A form binding" should "fail loudly in development mode when a field name does not exist" in {
    val account = new Account()

    val failure = the[FormBindingException] thrownBy {
      newPage().mount(
        new BindingRoot({
          form(account) {
            input("mail") {} // the model calls it "email"
          }
        })
      )
    }

    failure.getMessage should include("cannot bind control 'mail'")
    failure.getMessage should include("no readable property named 'mail'")
  }

  it should "not compile a field written as a selector whose member the model lacks" in {
    // The same block with the member spelt right compiles, so the error below is the misspelling (2.0, 7.6).
    typeCheckErrors(
      "(parent: AbstractComponent) => { given AbstractComponent = parent; form(new Account()) { input(_.email) {} } }"
    ) shouldBe empty

    val errors = typeCheckErrors(
      "(parent: AbstractComponent) => { given AbstractComponent = parent; form(new Account()) { input(_.mail) {} } }"
    )
    errors should not be empty
    errors.map(_.message).mkString(" ") should include("mail")
  }

  it should "convert a typed field of another type and leave the model alone on text that is no value" in {
    var ageInput: Input = null
    val account         = new Account()
    account.age.set(36)

    val page = newPage()
    val root = page.mount(
      new BindingRoot({
        form(account) {
          ageInput = input(_.age) {}
        }
      })
    )

    ageInput.value.get shouldBe "36"
    page.enter(ageInput, "37")
    account.age.get shouldBe 37

    page.enter(ageInput, "thirty")
    account.age.get shouldBe 37
    ageInput.validate() shouldBe false
    ageInput.messages.get shouldBe Vector("Enter a whole number")
    // The text the user is typing stays; the model's value does not rewrite it.
    ageInput.value.get shouldBe "thirty"

    account.age.set(40)
    ageInput.value.get shouldBe "40"
    ageInput.messages.get shouldBe empty

    Runtime.unmount(root)
  }

  it should "refuse a field written by name whose holder has another type" in {
    val failure = the[FormBindingException] thrownBy {
      newPage().mount(
        new BindingRoot({
          form(new Account()) {
            input("age") {}
          }
        })
      )
    }

    failure.getMessage should include("pairs equal types only")
  }

  it should "fail loudly in development mode when two controls share a name" in {
    val account = new Account()

    val failure = the[FormBindingException] thrownBy {
      newPage().mount(
        new BindingRoot({
          form(account) {
            input("email") {}
            input("email") {}
          }
        })
      )
    }

    failure.getMessage should include("cannot register control 'email'")
    failure.getMessage should include("already registered")
  }

  it should "report the same failure through validateBindings" in {
    val account  = new Account()
    val formular = new Form[Account](account, Some(summon[TypeToken[Account]]))
    val misspelt = new Input("mail")

    a[FormBindingException] should be thrownBy formular.register(misspelt)

    formular.validateBindings() should have size 1
    formular.validateBindings().head should include("cannot bind control 'mail'")
  }

  it should "report nothing once every control found its model property" in {
    var formular: Form[Account] = null
    val account                 = new Account()

    val root = newPage().mount(
      new BindingRoot({
        formular = form(account) {
          input("email") {}
        }
      })
    )

    formular.validateBindings() shouldBe empty

    Runtime.unmount(root)
  }

  it should "clear a control to the value it was built with, not to null" in {
    var formular: Form[Account] = null
    var emailInput: Input       = null
    val account                 = new Account()
    account.email.set("ada@example.org")

    val root = newPage().mount(
      new BindingRoot({
        formular = form(account) {
          emailInput = input("email") {}
        }
      })
    )

    emailInput.value.get shouldBe "ada@example.org"

    formular.setModel(null)

    emailInput.value.get shouldBe ""

    Runtime.unmount(root)
  }
}
