package app.pages

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.component.AbstractComponent.*
import com.anjunar.scalaee.property.Property
import ember.editor.control.Editor.*
import ember.editor.control.plugins.{basePlugin, headingPlugin}
import ember.editor.control.MediaUrlPolicy

// The editor is scalajs-ember's module scalajs-ember-control now: its packages move, its DSL stays.
object EditorPage {
  def render()(using AbstractComponent): Unit = {
    val state = Property("")
    editor("article", standalone = true) {
      mediaUrlPolicy = MediaUrlPolicy.internal
      basePlugin()
      headingPlugin()
      own(valueProperty.observe(state.set))
    }
  }
}
