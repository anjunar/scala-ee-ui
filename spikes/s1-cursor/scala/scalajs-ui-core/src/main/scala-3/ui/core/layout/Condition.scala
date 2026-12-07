package ui.core.layout

import ui.core.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import ui.core.dsl.DslLayer
import ui.core.state.ReadOnlyProperty

class Condition(active: ReadOnlyProperty[Boolean], create: () => AbstractComponent)
    extends AbstractCustomComponent {
  private var mounted: Option[AbstractComponent] = None

  // S1: no DynamicMountPoint. While Condition composes, Runtime mounts at its composition cursor;
  // afterwards before its end anchor -- what appendCursor switched between.
  override def compose(): Unit = {
    def sync(value: Boolean): Unit =
      if (value && mounted.isEmpty) {
        mounted = Some(Runtime.mount(create(), this))
      } else if (!value) {
        mounted.foreach(Runtime.unmount)
        mounted = None
      }

    sync(active.get)
    addDisposable(active.observeWithoutInitial(sync))
  }
}

object Condition {
  def when(active: ReadOnlyProperty[Boolean])(
      body: AbstractComponent ?=> Unit
  )(using AbstractComponent): Condition =
    DslLayer.child(
      new Condition(active, () => new ConditionalBody(body))
    ) {}

  private final class ConditionalBody(
      body: AbstractComponent ?=> Unit
  ) extends AbstractCustomComponent {
    override def compose(): Unit =
      body(using this)
  }
}
