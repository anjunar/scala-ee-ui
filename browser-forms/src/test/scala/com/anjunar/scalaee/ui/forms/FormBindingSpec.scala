package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import reflect.macros.ReflectMacros

class FormBindingSpec extends AnyFlatSpec with Matchers {

  "A form binding" should "fail loudly in development mode when a field name does not exist" in {
    val account = new Account()

    val failure = the[FormBindingException] thrownBy {
      Runtime.mountRoot(
        new BindingRoot({
          form(account) {
            input("mail") {} // the model calls it "email"
          }
        }),
        new SsrRoot(),
        UiServer.environment()
      )
    }

    failure.getMessage should include("cannot bind control 'mail'")
    failure.getMessage should include("no readable property named 'mail'")
  }

  it should "fail loudly in development mode when two controls share a name" in {
    val account = new Account()

    val failure = the[FormBindingException] thrownBy {
      Runtime.mountRoot(
        new BindingRoot({
          form(account) {
            input("email") {}
            input("email") {}
          }
        }),
        new SsrRoot(),
        UiServer.environment()
      )
    }

    failure.getMessage should include("cannot register control 'email'")
    failure.getMessage should include("already registered")
  }

  it should "report the same failure through validateBindings" in {
    val account  = new Account()
    val formular = new Form[Account](account, Some(ReflectMacros.reflectWithAccessors[Account]))
    val misspelt = new Input("mail")

    a[FormBindingException] should be thrownBy formular.register(misspelt)

    formular.validateBindings() should have size 1
    formular.validateBindings().head should include("cannot bind control 'mail'")
  }

  it should "report nothing once every control found its model property" in {
    var formular: Form[Account] = null
    val account                 = new Account()

    val root = Runtime.mountRoot(
      new BindingRoot({
        formular = form(account) {
          input("email") {}
        }
      }),
      new SsrRoot(),
      UiServer.environment()
    )

    formular.validateBindings() shouldBe empty

    Runtime.unmount(root)
  }

  it should "clear a control to the value it was built with, not to null" in {
    var formular: Form[Account] = null
    var emailInput: Input       = null
    val account                 = new Account()
    account.email.set("ada@example.org")

    val root = Runtime.mountRoot(
      new BindingRoot({
        formular = form(account) {
          emailInput = input("email") {}
        }
      }),
      new SsrRoot(),
      UiServer.environment()
    )

    emailInput.valueProperty.get shouldBe "ada@example.org"

    formular.setModel(null)

    emailInput.valueProperty.get shouldBe ""

    Runtime.unmount(root)
  }
}
