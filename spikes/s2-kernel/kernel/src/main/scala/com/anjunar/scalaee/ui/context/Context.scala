package com.anjunar.scalaee.ui.context

import com.anjunar.scalaee.ui.component.AbstractComponent

import scala.annotation.tailrec

/** A typed key for a value scoped to a component and its logical descendants (6.9). scala-jfx's `Context`, unchanged
  * but for the nullable parent.
  */
final class Context[A](val name: String):

  def provide(value: A)(using component: AbstractComponent): Unit =
    component.checkAlive("Context.provide")
    component._contextValues = component._contextValues.updated(this, value.asInstanceOf[AnyRef])

  def inject(using component: AbstractComponent): Option[A] =
    component.checkAlive("Context.inject")
    findInTree(component).asInstanceOf[Option[A]]

  @tailrec
  private def findInTree(component: AbstractComponent): Option[AnyRef] =
    component._contextValues.get(this) match
      case found @ Some(_) => found
      case None =>
        val parent = component._parent
        if parent == null then None else findInTree(parent)

  override def toString: String = s"Context($name)"

object Context:
  def create[A](name: String): Context[A] = new Context[A](name)

  private[ui] def checkMove(component: AbstractComponent, source: AbstractComponent, destination: AbstractComponent): Unit =
    val before = effectiveBindings(component, source)
    val after  = effectiveBindings(component, destination)
    require(
      before.size == after.size && before.forall { case (key, value) => after.get(key).exists(_ eq value) },
      "Moving across different inherited contexts is not supported."
    )

  private def effectiveBindings(component: AbstractComponent, parent: AbstractComponent): Map[Context[?], AnyRef] =
    var bindings                         = component._contextValues
    var current: AbstractComponent | Null = parent
    while current != null do
      current._contextValues.foreach { (key, value) =>
        if !bindings.contains(key) then bindings = bindings.updated(key, value)
      }
      current = current._parent
    bindings
