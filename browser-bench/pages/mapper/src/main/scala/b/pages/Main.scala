package b.pages

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.property.{Property, computed}
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.forms.ArrayForm.arrayForm
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.SubForm.subForm
import com.anjunar.scalaee.ui.html.AttributeDsl.*
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text

/** P3 of U0 (u0/family/pages/mapper) on the product kernel: the counter and the list, U0's form with typed selectors,
  * a nested form and rows, validated live, and the mapper loading and saving the model.
  */
object Main {
  private val sample =
    """{"name":"Anjunar","email":"info@example.org","mailPort":465,"description":"U0",""" +
      """"address":{"street":"Main 1","zip":"12345","city":"Bonn"},"links":[{"title":"Home","url":"https://example.org"}]}"""

  private def settingsForm(settings: SiteSettings)(using AbstractComponent): Unit = {
    form(settings) {
      input(_.name) { placeholder = "Name" }
      input(_.email) { placeholder = "E-mail" }
      input(_.mailPort) {}
      input(_.description) {}
      subForm(_.address) {
        input(_.street) {}
        input(_.zip) {}
        input(_.city) {}
      }
      arrayForm(_.links) {
        input(_.title) {}
        input(_.url) {}
      }
    }
    div {
      classes = "summary"
      span { classes = "name"; text(settings.name) {} }
      span { classes = "port"; text(settings.mailPort.map(_.toString)) {} }
      span { classes = "city"; text(settings.address.get.city) {} }
      span { classes = "links"; text(computed(settings.links().size.toString)) {} }
    }
    button("Add link") { classes = "add-link"; onClick(_ => settings.links.add(Link())) }
  }

  def main(args: Array[String]): Unit = {
    val mapper   = JsonMapper.permitAll
    val settings = SiteSettings()
    val written  = Property("")
    val _ = UiBrowser.render(App.container)(new PageRoot({
      CounterList()
      settingsForm(settings)
      button("Load") { classes = "load"; onClick(_ => { val _ = mapper.merge(Json.parse(sample), settings) }) }
      button("Save") { classes = "save"; onClick(_ => written.set(mapper.write(settings).render)) }
      span { classes = "written"; text(written) {} }
    }))
  }
}
