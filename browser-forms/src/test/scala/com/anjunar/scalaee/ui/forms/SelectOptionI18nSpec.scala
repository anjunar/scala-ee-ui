package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.i18n.{I18n, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog, i18n}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.SelectInput.selectInput

class SelectOptionI18nSpec extends AnyFlatSpec with FormSuite with Matchers {
  "SelectOption" should "translate direct and reactive messages without changing the selected value" in {
    val german  = I18nLocale("de")
    val runtime = I18nRuntime(
      Property(I18nLocale.En),
      I18nResolver(
        MessageCatalog(
          I18n.entry(i18n"Draft".key).translations(german     -> "Entwurf"),
          I18n.entry(i18n"Published".key).translations(german -> "Veröffentlicht")
        )
      )
    )
    val published            = Property(false)
    val page                 = newPage(runtime)
    var control: SelectInput = null
    val root                 = page.mount(
      new ElementComponent {
        val tagName                                = "main"
        override def compose(): Unit = {
          render(this) {
            control = selectInput(
              "status",
              Seq(
                SelectOption(
                  "current",
                  published.map(value => if (value) i18n"Published" else i18n"Draft")
                ),
                SelectOption("published", i18n"Published")
              ),
              standalone = true
            ) {}
          }
        }
      }
    )
    control.valueProperty.set("current")
    page.html should include(
      "<option value=\"current\" selected=\"selected\">Draft</option>"
    )

    runtime.setLocale(german)
    published.set(true)
    page.html should include(
      "<option value=\"current\" selected=\"selected\">Veröffentlicht</option>"
    )
    page.html should include("<option value=\"published\">Veröffentlicht</option>")
    control.valueProperty.get shouldBe "current"
    Runtime.unmount(root)
  }

  it should "accept plain labels and preserve existing property labels without an i18n runtime" in {
    val label  = Property("Data")
    val page   = newPage()
    val root   = page.mount(
      new ElementComponent {
        val tagName                                = "main"
        override def compose(): Unit =
          render(this) {
            val existing = SelectOption("data", label)
            (existing.label eq label) shouldBe true
            selectInput("plain", Seq(SelectOption("all", "All"), existing), standalone = true) {}
          }
      }
    )
    label.set("Changed")
    page.html should include("<option value=\"all\">All</option>")
    page.html should include("<option value=\"data\">Changed</option>")
    Runtime.unmount(root)
  }
}
