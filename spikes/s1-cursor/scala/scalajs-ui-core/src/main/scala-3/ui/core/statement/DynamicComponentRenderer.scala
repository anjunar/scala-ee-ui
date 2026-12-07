package ui.core.statement

import ui.core.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import ui.core.dsl.DslLayer
import ui.core.state.ReadOnlyProperty

class DynamicComponentRenderer(
    componentProperty: ReadOnlyProperty[AbstractComponent]
) extends AbstractCustomComponent {

  private var mounted: Option[AbstractComponent] = None

  // S1: no DynamicMountPoint; Runtime derives the position (see Condition).
  override def compose(): Unit = {
    replace(componentProperty.get)

    addDisposable {
      componentProperty.observeWithoutInitial { component =>
        replace(component)
      }
    }
  }

  private def replace(component: AbstractComponent): Unit = {
    mounted match {
      case Some(current) if current eq component =>
        ()

      case Some(current) =>
        Runtime.unmount(current)
        mounted = None
        mount(component)

      case None =>
        mount(component)
    }
  }

  private def mount(component: AbstractComponent): Unit = {
    mounted = Some(component)

    try {
      Runtime.mount(component, this)
    } catch {
      case error: Throwable =>
        mounted = None
        throw error
    }
  }

}

object DynamicComponentRenderer {

  def dynamic(
      component: ReadOnlyProperty[AbstractComponent]
  )(using parent: AbstractComponent): DynamicComponentRenderer =
    DslLayer.child(new DynamicComponentRenderer(component)) {}
}
