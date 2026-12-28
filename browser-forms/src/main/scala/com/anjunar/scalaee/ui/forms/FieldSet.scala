package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.forms.Form.FormContext
import com.anjunar.scalaee.ui.html.ElementComponent

import scala.collection.mutable

/** Groups controls in a `<fieldset>` without adding a level to the model. The grouped controls register with the
  * enclosing form as well, which is what binds, validates, clears and resets them; the group itself keeps them for
  * editability and for violation paths that name the group.
  */
class FieldSet(val name: String) extends ElementComponent, Control[Unit], FormController, FieldGroup {

  val tagName                           = "fieldset"
  val value: Property[Unit]             = Property(())
  private var contextPrefix: String     = name
  private var enclosing: FormController = null

  override def prefix: String = contextPrefix

  val fields = mutable.LinkedHashMap.empty[String, Control[?]]

  def register(field: Control[?]): Unit =
    if (!fields.get(field.name).exists(_ eq field)) {
      Option(enclosing).foreach(_.register(field))
      fields.put(field.name, field)
      field.editableProperty.set(editableProperty.get)
    }

  def unregister(field: Control[?]): Unit = {
    if (fields.get(field.name).exists(_ eq field)) fields.remove(field.name)
    // Also one that the group has not got: the form around it may have it all the same, where it refused it (`register`).
    Option(enclosing).foreach(_.unregister(field))
  }

  def validateBindings(): Seq[String] = Seq.empty

  override def setServerViolations(violations: Seq[ServerViolation]): Unit = {
    val (own, addressed) = violations.partition(_.path.isEmpty)
    if (own.nonEmpty) showServerViolations(own)
    addressed
      .groupBy(_.path.head)
      .foreach {
        case (field: String, routed) => fields.get(field).foreach(ServerViolation.deliver(_, routed.map(_.tail)))
        case _                       => ()
      }
  }

  override def compose(): Unit = {
    render(this) {
      val ctrl = FormContext.inject.getOrElse(
        throw new IllegalStateException(s"FieldSet '$name' requires a Form context.")
      )
      enclosing = ctrl
      // In this order, as every control (`Fields.register`).
      own(Subscription.onClose(ctrl.unregister(this)))
      ctrl.register(this)
      contextPrefix = s"${ctrl.prefix}.$name"
      setProperty("disabled", !editableProperty.get)
      own(editableProperty.observe { editable =>
        setProperty("disabled", !editable)
        fields.values.foreach(_.editableProperty.set(editable))
      })
      FormContext.provide(this)
    }
  }

  override def toString = s"FieldSet($name, ${fields.mkString(", ")})"
}

object FieldSet {
  def fieldSet(
      name: String
  )(body: FieldSet ?=> Unit = {})(using AbstractComponent): FieldSet =
    DslLayer.child(new FieldSet(name)) {
      body
    }
}
