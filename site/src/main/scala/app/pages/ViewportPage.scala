package app.pages

import app.AppI18n
import app.components.Showcase
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.ui.i18n.{I18nRuntime, i18n}
import com.anjunar.scalaee.ui.viewport.Viewport
import com.anjunar.scalaee.ui.viewport.Viewport.NotificationKind

object ViewportPage {
  def render()(using AbstractComponent): Unit = {
    val locale =
      I18nRuntime.require.locale

    Showcase.showcasePage(
      i18n"Viewport surfaces",
      i18n"Notifications and windows are still one of the strongest interactive stories in this repository."
    ) {
      Showcase.componentShowcase(
        i18n"Interactive stage",
        i18n"Open a notification or a window from the routed page."
      ) {
        div {
          classes = Seq("clarity-action-row")

          button(i18n"Notify") {
            classes = Seq("calm-action", "calm-action--primary")
            buttonType("button")
            onClick { _ =>
              Viewport.notify(
                AppI18n.resolve(i18n"Viewport notification from the rebuilt demo.", locale.get),
                NotificationKind.Success
              )
            }
          }

          button(i18n"Open window") {
            classes = Seq("calm-action", "calm-action--secondary")
            onClick { _ =>
              Viewport.addWindow(AppI18n.resolve(i18n"Viewport window", locale.get)) {
                vbox {
                  classes = Seq("window-page__launch-card")
                  div {
                    classes = Seq("window-page__launch-title")
                    text(i18n"Global viewport window") {}
                  }
                  div {
                    classes = Seq("window-page__launch-copy")
                    text(
                      i18n"This content is mounted into the shared viewport layer, not into the route subtree."
                    ) {}
                  }
                }
              }
            }
          }
        }
      }

      Showcase.insightGrid(
        (
          "Global",
          "Rendered once",
          "The viewport owns windows and notifications as central lists."
        ),
        (
          "Layered",
          "Outside the route subtree",
          "Routed content triggers overlays without coupling itself to local DOM hacks."
        ),
        (
          "Composable",
          "Still ordinary components",
          "Window bodies are written with the same DSL as the rest of the app."
        )
      )
    }
  }
}
