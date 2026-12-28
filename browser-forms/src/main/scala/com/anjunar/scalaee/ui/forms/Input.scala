package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.browser.{Engine, Rendering}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.on

class Input(val name: String, val standalone: Boolean = false)
    extends ElementComponent,
      FieldControl[String],
      Placeholder {

  val tagName                      = "input"
  val value: Property[String]      = Property("")
  def valueToken: Option[TypeToken[String]] = Some(Input.stringToken)

  override def compose(): Unit = {
    render(this) {
      // While the page hydrates, the input may already hold what the user typed before the client
      // took over. The server-rendered `value` attribute is the baseline, so a different live value
      // is an edit to keep. It is pushed once the control is registered -- earlier, the binding's
      // initial sync from the model would overwrite it.
      val hydratedEdit =
        Option.when(Rendering.isHydrating(using this))(nativeValue).filter(_ != attribute("value").getOrElse(""))

      setAttribute("name", name)

      on("input") { _ =>
        if (editableProperty.get) {
          dirtyProperty.set(true)
          value.set(nativeValue)
        } else {
          setProperty("value", value.get)
        }
      }

      on("focus") { _ => focusedProperty.set(true) }
      on("blur") { _ => focusedProperty.set(false) }

      own(value.observe(text => setProperty("value", Option(text).getOrElse(""))))
      own(editableProperty.observe { editable =>
        setProperty("readOnly", !editable)
        if (!editable) setProperty("value", value.get)
      })
      observeChecks()

      Fields.register(this, standalone)

      hydratedEdit.foreach { edit =>
        dirtyProperty.set(true)
        value.set(edit)
      }
    }
  }

  override def isSecret: Boolean = super.isSecret || Input.isSecret(attribute("type"), attribute("autocomplete"))

  override protected def setPlaceholder(text: String): Unit =
    setAttribute("placeholder", Option(text).getOrElse(""))

  private def nativeValue: String =
    property[Any]("value")
      .filter(value => value != null && !Engine.isUndefined(value))
      .map(_.toString)
      .getOrElse("")

  override def toString = s"Input($name)"
}

object Input {
  export Editable.{editable, editable_=, editableProperty}

  /** What a browser keeps for itself, too: passwords, codes that are good for once, and a card's data. */
  private def isSecret(kind: Option[String], autocomplete: Option[String]): Boolean =
    kind.exists(_.equalsIgnoreCase("password")) ||
      autocomplete.exists { text =>
        val token = text.trim.toLowerCase
        token == "one-time-code" || token.endsWith("-password") || token.startsWith("cc-")
      }

  private[forms] val stringToken: TypeToken[String] = summon[TypeToken[String]]

  /** A text field bound to the model's member that `selector` names (2.0, 7.2; D4): its name is the member's, and a
    * model of another type than `String` is converted by the `Converter` found here.
    */
  inline def input[M, V](using form: Formular[M])(inline selector: M => ReadOnlyProperty[V])(
      body: Input ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, String]): Input =
    bound(FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), converter))(body)

  /** A text field editing an immutable case-class member through the form's aggregate property. */
  inline def valueInput[M, V](using form: Formular[M])(inline selector: M => V)(
      body: Input ?=> Unit
  )(using parent: AbstractComponent, converter: Converter[V, String]): Input =
    bound(FieldBinding.valuePath(PropertyPath[M](selector)(using Fields.token(form)), converter))(body)

  /** A text field bound by name (2.0, 7.2: forms whose fields are not known at compile time), to a `String` holder. */
  def input(name: String, standalone: Boolean = false)(body: Input ?=> Unit = {})(using AbstractComponent): Input = {
    val control = new Input(name, standalone)
    control.fieldBinding = FieldBinding.byName(name)
    DslLayer.child(control)(body)
  }

  private[forms] def bound(binding: FieldBinding)(body: Input ?=> Unit)(using AbstractComponent): Input = {
    val control = new Input(binding.name)
    control.fieldBinding = binding
    DslLayer.child(control)(body)
  }

  def inputType(using input: Input): String =
    input.attribute("type").getOrElse("text")

  def inputType_=(value: String)(using input: Input): Unit =
    input.setAttribute("type", Option(value).filter(_.nonEmpty).getOrElse("text"))

  def stringValueProperty(using input: Input): Property[String] = input.value

  /** The input's client-only checks (D11). */
  def checks(using input: Input): ListProperty[Check[String]] = input.checks

  def messagesProperty(using input: Input): ReadOnlyProperty[Vector[String]] = input.messages
}
