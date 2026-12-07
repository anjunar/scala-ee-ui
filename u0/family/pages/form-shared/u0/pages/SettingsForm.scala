package u0.pages

import com.anjunar.scalaee.property.computed
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.u0.dom.*
import com.anjunar.scalaee.ui.u0.forms.*
import u0.models.{Address, Link, SiteSettings}

/** The form of P1 to P3, written as scalajs-ui 2.0, 7.2 writes it: typed selectors, nested forms. */
object SettingsForm:
  def apply(settings: SiteSettings)(using AbstractComponent): Unit =
    form(settings) {
      input(_.name) { placeholder("Name") }
      input(_.email) { placeholder("E-mail") }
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
      classes("summary")
      span { classes("name"); text(settings.name) }
      span { classes("port"); text(settings.mailPort.map(_.toString)) }
      span { classes("city"); text(settings.address.get.city) }
      span { classes("links"); text(computed(settings.links().size.toString)) }
    }
    button { classes("add-link"); text("Add link"); onClick(settings.links.add(Link())) }
