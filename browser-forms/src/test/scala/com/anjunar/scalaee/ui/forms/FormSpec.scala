package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.forms.ArrayForm.*
import com.anjunar.scalaee.ui.forms.FieldSet.fieldSet
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.forms.SubForm.subForm
import com.anjunar.scalaee.ui.html.TextComponent
import com.anjunar.scalaee.ui.i18n.{I18n, RuntimeMessage}
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.Promise

class FormSpec extends AnyFlatSpec with UiSuite with Matchers {

  "Form" should "bind model properties bidirectionally and move bindings on model replacement" in {
    val first = Person()
    first.name.set("Ada")
    val second = Person()
    second.name.set("Grace")
    var mountedForm: Form[Person] = null
    var nameInput: Input          = null

    val root = mount {
      mountedForm = form(first) {
        nameInput = input(_.name) {}
      }
    }

    nameInput.name shouldBe "name"
    nameInput.value.get shouldBe "Ada"

    nameInput.value.set("Augusta")
    first.name.get shouldBe "Augusta"

    mountedForm.setModel(second)
    nameInput.value.get shouldBe "Grace"
    nameInput.value.set("Hopper")
    second.name.get shouldBe "Hopper"
    first.name.get shouldBe "Augusta"

    Runtime.unmount(root)
  }

  it should "bind a field written by name like one written as a selector" in {
    val person = Person()
    person.name.set("Ada")
    var nameInput: Input = null

    val root = mount {
      form(person) {
        nameInput = input("name") {}
      }
    }

    nameInput.value.get shouldBe "Ada"
    nameInput.value.set("Augusta")
    person.name.get shouldBe "Augusta"

    Runtime.unmount(root)
  }

  it should "validate live against the model's constraints once the control is touched" in {
    val person           = Person()
    var nameInput: Input = null

    val root = mount {
      form(person) {
        nameInput = input(_.name) {}
      }
    }

    // Untouched: the violation exists, but the control does not show it yet (2.0, 7.5).
    nameInput.messages.get shouldBe empty
    nameInput.invalid.get shouldBe false

    nameInput.dirtyProperty.set(true)
    nameInput.messages.get shouldBe Vector("Name is required")
    nameInput.invalid.get shouldBe true

    // A change of the model outside the control validates again too.
    person.name.set("Ada")
    nameInput.messages.get shouldBe empty

    Runtime.unmount(root)
  }

  it should "bind nested subforms and route nested server violations" in {
    val person = Person()
    person.address.get.street.set("Analytical Engine Way")
    var mountedForm: Form[Person] = null
    var streetInput: Input        = null

    val root = mount {
      mountedForm = form(person) {
        subForm(_.address) {
          streetInput = input(_.street) {}
        }
      }
    }

    streetInput.value.get shouldBe "Analytical Engine Way"
    streetInput.value.set("Compiler Street")
    person.address.get.street.get shouldBe "Compiler Street"

    streetInput.value.set("")
    mountedForm.validate() shouldBe false
    streetInput.messages.get shouldBe Vector("Street is required")

    mountedForm.setServerViolations(Seq(ServerViolation.of("Unknown street", "address", "street")))
    streetInput.messages.get should contain("Unknown street")

    mountedForm.resetInteractionState()
    streetInput.messages.get shouldBe empty
    streetInput.dirtyProperty.get shouldBe false

    Runtime.unmount(root)
  }

  it should "move a sub-form's bindings to a replaced nested model" in {
    val person = Person()
    person.address.get.street.set("First")
    var streetInput: Input = null

    val root = mount {
      form(person) {
        subForm(_.address) {
          streetInput = input(_.street) {}
        }
      }
    }

    val next = Address()
    next.street.set("Second")
    person.address.set(next)
    streetInput.value.get shouldBe "Second"
    streetInput.value.set("Third")
    next.street.get shouldBe "Third"

    Runtime.unmount(root)
  }

  it should "bind a sub-form by name to a nested model held as an Option" in {
    val member                   = new Resident()
    var nested: SubForm[Address] = null
    var streetInput: Input       = null

    val root = mount {
      form(member) {
        nested = subForm[Address]("address") {
          SubForm.factory = () => Address()
          streetInput = input("street") {}
        }
      }
    }

    nested.value.get shouldBe null
    streetInput.value.get shouldBe ""

    val first = Address()
    first.street.set("First")
    member.address.set(Some(first))
    nested.value.get shouldBe first
    streetInput.value.get shouldBe "First"
    streetInput.value.set("Edited")
    first.street.get shouldBe "Edited"

    nested.clearForm()
    member.address.get shouldBe None
    streetInput.value.get shouldBe ""

    nested.newInstance()
    member.address.get.map(_.street.get) shouldBe Some("")
    streetInput.value.set("New")
    member.address.get.map(_.street.get) shouldBe Some("New")

    Runtime.unmount(root)
  }

  it should "bind a text field by name to a value held as an Option, empty text as None" in {
    val resident             = new Resident()
    var nicknameInput: Input = null

    val root = mount {
      form(resident) {
        nicknameInput = input("nickname") {}
      }
    }

    nicknameInput.value.get shouldBe ""
    resident.nickname.set(Some("Ada"))
    nicknameInput.value.get shouldBe "Ada"
    nicknameInput.value.set("Grace")
    resident.nickname.get shouldBe Some("Grace")
    nicknameInput.value.set("  ")
    resident.nickname.get shouldBe None
    resident.nickname.set(Some("Lin"))
    nicknameInput.value.get shouldBe "Lin"
    resident.nickname.set(None)
    nicknameInput.value.get shouldBe ""

    Runtime.unmount(root)
  }

  it should "render and synchronize array controls across structural list changes" in {
    val person = Person()
    person.tags.setAll(Seq("math", "compilers"))
    var tagsForm: ArrayForm[String] = null

    val root = mount {
      form(person) {
        tagsForm = arrayForm[String]("tags") {
          controlRenderer = index => input(s"tag-$index") {}
        }
      }
    }

    tagsForm.itemControls.map(_.value.get) shouldBe Seq("math", "compilers")
    tagsForm.itemControls.foreach { control =>
      control.asInstanceOf[AbstractComponent].parent should not contain tagsForm
    }

    person.tags.insert(1, "logic")
    tagsForm.itemControls.map(_.value.get) shouldBe Seq("math", "logic", "compilers")

    tagsForm.itemControls.head.asInstanceOf[Input].value.set("algebra")
    person.tags.snapshot shouldBe Seq("algebra", "logic", "compilers")

    Runtime.unmount(root)
  }

  it should "build a sub-form per element of a typed array form" in {
    val customer = Customer()
    val first    = CustomerLink()
    first.url.set("https://a.example")
    customer.links.add(first)
    var links: ArrayForm[CustomerLink] = null

    val root = mount {
      form(customer) {
        links = arrayForm(_.links) {
          input(_.url) {}
        }
      }
    }

    links.name shouldBe "links"
    links.itemControls.map(_.value.get) shouldBe Seq(first)
    val firstUrl = urlInput(links, 0)
    firstUrl.value.get shouldBe "https://a.example"
    firstUrl.value.set("https://b.example")
    first.url.get shouldBe "https://b.example"

    customer.links.add(CustomerLink())
    links.itemControls.size shouldBe 2
    val secondUrl = urlInput(links, 1)
    secondUrl.dirtyProperty.set(true)
    secondUrl.messages.get shouldBe Vector("URL is required")

    links.setServerViolations(Seq(ServerViolation(Vector(1, "url"), "Unreachable")))
    secondUrl.messages.get should contain("Unreachable")

    Runtime.unmount(root)
  }

  it should "bind the controls grouped in a FieldSet to the model and route violations to them" in {
    val person = Person()
    person.name.set("Ada")
    var mountedForm: Form[Person] = null
    var group: FieldSet           = null
    var nameInput: Input          = null

    val root = mount {
      mountedForm = form(person) {
        group = fieldSet("identity") {
          nameInput = input(_.name) {}
        }
      }
    }

    mountedForm.validateBindings() shouldBe empty
    mountedForm.fields.keySet.toSeq shouldBe Seq("identity", "name")
    group.fields.keySet.toSeq shouldBe Seq("name")
    nameInput.value.get shouldBe "Ada"
    nameInput.value.set("Augusta")
    person.name.get shouldBe "Augusta"

    nameInput.value.set("")
    mountedForm.validate() shouldBe false
    nameInput.messages.get shouldBe Vector("Name is required")

    nameInput.value.set("Ada")
    mountedForm.setServerViolations(Seq(ServerViolation.of("Taken", "name")))
    nameInput.messages.get shouldBe Vector("Taken")
    mountedForm.setServerViolations(Seq(ServerViolation.of("Taken in group", "identity", "name")))
    nameInput.messages.get shouldBe Vector("Taken in group")

    group.editable = false
    nameInput.editableProperty.get shouldBe false

    Runtime.unmount(root)
    mountedForm.fields shouldBe empty
    group.fields shouldBe empty
  }

  it should "deliver violations addressed to containers and to the form itself" in {
    val person = Person()
    person.tags.setAll(Seq("math"))
    var mountedForm: Form[Person] = null
    var address: SubForm[Address] = null
    var tags: ArrayForm[String]   = null

    val root = mount {
      mountedForm = form(person) {
        address = subForm(_.address) {
          input(_.street) {}
        }
        tags = arrayForm[String]("tags") {
          controlRenderer = index => input(s"tag-$index") {}
        }
      }
    }

    mountedForm.setServerViolations(
      Seq(
        ServerViolation.of("Address incomplete", "address"),
        ServerViolation.of("Too many tags", "tags"),
        ServerViolation.of("Unknown tag", "tags", "0"),
        ServerViolation.of("Form rejected")
      )
    )
    address.messages.get shouldBe Vector("Address incomplete")
    tags.messages.get shouldBe Vector("Too many tags")
    tags.itemControls.head.messages.get shouldBe Vector("Unknown tag")
    mountedForm.messages.get shouldBe Vector("Form rejected")

    mountedForm.clearErrors()
    address.messages.get shouldBe empty
    tags.messages.get shouldBe empty
    tags.itemControls.head.messages.get shouldBe empty
    mountedForm.messages.get shouldBe empty

    Runtime.unmount(root)
  }

  it should "keep a server violation on an untouched control until the user edits it" in {
    val person = Person()
    person.name.set("Ada")
    var nameInput: Input = null

    val root = mount {
      form(person) {
        nameInput = input(_.name) {}
      }
    }

    nameInput.setServerViolations(Seq(ServerViolation.of("Already registered")))
    nameInput.validate() shouldBe false
    nameInput.messages.get shouldBe Vector("Already registered")

    // Focus and blur without typing is not an edit either.
    nameInput.dirtyProperty.set(true)
    nameInput.messages.get shouldBe Vector("Already registered")

    nameInput.value.set("")
    nameInput.messages.get shouldBe Vector("Name is required")

    Runtime.unmount(root)
  }

  it should "show a check's message at once and an asynchronous check's when it answers" in {
    var nameInput: Input = null
    val pending          = Promise[Option[RuntimeMessage]]()

    val root = mount {
      nameInput = input("name", standalone = true) {
        Input.checks.add(Check[String](I18n.literal("Too short"))(_.length < 3))
        Input.checks.add(Check.async[String](_ => pending.future))
      }
    }

    nameInput.validate() shouldBe false
    nameInput.messages.get shouldBe Vector("Too short")

    nameInput.value.set("Ada")
    nameInput.messages.get shouldBe empty

    Runtime.unmount(root)
  }

  it should "connect InputContainer labels, state classes, and validation messages" in {
    var container: InputContainer = null
    var nameInput: Input          = null
    val label                     = Property("Name")

    val root = mount {
      container = inputContainer(label) {
        nameInput = input("name", standalone = true) {
          Input.checks.add(Check[String](I18n.literal("Required"))(_.isBlank))
        }
      }
    }

    nameInput.host.attribute("placeholder") shouldBe Some("Name")
    container.host.attribute("class").getOrElse("") should include("empty")

    nameInput.validate()
    descendantText(container) should contain("Required")

    nameInput.value.set("Ada")
    container.host.attribute("class").getOrElse("") should not include "empty"

    label.set("Display name")
    nameInput.host.attribute("placeholder") shouldBe Some("Display name")
    descendantText(container) should contain("Display name")

    Runtime.unmount(root)
  }

  private def urlInput(links: ArrayForm[CustomerLink], index: Int): Input =
    links.itemControlAt(index).get.asInstanceOf[SubForm[CustomerLink]].fields("url").asInstanceOf[Input]

  private def mount(body: AbstractComponent ?=> Unit): FormRoot = {
    val root = new FormRoot(body)
    Runtime.mountRoot(root, new SsrRoot(), UiServer.environment())
  }

  private def descendantText(component: AbstractComponent): Seq[String] =
    component.children.flatMap {
      case value: TextComponent => Seq(value.getText)
      case child                => descendantText(child)
    }
}
