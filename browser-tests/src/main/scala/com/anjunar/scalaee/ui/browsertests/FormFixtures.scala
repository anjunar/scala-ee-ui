package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.ui.browser.{EventLoopDispatcher, UiBrowser}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.TextAreaInput.textAreaInput
import com.anjunar.scalaee.ui.forms.{Form, Input, TextAreaInput}
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalajs.dom

import scala.concurrent.ExecutionContext
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** The model of the form fixture: a name and notes, as 1.1.7's `ControlModel`. */
@reflect
final class FormFixtureModel(var name: Property[String], var notes: Property[String])

/** Test application only. 1.1.7's two tests of hydrating form controls (test/forms.spec.mjs, D10). They asked a
  * hydrating test cursor for nodes it made up; here the server's markup is rendered with the string backend, the test
  * edits the server's input and text area as a user would before the script ran, and the form hydrates those nodes.
  */
@JSExportTopLevel("formFixtures")
object FormFixtures {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  private var model: FormFixtureModel                  = null
  private var text: Input                              = null
  private var area: TextAreaInput                      = null
  private var hydration: UiBrowser.Hydration[FormPage] = null

  final class FormPage(model: FormFixtureModel) extends AbstractCustomComponent {
    override def compose(): Unit = {
      given AbstractComponent = this
      Form.form(model) {
        text = input(_.name) {}
        area = textAreaInput(_.notes) {}
      }
    }
  }

  /** The server's render of the model (`name`, `notes`). */
  @JSExport def serve(target: dom.Element, name: String, notes: String): Unit =
    target.innerHTML = UiServer.renderToString()(new FormPage(new FormFixtureModel(Property(name), Property(notes))))

  /** Hydrates the server's markup in `target` with the model (`name`, `notes`) and completes the hydration. */
  @JSExport def hydrate(target: dom.Element, name: String, notes: String): js.Promise[Unit] = {
    model = new FormFixtureModel(Property(name), Property(notes))
    hydration = UiBrowser.hydrate(target)(new FormPage(model))
    hydration.complete().toJSPromise
  }

  /** The controls' values and dirty flags, and the model's values. */
  @JSExport def state(): js.Dictionary[Any] =
    js.Dictionary(
      "text"       -> text.value.get,
      "textDirty"  -> text.dirtyProperty.get,
      "area"       -> area.value.get,
      "areaDirty"  -> area.dirtyProperty.get,
      "modelName"  -> model.name.get,
      "modelNotes" -> model.notes.get
    )

  @JSExport def dispose(): Unit = Runtime.unmount(hydration.component)
}
