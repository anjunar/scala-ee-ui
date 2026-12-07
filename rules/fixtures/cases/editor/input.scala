package app.pages

import ui.core.component.AbstractComponent
import ui.core.component.AbstractComponent.*
import ui.core.render.Cursor
import ui.core.state.Property
import ui.editor.Editor.*
import ui.editor.plugins.{basePlugin, headingPlugin}
import ui.editor.MediaUrlPolicy

// The editor is scalajs-ember's module scalajs-ember-control now: its packages move, its DSL stays.
object EditorPage {
  def render()(using AbstractComponent, Cursor): Unit = {
    val state = Property("")
    editor("article", standalone = true) {
      mediaUrlPolicy = MediaUrlPolicy.internal
      basePlugin()
      headingPlugin()
      addDisposable(valueProperty.observe(state.set))
    }
  }
}
