package app

import app.AppElement.element
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.i18n.i18n
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.text.TextValue.asReadOnlyProperty
import org.scalajs.dom
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent

final class PreferenceControls(theme: AppTheme) extends ElementComponent {
  val tagName                                = "div"
  override def compose(): Unit = render(this) {
    addClass("preferences")
    element("label") {
      summon[AppElement].setAttribute("for", "design-choice")
      element("span") { classes = Seq("preferences__label"); text(i18n"Design") {} }
      child(
        new Selection(
          "design-choice",
          DesignPreferences.designs.toSeq.map(d => d.id -> asReadOnlyProperty(d.name)),
          theme.serverState.design,
          theme.designProperty,
          theme.setDesign
        )
      ) {}
    }
    element("label") {
      summon[AppElement].setAttribute("for", "scheme-choice")
      element("span") { classes = Seq("preferences__label"); text(i18n"Appearance") {} }
      val options =
        Seq("light" -> asReadOnlyProperty(i18n"Light"), "dark" -> asReadOnlyProperty(i18n"Dark"))
      child(
        new Selection(
          "scheme-choice",
          options,
          theme.serverState.colorScheme,
          theme.modeProperty.map(_.value),
          value => theme.set(AppTheme.Mode.parse(value).getOrElse(AppTheme.Mode.Light))
        )
      ) {}
    }
    element("span") {
      classes = Seq("preferences__status")
      summon[AppElement].setAttribute("role", "status")
      val warning = asReadOnlyProperty(
        i18n"Selection applies to this page only: browser storage is unavailable."
      )
      text(
        theme.storageAvailableProperty.flatMap(available =>
          if (available) asReadOnlyProperty("") else warning
        )
      ) {}
    }
  }

  private final class Selection(
      id: String,
      options: Seq[(String, ReadOnlyProperty[String])],
      initial: String,
      value: ReadOnlyProperty[String],
      change: String => Unit
  ) extends ElementComponent {
    val tagName                                = "select"
    override def compose(): Unit = render(this) {
      setAttribute("id", id)
      setAttribute("disabled", "")
      options.foreach { case (key, label) =>
        element("option") {
          summon[AppElement].setAttribute("value", key)
          if (key == initial) summon[AppElement].setAttribute("selected", "")
          text(label) {}
        }
      }
      on("change") { event =>
        change(event.raw.asInstanceOf[dom.Event].target.asInstanceOf[dom.html.Select].value)
      }
    }
    override def afterCompose(): Unit = if (Rendering.isBrowser(using this)) {
      removeAttribute("disabled")
      own(value.observe(v => setProperty("value", v)))
    }
  }
}
