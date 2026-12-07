package app.pages

import app.components.Showcase
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.component.AbstractComponent.*
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.i18n.i18n
import com.anjunar.scalaee.ui.router.RouteContext
import ember.editor.control.Editor.*
import ember.editor.control.plugins.*

/** 1.1.7's editor page, with the editor from scalajs-ember's module scalajs-ember-control (Q-U5, UI8). */
object EditorPage {
  def render(_context: RouteContext)(using AbstractComponent): Unit = {
    val document       = initialDocument()
    val state          = Property(document)
    val editorEditable = Property(true)
    val markdownView   = Property(false)
    val editorName     = "article"

    Showcase.showcasePage(
      i18n"Editor",
      i18n"Markdown as the stable editor value in SSR and the browser."
    ) {
      Showcase.sectionIntro(
        i18n"Structured content",
        i18n"One Markdown value",
        i18n"The demo starts writable. Markdown source and readonly presentation are explicit modes outside the editor."
      )

      Showcase.componentShowcase(
        i18n"Full editor",
        i18n"Formatting, headings, lists, links, images, tables, code and horizontal rules are independent plugins."
      ) {
        vbox {
          style { gap = "14px" }

          editor(editorName, standalone = true) {
            classes = Seq("editor-demo__surface")
            placeholder = i18n"Write the article..."
            value = state.get
            editable = editorEditable
            markdownMode = markdownView
            showModeActions = false
            ribbonToolbar()

            basePlugin()
            headingPlugin()
            listPlugin()
            linkPlugin()
            imagePlugin()
            tablePlugin()
            codePlugin()
            horizontalRulePlugin()

            own(valueProperty.observe(state.set))
          }

          div {
            classes = Seq("showcase-action-row")
            button(i18n"Readonly") {
              buttonType("button")
              onClick { _ => editorEditable.set(!editorEditable.get) }
            }
            button(i18n"Markdown") {
              buttonType("button")
              onClick { _ => markdownView.set(!markdownView.get) }
            }
          }

          div {
            classes = Seq("editor-demo__note")
            text(state.map(value => s"Markdown: ${value.length} characters")) {}
          }
        }
      }

      Showcase.apiSection(
        i18n"Contextual plugin DSL",
        i18n"Install only the editing capabilities needed by a field; the value remains Markdown."
      ) {
        Showcase.codeBlock(
          "scala",
          """editor("body") {
            |  placeholder = "Write the article..."
            |  value = markdown
            |  ribbonToolbar()
            |
            |  basePlugin()
            |  headingPlugin()
            |  listPlugin()
            |  linkPlugin()
            |  imagePlugin()
            |  tablePlugin()
            |  codePlugin()
            |  horizontalRulePlugin()
            |}""".stripMargin
        )
      }
    }
  }

  private def initialDocument(): String =
    """## A structured editor
      |
      |This **Markdown** document is shared by forms, SSR and Ember.
      |
      |- Semantic HTML without JavaScript
      |- A textarea for `?article.editor=editable` on a request-aware SSR host
      |- Post-hydration mode changes on the static GitHub Pages showcase
      |- Rich editing after hydration
      |
      || Plugin | Renders as |
      || --- | --- |
      || Headings | `h1`–`h6` |
      || Tables | `table` |
      |""".stripMargin
}
