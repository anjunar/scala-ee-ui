package com.anjunar.scalaee.ui.javafx.statement

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.statement as core
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import javafx.beans.value.ObservableValue

final class DynamicComponentRenderer(
    componentSource: ObservableValue[? <: AbstractComponent]
) extends AbstractCustomComponent {

  private var mounted: Option[AbstractComponent] = None

  override def compose(): Unit =
    this.ownFx {
      componentSource.subscribe { next =>
        if (!isDisposed) replace(Option(next))
      }
    }

  private def replace(nextOpt: Option[AbstractComponent]): Unit =
    mounted match {
      case Some(current) if nextOpt.exists(_ eq current) =>
        ()
      case currentOpt =>
        // Always tear down previous BEFORE mounting replacement (§3.5 Single-Slot invariant).
        currentOpt.foreach(Runtime.unmount)
        mounted = None
        nextOpt.foreach { next =>
          mounted = Some(Runtime.mount(next, this))
        }
    }
}

/** scala-jfx's `dynamic` over a JavaFX observable value, and the core's over a holder (13.2, 6.7). */
object DynamicComponentRenderer {

  def dynamic(component: ReadOnlyProperty[AbstractComponent])(using
      parent: AbstractComponent
  ): core.Dynamic[AbstractComponent] =
    core.dynamic(component)

  def dynamic[V](value: ReadOnlyProperty[V])(body: V => AbstractComponent ?=> Unit)(using
      parent: AbstractComponent
  ): core.Dynamic[V] =
    core.dynamic(value)(body)

  def dynamic(
      component: ObservableValue[? <: AbstractComponent]
  )(using parent: AbstractComponent): DynamicComponentRenderer =
    DslLayer.child(new DynamicComponentRenderer(component)) {}
}
