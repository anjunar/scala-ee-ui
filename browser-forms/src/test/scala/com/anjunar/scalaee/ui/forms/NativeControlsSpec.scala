package com.anjunar.scalaee.ui.forms

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.i18n.I18n

class NativeControlsSpec extends AnyFlatSpec with FormSuite with Matchers {

  "Native form controls" should "register with a form and bind external properties in both directions" in {
    val name                     = Property("Ada")
    val notes                    = Property("First line\nSecond line")
    val kind                     = Property("CLUB")
    val published                = Property(true)
    val model                    = new ControlModel(name, notes, kind, published)
    val page                     = newPage()
    var form: Form[ControlModel] = null
    var text: Input              = null
    var area: TextAreaInput      = null
    var select: SelectInput      = null
    var check: CheckboxInput     = null

    val root = page.mount(
      new ControlRoot {
        override protected def content(using AbstractComponent): Unit = {
          form = Form.form(model) {
            text = Input.input(_.name) {}
            area = TextAreaInput.textAreaInput(_.notes) {}
            select = SelectInput.selectInput(
              _.kind,
              Seq(
                SelectOption("CLUB", Property("Club")),
                SelectOption("FESTIVAL", Property("Festival"))
              )
            ) {}
            check = CheckboxInput.checkboxInput("published") {} // by name, next to the selectors
          }
        }
      }
    )

    form.fields.keySet.toSeq shouldBe Seq("name", "notes", "kind", "published")
    text.value.get shouldBe "Ada"
    area.value.get shouldBe "First line\nSecond line"
    select.value.get shouldBe "CLUB"
    check.value.get shouldBe true
    page.html should include(
      "<textarea name=\"notes\">First line\nSecond line</textarea>"
    )
    page.html should include(
      "<option value=\"CLUB\" selected=\"selected\">Club</option>"
    )
    page.shown(check).attribute("checked") shouldBe Some("checked")

    name.set("Grace")
    notes.set("Updated")
    kind.set("FESTIVAL")
    published.set(false)
    text.value.get shouldBe "Grace"
    area.value.get shouldBe "Updated"
    select.value.get shouldBe "FESTIVAL"
    check.value.get shouldBe false
    page.html should include(
      "<option value=\"FESTIVAL\" selected=\"selected\">Festival</option>"
    )
    page.shown(check).attribute("checked") shouldBe None

    page.enter(text, "Augusta")
    page.enter(area, "Another note")
    page.enter(select, "CLUB")
    page.check(check, true)
    name.get shouldBe "Augusta"
    notes.get shouldBe "Another note"
    kind.get shouldBe "CLUB"
    published.get shouldBe true

    Runtime.unmount(root)
    form.fields shouldBe empty
  }

  it should "apply editability and validation to text areas, selects and checkboxes" in {
    val source               = Property("Initial")
    var area: TextAreaInput  = null
    var select: SelectInput  = null
    var check: CheckboxInput = null
    val page                 = newPage()

    val root = page.mount(
      new ControlRoot {
        override protected def content(using AbstractComponent): Unit = {
          area = TextAreaInput.textAreaInput("notes", standalone = true) {}
          area.bindValue(source)
          select = SelectInput.selectInput(
            "kind",
            Seq(
              SelectOption("A", Property("A"))
            ),
            standalone = true
          ) {}
          check = CheckboxInput.checkboxInput("published", standalone = true) {}
        }
      }
    )

    area.value.get shouldBe "Initial"
    source.set("")
    area.checks.add(Check[String](I18n.literal("Required"))(_.isBlank))
    area.validate() shouldBe false
    area.messages.get shouldBe Vector("Required")
    page.enter(area, "Ready")
    source.get shouldBe "Ready"
    area.validate() shouldBe true

    area.editable = false
    select.editable = false
    check.editable = false
    page.shown(area).attribute("readonly") shouldBe Some("readonly")
    page.shown(select).attribute("disabled") shouldBe Some("disabled")
    page.shown(check).attribute("disabled") shouldBe Some("disabled")

    Runtime.unmount(root)
  }
}
