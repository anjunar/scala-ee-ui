package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.browser.{EventRule, UiEvent}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.{HeadEntry, Island}

import scala.concurrent.duration.*

/** An island as a field of a form: an editor, a map to choose a place on. Its text goes back and forth as that of an
  * [[Input]] does, with the same binding, checks and messages.
  *
  * What it holds may be long and slow to write down. So the form has it when the user pauses or leaves the island, and in
  * a page that runs on a server also with everything else the user does.
  */
open class IslandInput(tagName: String, val name: String, code: Seq[HeadEntry] = Nil, val standalone: Boolean = false)
    extends Island(tagName, code),
      FieldControl[String] {

  val value: Property[String]               = Property("")
  def valueToken: Option[TypeToken[String]] = Some(Input.stringToken)

  override def compose(): Unit = {
    super.compose()
    render(this) {
      setAttribute("name", name)

      on("input", EventRule.any.onlySelf.debounce(IslandInput.Pause))(take)
      // Some say only when the user is done.
      on("change", EventRule.any.onlySelf)(take)
      on("focus")(_ => focusedProperty.set(true))
      on("blur") { event =>
        focusedProperty.set(false)
        take(event)
      }

      own(value.observe(text => setProperty("value", Option(text).getOrElse(""))))
      own(editableProperty.observe(editable => setProperty("readOnly", !editable)))
      observeChecks()

      Fields.register(this, standalone)
    }
  }

  private def take(event: UiEvent): Unit =
    if (event.value != Option(value.get).getOrElse("")) {
      if (editableProperty.get) {
        dirtyProperty.set(true)
        value.set(event.value)
      } else setProperty("value", value.get)
    }
}

object IslandInput {
  export Editable.{editable, editable_=, editableProperty}

  private val Pause: FiniteDuration = 500.millis

  /** An island bound to the member that `selector` names. `code` is what the browser needs for it, as for `island`. */
  inline def islandInput[M, V](using form: Formular[M])(tagName: String, code: HeadEntry*)(
      inline selector: M => ReadOnlyProperty[V]
  )(body: IslandInput ?=> Unit)(using parent: AbstractComponent, converter: Converter[V, String]): IslandInput = {
    val member = binding(selector)
    bound(new IslandInput(tagName, member.name, code), member)(body)
  }

  /** An island bound by name to a `String` holder. */
  def islandInput(tagName: String, name: String, code: Seq[HeadEntry] = Nil, standalone: Boolean = false)(
      body: IslandInput ?=> Unit = {}
  )(using AbstractComponent): IslandInput =
    bound(new IslandInput(tagName, name, code, standalone), FieldBinding.byName(name))(body)

  /** What binds a control to the member that `selector` names: for the function of a control that extends this one. */
  inline def binding[M, V](using form: Formular[M])(inline selector: M => ReadOnlyProperty[V])(using
      converter: Converter[V, String]
  ): FieldBinding =
    FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), converter)

  /** Puts `control` there, bound as `binding` says: for the function of a control that extends this one. */
  def bound[C <: IslandInput](control: C, binding: FieldBinding)(body: C ?=> Unit)(using AbstractComponent): C = {
    control.fieldBinding = binding
    DslLayer.child(control)(body)
  }
}
