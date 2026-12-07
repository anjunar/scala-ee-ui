package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.forms.Form.FormContext
import com.anjunar.scalaee.ui.forms.validators.Validator

import org.scalajs.dom
import scala.scalajs.js
import com.anjunar.scalaee.property.ListProperty

class Input(val name: String, val standalone: Boolean = false)
    extends ElementComponent,
      ValueControl[String],
      Placeholder {

  val tagName                         = "input"
  val valueProperty: Property[String] = Property("")

  override def compose(): Unit = {
    render(this) {
      // While the page hydrates, the input may already hold what the user typed before the client
      // took over. The server-rendered `value` attribute is the baseline, so a different live value
      // is an edit to keep. It is pushed once the control is registered -- earlier, the binding's
      // initial sync from the model would overwrite it.
      val hydratedEdit =
        Option.when(Rendering.isHydrating(using this))(nativeValue).filter(_ != attribute("value").getOrElse(""))

      setAttribute("name", name)

      on("input") { event =>
        val value = event.raw match {
          case domEvent: dom.Event =>
            domEvent.target match {
              case input: dom.HTMLInputElement => Option(input.value).getOrElse("")
              case _                           => nativeValue
            }
          case _ => nativeValue
        }

        if (editableProperty.get) {
          dirtyProperty.set(true)
          valueProperty.set(Option(value).getOrElse(""))
        } else {
          setProperty("value", valueProperty.get)
        }
      }

      on("focus") { _ => focusedProperty.set(true) }
      on("blur") { _ =>
        focusedProperty.set(false)
        validate()
      }

      own(valueProperty.observe { value =>
        setProperty("value", Option(value).getOrElse(""))
        validate()
      })
      own(editableProperty.observe { editable =>
        setProperty("readOnly", !editable)
        if (!editable) setProperty("value", valueProperty.get)
      })
      own(validators.onChange(_ => validate()))
      own(dirtyProperty.observe(_ => validate()))

      if (!standalone) {
        val controller = FormContext.inject.getOrElse(
          throw new IllegalStateException(s"Input '$name' requires a Form or FieldSet context.")
        )
        controller.register(this)
        own(Subscription.onClose(controller.unregister(this)))
      }

      hydratedEdit.foreach { value =>
        dirtyProperty.set(true)
        valueProperty.set(value)
      }
    }
  }

  override protected def setPlaceholder(value: String): Unit =
    setAttribute("placeholder", Option(value).getOrElse(""))

  private def nativeValue: String =
    property[js.Any]("value")
      .filter(value => value != null && !js.isUndefined(value))
      .map(_.toString)
      .getOrElse("")

  override def toString = s"Input($name)"
}

object Input {
  export Editable.{editable, editable_=, editableProperty}

  def input(
      name: String,
      standalone: Boolean = false
  )(body: Input ?=> Unit = {})(using AbstractComponent): Input =
    DslLayer.child(new Input(name, standalone)) {
      body
    }

  def inputType(using input: Input): String =
    input.attribute("type").getOrElse("text")

  def inputType_=(value: String)(using input: Input): Unit =
    input.setAttribute("type", Option(value).filter(_.nonEmpty).getOrElse("text"))

  def stringValueProperty(using input: Input): Property[String] = input.valueProperty

  def validators(using input: Input): ListProperty[Validator[String]] =
    input.validators

  def errorsProperty(using input: Input): ListProperty[String] = input.errors

  @deprecated("Use input(name, standalone = true) instead.", "1.0.0")
  def standaloneInput(
      name: String
  )(body: Input ?=> Unit = {})(using AbstractComponent): Input =
    input(name, standalone = true)(body)
}
