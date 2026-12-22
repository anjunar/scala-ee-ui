package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.forms.CheckboxInput.checkboxInput
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.SelectInput.selectInput
import com.anjunar.scalaee.ui.forms.TextAreaInput.textAreaInput
import com.anjunar.scalaee.ui.forms.{CheckboxInput, Input, SelectInput, SelectOption, TextAreaInput}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.OptionElement.option
import com.anjunar.scalaee.ui.html.TextArea.textArea
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.{Button, ElementComponent, TextArea}
import com.anjunar.scalaee.ui.statement.{foreach, when}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What a user fills in: the mirror and the browser hold the same afterwards (ARCHITECTURE 16.2). */
class RemoteFieldsSpec extends AnyFlatSpec with Matchers {

  /** An element of a suite. */
  private final class Tag(val tagName: String)(body: Tag ?=> Unit) extends ElementComponent {
    override def compose(): Unit = DslLayer.render(this)(body(using this))
  }
  private def tag(name: String)(body: Tag ?=> Unit)(using AbstractComponent): Tag = DslLayer.child(new Tag(name)(body)) {}

  private def alike(page: PlayedPage, field: ElementComponent, name: String, value: Any): Unit = {
    field.property[Any](name) shouldBe Some(value)
    page.shown(field).property[Any](name) shouldBe Some(value)
  }

  "Every kind of field" should "take what the user does and show what the page makes of it" in {
    val page                    = new PlayedPage
    var name: Input             = null
    var notes: TextAreaInput    = null
    var kind: SelectInput       = null
    var published: CheckboxInput = null
    page.open(new Page({
      name = input("name", standalone = true) {}
      notes = textAreaInput("notes", standalone = true) {}
      kind = selectInput("kind", Seq(SelectOption("A", Property("a")), SelectOption("B", Property("b"))), standalone = true) {}
      published = checkboxInput("published", standalone = true) {}
    }))
    page.turn { name.value.set("Ada"); notes.value.set("one\ntwo"); kind.value.set("A"); published.value.set(true) }
    alike(page, name, "value", "Ada")
    page.html should include(">one\ntwo</textarea>")
    alike(page, kind, "value", "A")
    alike(page, published, "checked", true)

    page.edit(name, "Ada L.")
    page.edit(notes, "three")
    page.edit(kind, "B", "change")
    page.edit(published, false, "change")
    name.value.get shouldBe "Ada L."
    notes.value.get shouldBe "three"
    kind.value.get shouldBe "B"
    published.value.get shouldBe false
    name.dirtyProperty.get shouldBe true
    alike(page, name, "value", "Ada L.")
    alike(page, kind, "value", "B")
    alike(page, published, "checked", false)

    // The page answers with another value than the user typed.
    page.turn(name.own(name.value.observe(value => if (value != value.trim) name.value.set(value.trim))))
    page.edit(name, " Ada ")
    alike(page, name, "value", "Ada")
    page.errors shouldBe empty
  }

  "A field that must not change" should "keep its value, whatever the browser says" in {
    val page        = new PlayedPage
    var name: Input = null
    page.open(new Page({ name = input("name", standalone = true) {} }))
    page.turn(name.value.set("a"))
    page.edit(name, "b")
    page.turn(name.editableProperty.set(false))
    // The user has edited the field: what is no value still goes through.
    page.shown(name).property[Boolean]("readOnly") shouldBe Some(true)

    page.edit(name, "c")
    name.value.get shouldBe "b"
    name.property[String]("value") shouldBe Some("b")
  }

  "Typing that the page does not know yet" should "stay, and win in the end" in {
    val page        = new PlayedPage
    var name: Input = null
    page.open(new Page({ name = input("name", standalone = true) {} }))
    page.edit(name, "a")
    val id = page.edited(name, "ab") // on its way
    page.turn(name.value.set("from the page"))
    page.batches.last shouldBe s"""[${page.player.applied},1,[5,$id,"value","from the page",1]]"""
    page.shown(name).property[String]("value") shouldBe Some("ab")
    page.send(id, "input", List((id, "ab")))
    name.value.get shouldBe "ab"
    alike(page, name, "value", "ab")
    // What the page says now, it says about this value.
    page.turn(name.value.set("again"))
    alike(page, name, "value", "again")
  }

  "A select" should "get its choice again after its options have come" in {
    val page            = new PlayedPage
    val options         = ListProperty[String]()
    var select: Tag     = null
    page.open(new Page({
      select = tag("select") {
        foreach(options)(value => option(value) { text(value) {} })
      }
    }))
    page.turn(select.setProperty("value", "b"))
    val id = page.idOf(select)
    page.turn(options.setAll(Seq("a", "b")))
    page.batches.last should endWith(s""",[5,$id,"value","b"]]""")
    page.turn(options.removeAt(0))
    page.batches.last should include(s""",[5,$id,"value","b"]""")
    page.turn { select.setProperty("value", "c"); options.add("c") }
    page.batches.last should endWith(s""",[5,$id,"value","c"]]""")
    page.batches.last.split(s"\\[5,$id,").length shouldBe 2
  }

  "A handler that throws" should "leave the browser with what it changed until then" in {
    val page                = new PlayedPage
    val label               = Property("before")
    val more                = Property(false)
    var save, plain: Button = null
    var after               = 0
    page.open(new Page({
      text(label) {}
      when(more) { text("more") {} }
      save = button("Save") {
        val self = summon[Button]
        self.onClickHandler { _ =>
          label.set("half")
          more.set(true)
          throw new IllegalStateException("expected by the test")
        }
        self.onClickHandler(_ => after += 1)
      }
      plain = button("Plain") { summon[Button].onClickHandler(_ => label.set("done")) }
    }))
    page.click(save)
    page.errors.toSeq shouldBe Seq("on click: expected by the test")
    after shouldBe 1
    page.html should startWith("<main>half")
    page.html should include("more")
    page.click(plain)
    page.html should startWith("<main>done")

    // Code of the page's own turn, too.
    an[IllegalStateException] should be thrownBy page.turn { label.set("late"); throw new IllegalStateException("x") }
    page.html should startWith("<main>late")
  }

  "What cannot be used in the browser" should "not be used by a message" in {
    val page                                  = new PlayedPage
    var clicks                                = 0
    var fieldset: Tag                         = null
    var inLegend, inFieldset, disabled, gone: Tag = null
    var field: Tag                            = null
    val shown                                 = Property(true)
    def clickable(body: Tag ?=> Unit)(using AbstractComponent): Tag =
      tag("button") { summon[Tag].onClickHandler(_ => clicks += 1); body }
    page.open(new Page({
      fieldset = tag("fieldset") {
        tag("legend") { inLegend = clickable {} }
        tag("legend") {}
        tag("div") {
          inFieldset = clickable {}
          field = tag("input") { summon[Tag].onHandler("input")(_ => clicks += 1) }
        }
      }
      disabled = clickable { summon[Tag].setAttribute("disabled", "") }
      when(shown) { gone = clickable {} }
    }))
    Seq(inLegend, inFieldset, disabled, gone).foreach(page.click)
    clicks shouldBe 3
    page.turn(fieldset.setProperty("disabled", true))
    page.click(inFieldset)
    page.edit(field, "x")
    clicks shouldBe 3
    field.property[String]("value") shouldBe None
    page.click(inLegend)
    clicks shouldBe 4

    val id = page.idOf(gone)
    page.turn(shown.set(false))
    page.send(id, "click", Nil)
    page.send(id + 1000, "click", Nil)
    page.send(page.idOf(inLegend), "mouseover", Nil)
    clicks shouldBe 4
    // Each was answered all the same: the browser waits for it.
    page.batches.last shouldBe s"[${page.batches.length},${4 + 3 + 3}]"
  }

  "A plain text area" should "be one value on both sides" in {
    val page           = new PlayedPage
    var area: TextArea = null
    page.open(new Page({ area = textArea("a\r\nb") {} }))
    page.html should include("<textarea>a\nb</textarea>")
    page.edit(area, "c")
    area.value shouldBe "c"
    area.valueProperty.get shouldBe "c"
    page.turn(area.reset())
    page.html should include("<textarea>a\nb</textarea>")
    an[IllegalArgumentException] should be thrownBy page.turn {
      area.host.insertBefore(area.host.newText("x"), None)
    }
  }
}
