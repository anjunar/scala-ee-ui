package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.computed
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass as addDslClass}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.text.TextValue

import scala.scalajs.js

final class InputContainer(body: => (AbstractComponent ?=> Unit))
    extends ElementComponent {

  override val tagName: String = "div"

  private val labelProperty = Property("")

  def label(value: String): Unit =
    labelProperty.set(Option(value).getOrElse(""))

  def label(value: ReadOnlyProperty[String]): Unit =
    own(value.observe(labelProperty.set))

  override def compose(): Unit =
    render(this) {
      addClass("ui-input-container")

      val labelHost = div {
        addDslClass("ui-input-container__label")
        div {
          addDslClass("placeholder")
          addDslClass("ui-input-container__placeholder")
          text(labelProperty) {}
        }
      }

      val controlHost = div {
        addDslClass("ui-input-container__control")
        body
      }

      val divider = div {
        addDslClass("ui-input-container__divider")
      }

      val errorsHost = div {
        addDslClass("ui-input-container__errors")
      }

      collectControls(controlHost).headOption.foreach { control =>
        control match {
          case placeholder: Placeholder =>
            own(labelProperty.observe(placeholder.placeholder))
          case _ => ()
        }

        classCondition("empty", control.value.map(isEmpty))
        labelHost.classCondition("focus", control.focusedProperty)
        divider.classCondition("focus", control.focusedProperty)
        labelHost.classCondition("dirty", control.dirtyProperty)
        divider.classCondition("dirty", control.dirtyProperty)
        labelHost.classCondition("invalid", control.invalidProperty)
        divider.classCondition("invalid", control.invalidProperty)

        DslLayer.renderInto(errorsHost) {
          text(computed { control.errors().snapshot.mkString(", ") }) {}
        }
      }
    }

  private def collectControls(component: AbstractComponent): Seq[Control[?]] =
    component.children.flatMap {
      case control: Control[?] => Seq(control)
      case child               => collectControls(child)
    }

  private def isEmpty(value: Any): Boolean =
    value match {
      case null                => true
      case text: String        => text.trim.isEmpty
      case values: js.Array[?] => values.isEmpty
      case values: Iterable[?] => values.isEmpty
      case _                   => false
    }
}

object InputContainer {

  def inputContainer[T](label: T)(body: => (AbstractComponent ?=> Unit))(using
      textValue: TextValue[T],
      parent: AbstractComponent
  ): InputContainer = {
    val container = new InputContainer(body)

    DslLayer.child(container) {
      label_=(label)(using container, textValue, container)
    }
  }

  def label_=(value: String)(using container: InputContainer): Unit =
    container.label(value)

  def label_=(value: ReadOnlyProperty[String])(using container: InputContainer): Unit =
    container.label(value)

  def label_=[T](value: T)(using
      container: InputContainer,
      textValue: TextValue[T],
      component: AbstractComponent
  ): Unit =
    container.label(textValue.asReadOnlyProperty(value))
}
