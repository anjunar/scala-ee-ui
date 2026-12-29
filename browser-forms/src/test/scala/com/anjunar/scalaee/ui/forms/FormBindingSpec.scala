package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.forms.ArrayForm.{arrayForm, valueArrayForm}
import com.anjunar.scalaee.ui.forms.FieldSet.fieldSet
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.{input, valueInput}
import com.anjunar.scalaee.ui.forms.SubForm.{subForm, valueOptionalSubForm, valueSubForm}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.{Valid, ValidatorFactory}
import com.anjunar.scalaee.validation.constraints.NotBlank
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.compiletime.testing.typeCheckErrors

@reflect
final case class Profile(@NotBlank name: String, age: Int)

@reflect
final case class PostalAddress(@NotBlank city: String)

@reflect
final case class Contact(@Valid home: PostalAddress, @Valid work: PostalAddress)

@reflect
final case class OfficeAddress(@NotBlank city: String, zip: Int = 24103)

@reflect
final case class ChecklistStep(@NotBlank text: String, points: Int = 1)

@reflect
final case class ProjectSheet(
    @NotBlank title: String,
    @Valid primary: PostalAddress,
    @Valid backup: Option[OfficeAddress],
    @Valid steps: Vector[ChecklistStep]
)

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

  // As a row or a window whose content fails while it is mounted, and the rest of the page goes on.
  it should "keep nothing of a control that it has refused" in {
    val person                    = Person()
    var mountedForm: Form[Person] = null
    var group: FieldSet           = null
    person.name.set("Ada")

    val root = newPage().mount(
      new BindingRoot({
        mountedForm = form(person) {
          input(_.name) {}
          a[FormBindingException] should be thrownBy input("nmae") {}
          a[FormBindingException] should be thrownBy subForm[Address]("adress") {}
          a[FormBindingException] should be thrownBy arrayForm[String]("tgas") {}
          group = fieldSet("more") {
            a[FormBindingException] should be thrownBy input("mail") {}
          }
        }
      })
    )

    mountedForm.controls.snapshot.map(_.name) shouldBe Seq("name", "more")
    mountedForm.fields.keys.toSeq shouldBe Seq("name", "more")
    group.fields shouldBe empty
    mountedForm.validateBindings() shouldBe empty
    mountedForm.validate() shouldBe true

    Runtime.unmount(root)
  }

  it should "not go on writing the model from a control whose model cannot be validated" in {
    val person  = Person()
    val refused = new Input("name")
    // Its validator does not read the values through Property's model, which live validation refuses.
    val blind   = new FormSupport(new PropertyResolver, Some(ValidatorFactory.builder.build().validator))
    person.name.set("Ada")

    val root = newPage().mount(
      new BindingRoot({
        FormSupport.context.provide(blind)
        form(person) {
          val failure = the[FormBindingException] thrownBy DslLayer.child(refused) {}
          failure.getMessage should include("cannot validate")
        }
      })
    )

    refused.value.set("Eva")
    person.name.get shouldBe "Ada"
    person.name.set("Grace")
    refused.value.get shouldBe "Eva"

    Runtime.unmount(root)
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

  it should "replace an immutable model, retain conversion errors and validate its new value" in {
    val original = Profile("Ada", 38)
    var formular: Form[Profile] = null
    var nameInput: Input = null
    var ageInput: Input = null
    val page = newPage()
    val root = page.mount(new BindingRoot({
      formular = form(original) {
        nameInput = valueInput(_.name) {}
        ageInput = valueInput(_.age) {}
      }
    }))

    nameInput.value.get shouldBe "Ada"
    page.enter(ageInput, "40")
    formular.value.get shouldBe Profile("Ada", 40)
    original.age shouldBe 38
    page.enter(ageInput, "forty")
    formular.value.get shouldBe Profile("Ada", 40)
    formular.validate() shouldBe false
    page.enter(nameInput, "Grace")
    ageInput.value.get shouldBe "forty"
    formular.validate() shouldBe false
    page.enter(ageInput, "41")
    page.enter(nameInput, "")
    formular.value.get shouldBe Profile("", 41)
    formular.validate() shouldBe false
    page.enter(nameInput, "Grace")
    formular.validate() shouldBe true
    formular.setModel(Profile("Lin", 22))
    nameInput.value.get shouldBe "Lin"
    ageInput.value.get shouldBe "22"
    formular.validateBindings() shouldBe empty
    Runtime.unmount(root)
  }

  it should "copy nested case-class members and route their violations to the exact path" in {
    val original = Contact(PostalAddress("Kiel"), PostalAddress("Hamburg"))
    var formular: Form[Contact] = null
    var home: Input = null
    var work: Input = null
    val page = newPage()
    val root = page.mount(new BindingRoot({
      formular = form(original) {
        home = valueInput(_.home.city) {}
        work = valueInput(_.work.city) {}
      }
    }))

    page.enter(home, "Berlin")
    formular.value.get shouldBe Contact(PostalAddress("Berlin"), PostalAddress("Hamburg"))
    original.home.city shouldBe "Kiel"
    page.enter(work, "")
    formular.validate() shouldBe false
    home.messages.get shouldBe empty
    work.messages.get should not be empty
    page.enter(work, "Bremen")
    formular.validate() shouldBe true
    formular.setServerViolations(Seq(ServerViolation.of("Unknown city", "home", "city")))
    home.messages.get should contain("Unknown city")
    work.messages.get shouldBe empty
    Runtime.unmount(root)
  }

  it should "edit nested immutable SubForm, optional SubForm, Option intermediate paths, and ArrayForm" in {
    val initial = ProjectSheet(
      "Release 2.0",
      PostalAddress("Kiel"),
      None,
      Vector(ChecklistStep("Outline", 2), ChecklistStep("Verify", 3))
    )
    var formular: Form[ProjectSheet]     = null
    var primaryCity: Input               = null
    var backupCity: Input                = null
    var backupZip: Input                 = null
    var stepsForm: ArrayForm[ChecklistStep] = null
    val page                             = newPage()
    val root = page.mount(
      new BindingRoot({
        formular = form(initial) {
          valueInput(_.title) {}
          valueSubForm(_.primary) {
            primaryCity = valueInput(_.city) {}
          }
          backupCity = valueInput(_.backup.get.city) {}
          backupZip = valueInput(_.backup.get.zip) {}
          stepsForm = valueArrayForm(_.steps) {
            valueInput(_.text) {}
            valueInput(_.points) {}
          }
        }
      })
    )

    primaryCity.value.get shouldBe "Kiel"
    backupCity.value.get shouldBe ""
    backupZip.value.get shouldBe ""
    stepsForm.itemControls should have size 2

    // Edit nested SubForm
    page.enter(primaryCity, "Hamburg")
    formular.value.get.primary shouldBe PostalAddress("Hamburg")

    // Edit Option intermediate path while None: instantiates OfficeAddress keeping default zip = 24103
    page.enter(backupCity, "Berlin")
    formular.value.get.backup shouldBe Some(OfficeAddress("Berlin", 24103))
    backupZip.value.get shouldBe "24103"

    // Edit ArrayForm row 0 and keep sibling row's pending conversion error alive
    val row0Text   = stepsForm.itemControlAt(0).get.asInstanceOf[SubForm[ChecklistStep]].fields("text").asInstanceOf[Input]
    val row1Points = stepsForm.itemControlAt(1).get.asInstanceOf[SubForm[ChecklistStep]].fields("points").asInstanceOf[Input]
    page.enter(row1Points, "not-a-number")
    row1Points.validate() shouldBe false
    page.enter(row0Text, "Final outline")
    formular.value.get.steps shouldBe Vector(ChecklistStep("Final outline", 2), ChecklistStep("Verify", 3))
    row1Points.value.get shouldBe "not-a-number"
    page.enter(row1Points, "5")
    formular.value.get.steps(1) shouldBe ChecklistStep("Verify", 5)

    // Add and validate a new row in immutable ArrayForm
    stepsForm.itemsProperty.add(ChecklistStep("", 1))
    formular.value.get.steps should have size 3
    formular.validate() shouldBe false
    val row2Text = stepsForm.itemControlAt(2).get.asInstanceOf[SubForm[ChecklistStep]].fields("text").asInstanceOf[Input]
    row2Text.messages.get should not be empty
    page.enter(row2Text, "Ship")
    formular.validate() shouldBe true
    formular.value.get.steps.map(_.text) shouldBe Vector("Final outline", "Verify", "Ship")

    // Server violation routing into immutable ArrayForm and resetting Option intermediate path via setModel
    formular.setServerViolations(Seq(ServerViolation(Vector("steps", 1, "text"), "Duplicate step")))
    val row1Text = stepsForm.itemControlAt(1).get.asInstanceOf[SubForm[ChecklistStep]].fields("text").asInstanceOf[Input]
    row1Text.messages.get should contain("Duplicate step")

    formular.setModel(initial)
    backupCity.value.get shouldBe ""
    backupZip.value.get shouldBe ""
    stepsForm.itemControls should have size 2
    formular.validateBindings() shouldBe empty
    Runtime.unmount(root)
  }

  it should "create and clear an optional nested case class through valueOptionalSubForm" in {
    val initial = ProjectSheet("Plan", PostalAddress("Kiel"), None, Vector.empty)
    var formular: Form[ProjectSheet]        = null
    var backupSub: SubForm[OfficeAddress]   = null
    var backupCity: Input                   = null
    val page                                = newPage()
    val root = page.mount(
      new BindingRoot({
        formular = form(initial) {
          backupSub = valueOptionalSubForm(_.backup) {
            SubForm.factory = () => OfficeAddress("Bremen", 28195)
            backupCity = valueInput(_.city) {}
          }
        }
      })
    )

    backupSub.value.get shouldBe null
    backupCity.value.get shouldBe ""

    backupSub.newInstance()
    formular.value.get.backup shouldBe Some(OfficeAddress("Bremen", 28195))
    backupCity.value.get shouldBe "Bremen"

    page.enter(backupCity, "Lübeck")
    formular.value.get.backup shouldBe Some(OfficeAddress("Lübeck", 28195))

    backupSub.clearForm()
    formular.value.get.backup shouldBe None
    backupCity.value.get shouldBe ""
    Runtime.unmount(root)
  }
}
